package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Firebase Firestore-backed repository for the Tamil Nadu Schools & Colleges Directory (`/institutions`).
 *
 * Strategy:
 * 1. Immediately emits the bundled 38-district Tamil Nadu schools & colleges catalog on Dispatchers.IO
 *    for zero main-thread jank and fast searchable dropdowns.
 * 2. Seeds the curated catalog idempotently into Firestore `/institutions` once so all TN schools
 *    and colleges reside in Firebase.
 * 3. Streams live Firestore `/institutions` (`visibility == "public_institutions"`) and merges
 *    community-added unlisted institutions in real time with normalized duplicate protection.
 */
class InstitutionDirectoryRepository(
    private val context: Context,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    constructor(context: Context) : this(
        context = context.applicationContext,
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth
    )
    companion object {
        private const val TAG = "InstitutionDirectoryRepo"
        private const val COLLECTION = "institutions"
        private const val SENTINEL_DOC_ID = "inst_tn_virudhunagar_16"
        private const val BATCH_CHUNK_SIZE = 200
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("பள்ளி/கல்லூரி பட்டியலை அணுக உள்நுழையவும்.")
        }
        return uid
    }

    fun bundledCatalog(): List<InstitutionDirectoryEntry> =
        TamilNaduInstitutionAssetLoader.load(context)

    /**
     * Observes the merged directory: bundled 38-district TN schools & colleges + live Firestore
     * additions (`visibility == "public_institutions"`). Runs asset loading & merging off the main thread.
     */
    fun observeInstitutions(): Flow<List<InstitutionDirectoryEntry>> = flow {
        val local = bundledCatalog()
        emit(local)

        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            return@flow
        }

        val remoteFlow = db.collection(COLLECTION)
            .whereEqualTo("visibility", "public_institutions")
            .snapshots()
            .map { snapshot ->
                val remote = snapshot.documents.mapNotNull { doc ->
                    try {
                        doc.toObject(
                            InstitutionDirectoryEntry::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.let { parsed ->
                            if (parsed.institutionId.isBlank()) parsed.copy(institutionId = doc.id) else parsed
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Skipping malformed institution doc ${doc.id}: ${e.message}")
                        null
                    }
                }
                InstitutionDirectoryUtils.mergeDirectories(local, remote)
            }
            .catch { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Falling back to bundled TN directory: ${err.message}")
                emit(local)
            }

        emitAll(remoteFlow)
    }.flowOn(Dispatchers.IO)

    /**
     * Idempotently seeds the curated 38-district Tamil Nadu schools & colleges catalog into
     * Firebase Firestore `/institutions` if not yet present.
     */
    suspend fun seedDirectoryToFirestoreIfNeeded(): Result<Int> = withContext(Dispatchers.IO) {
        val path = "$COLLECTION/$SENTINEL_DOC_ID"
        try {
            val uid = requireUserId()
            // Ensure student profile exists (rules require isStudentNotBanned or isAdmin on create)
            val studentSnap = db.collection("students").document(uid).get().await()
            if (!studentSnap.exists()) {
                return@withContext Result.success(0)
            }

            // Fast sentinel check: if the final entry of the catalog already exists, skip seeding
            val sentinelSnap = db.collection(COLLECTION).document(SENTINEL_DOC_ID).get().await()
            if (sentinelSnap.exists()) {
                return@withContext Result.success(0)
            }

            val existingIds = try {
                db.collection(COLLECTION)
                    .whereEqualTo("visibility", "public_institutions")
                    .get()
                    .await()
                    .documents
                    .map { it.id }
                    .toHashSet()
            } catch (_: Exception) {
                emptySet<String>()
            }

            val toSeed = bundledCatalog().filter { it.effectiveId !in existingIds }
            if (toSeed.isEmpty()) {
                return@withContext Result.success(0)
            }

            var written = 0
            toSeed.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { entry ->
                    val docId = entry.effectiveId
                    val payload = mapOf(
                        "institutionId" to docId,
                        "name" to entry.name.trim().take(120),
                        "type" to entry.type,
                        "district" to entry.district.trim().take(60),
                        "normalizedKey" to entry.normalizedKey.ifBlank {
                            InstitutionDirectoryUtils.buildNormalizedKey(entry.district, entry.name)
                        },
                        "verified" to true,
                        "visibility" to "public_institutions",
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(db.collection(COLLECTION).document(docId), payload)
                }
                batch.commit().await()
                written += chunk.size
            }
            Result.success(written)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Background TN directory seed skipped/deferred: ${e.message}")
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Adds an unlisted Tamil Nadu school or college to Firebase Firestore `/institutions` with
     * duplicate detection by normalized (district + name) key.
     */
    suspend fun addUnlistedInstitution(
        name: String,
        type: String,
        district: String,
        currentDirectory: List<InstitutionDirectoryEntry>
    ): Result<InstitutionDirectoryEntry> = withContext(Dispatchers.IO) {
        val cleanName = name.trim().replace(Regex("\\s+"), " ").take(120)
        val canonicalDistrict = TamilNaduDistricts.findByName(district)?.englishName
        val cleanType = when (type) {
            InstitutionType.COLLEGE -> InstitutionType.COLLEGE
            else -> InstitutionType.SCHOOL
        }

        if (cleanName.length < 2) {
            return@withContext Result.failure(
                IllegalArgumentException("பள்ளி அல்லது கல்லூரியின் முழுப் பெயரை உள்ளிடவும் (குறைந்தது 2 எழுத்துகள்).")
            )
        }
        if (canonicalDistrict.isNullOrBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("சரியான தமிழ்நாடு மாவட்டத்தைத் தேர்ந்தெடுக்கவும்.")
            )
        }

        // Duplicate prevention against already-known directory entries
        val existingMatch = InstitutionDirectoryUtils.findDuplicate(
            existing = currentDirectory,
            district = canonicalDistrict,
            name = cleanName
        )
        if (existingMatch != null) {
            return@withContext Result.success(existingMatch)
        }

        val docId = InstitutionDirectoryUtils.buildInstitutionId(canonicalDistrict, cleanName)
        val normalizedKey = InstitutionDirectoryUtils.buildNormalizedKey(canonicalDistrict, cleanName)
        val docRef = db.collection(COLLECTION).document(docId)
        try {
            val uid = requireUserId()
            // Check Firestore directly in case another student just added this exact institution
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val existingEntry = existingSnap.toObject(
                    InstitutionDirectoryEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existingEntry != null) {
                    return@withContext Result.success(existingEntry.copy(institutionId = docId))
                }
            }

            val payload = mapOf(
                "institutionId" to docId,
                "name" to cleanName,
                "type" to cleanType,
                "district" to canonicalDistrict,
                "normalizedKey" to normalizedKey,
                "verified" to false,
                "visibility" to "public_institutions",
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            Result.success(
                InstitutionDirectoryEntry(
                    docId = docId,
                    institutionId = docId,
                    name = cleanName,
                    type = cleanType,
                    district = canonicalDistrict,
                    normalizedKey = normalizedKey,
                    verified = false,
                    visibility = "public_institutions",
                    createdByUid = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }
}
