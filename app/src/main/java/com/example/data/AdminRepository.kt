package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class PointAdjustmentOutcome(
    val previousPoints: Long,
    val newPoints: Long,
    val newMonthlyScore: Long,
    val appliedDelta: Long
)

data class LeaderboardEntryEditOutcome(
    val studentName: String,
    val rank: Int,
    val netScore: Double,
    val pointsEarned: Long,
    val pointsAllocated: Boolean,
    val pointsDelta: Long,
    val newWalletBalance: Long
)

class AdminRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireAdminUid(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with an authorized admin account.")
    }

    private fun requireAdminIdentity(): Pair<String, String> {
        val user = auth.currentUser
            ?: throw IllegalStateException("Please sign in with an authorized admin account.")
        val uid = user.uid.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with an authorized admin account.")
        val email = user.email?.trim()?.take(120)?.takeIf { it.length >= 3 } ?: "admin@gkleague.app"
        return uid to email
    }

    private fun buildAuditLogMap(
        logId: String,
        actionType: String,
        adminUid: String,
        adminEmail: String,
        targetUid: String,
        targetName: String,
        summary: String,
        reason: String?,
        pointsDelta: Long = 0L,
        previousPoints: Long = 0L,
        newPoints: Long = 0L,
        monthlySynced: Boolean = false
    ): HashMap<String, Any?> {
        val safeName = targetName.trim().take(80).ifBlank { targetUid.take(24) }
        val safeSummary = summary.trim().take(240).ifBlank { actionType }
        val safeReason = reason?.trim()?.take(240)?.ifBlank { null }
        return hashMapOf(
            "logId" to logId,
            "actionType" to actionType,
            "adminUid" to adminUid,
            "adminEmail" to adminEmail,
            "targetUid" to targetUid,
            "targetName" to safeName,
            "summary" to safeSummary,
            "reason" to safeReason,
            "pointsDelta" to pointsDelta.coerceIn(-1_000_000L, 1_000_000L),
            "previousPoints" to previousPoints.coerceIn(0L, 1_000_000L),
            "newPoints" to newPoints.coerceIn(0L, 1_000_000L),
            "monthlySynced" to monthlySynced,
            "createdAt" to FieldValue.serverTimestamp()
        )
    }

    private fun newAuditLogId(prefix: String): String {
        val token = UUID.randomUUID().toString().replace("-", "").take(14)
        return "audit_${prefix}_$token"
    }

    fun observeIsAdmin(uid: String, email: String?): Flow<Boolean> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(false)
            return@flow
        }
        if (email != null && email.equals(ROOT_ADMIN_EMAIL, ignoreCase = true)) {
            emit(true)
            return@flow
        }
        emitAll(
            db.collection("admins").document(uid)
                .snapshots()
                .map { it.exists() }
                .catch { emit(false) }
        )
    }

    fun observeTournamentSettings(uid: String): Flow<TournamentSettings> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(TournamentSettings())
            return@flow
        }
        emitAll(
            db.collection("app_config").document("tournament_settings")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) TournamentSettings()
                    else snap.toObject(
                        TournamentSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: TournamentSettings()
                }
                .catch { emit(TournamentSettings()) }
        )
    }

    fun observeStreakSettings(uid: String): Flow<StreakSettings> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(StreakSettings())
            return@flow
        }
        emitAll(
            db.collection("app_config").document("streak_settings")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) StreakSettings()
                    else snap.toObject(
                        StreakSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.normalized() ?: StreakSettings()
                }
                .catch { emit(StreakSettings()) }
        )
    }

    fun observeRewardCatalog(uid: String): Flow<List<RewardCatalogRecord>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "reward_catalog"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public_catalog")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RewardCatalogRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<RewardCatalogRecord> { it.sortOrder }
                            .thenBy { it.pointsCost }
                            .thenBy { it.title }
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeAllStudents(uid: String): Flow<List<StudentProfile>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "students"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudentProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<StudentProfile> { it.rewardPoints }
                            .thenBy { it.displayName.lowercase() }
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeQuestionBank(uid: String): Flow<List<TextbookQuestion>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "question_bank"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public_question_bank")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TextbookQuestion::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<TextbookQuestion> { it.standard }
                            .thenBy { it.subject }
                            .thenBy { it.docId }
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeAllRewardClaims(uid: String): Flow<List<RewardClaim>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "reward_claims"
        emitAll(
            db.collectionGroup(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RewardClaim::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.claimedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeAdminAuditLogs(uid: String): Flow<List<AdminAuditLog>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "admin_audit_logs"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AdminAuditLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                        .take(120)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeAdminUsers(uid: String): Flow<List<AdminUser>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "admins"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AdminUser::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    // --- USER MANAGEMENT CRUD MUTATIONS ---

    /**
     * 1. Edit a student's profile details, sync display fields to the current month's leaderboard entry
     * if present, and append an immutable admin_audit_logs record atomically.
     */
    suspend fun editStudentProfileAsAdmin(
        targetUid: String,
        displayName: String,
        schoolName: String,
        gradeLevel: String,
        district: String? = null,
        institutionType: String? = null,
        phoneNumber: String? = null,
        address: String? = null,
        reason: String? = null
    ): Result<Boolean> {
        val cleanUid = targetUid.trim()
        val cleanName = displayName.trim().take(80)
        val cleanType = institutionType?.trim()?.lowercase()?.takeIf {
            it == InstitutionType.SCHOOL ||
                it == InstitutionType.COLLEGE ||
                it == InstitutionType.GOVT_ASPIRANT
        }
        val cleanSchool = if (cleanType == InstitutionType.GOVT_ASPIRANT) {
            InstitutionType.GOVT_EXAM_ASPIRANT_NAME
        } else {
            schoolName.trim().take(120)
        }
        val cleanDistrict = district?.trim()?.take(60)?.ifBlank { null }?.let { raw ->
            TamilNaduDistricts.findByName(raw)?.englishName ?: raw
        }
        val cleanGrade = gradeLevel.trim().take(40).ifBlank { "அனைத்து வயது" }
        val cleanReason = reason?.trim()?.take(240)?.ifBlank { null }

        if (cleanUid.isBlank()) return Result.failure(IllegalArgumentException("Invalid student UID."))
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Name must be at least 2 characters."))
        if (cleanSchool.length < 2) return Result.failure(IllegalArgumentException("School or institution name must be at least 2 characters."))

        val rawPhone = phoneNumber?.trim().orEmpty()
        val normalizedPhone = if (rawPhone.isEmpty()) {
            null
        } else {
            if (!StudentContactPolicy.isValidPhoneNumber(rawPhone)) {
                return Result.failure(IllegalArgumentException("Enter a valid 10-digit Indian mobile number."))
            }
            StudentContactPolicy.normalizePhoneNumber(rawPhone)
        }

        val rawAddress = address?.trim().orEmpty()
        val normalizedAddress = if (rawAddress.isEmpty()) {
            null
        } else {
            if (!StudentContactPolicy.isValidAddress(rawAddress)) {
                return Result.failure(IllegalArgumentException("Delivery address must be at least 10 characters."))
            }
            StudentContactPolicy.normalizeAddress(rawAddress)
        }

        val path = "students/$cleanUid"
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val monthKey = LeagueTimeUtils.currentMonthKey()
            val studentRef = db.collection("students").document(cleanUid)
            val monthlyRef = db.collection("monthly_rankings").document("${monthKey}_$cleanUid")
            val logId = newAuditLogId("profile")
            val logRef = db.collection("admin_audit_logs").document(logId)

            val newPhoneHash = normalizedPhone?.let { StudentContactPolicy.computePhoneHash(it) }
            val monthlySynced = db.runTransaction { tx ->
                // All reads MUST execute before any writes in a Firestore transaction
                val studentSnap = tx.get(studentRef)
                if (!studentSnap.exists()) {
                    throw IllegalStateException("Student account not found.")
                }
                val monthlySnap = tx.get(monthlyRef)
                val prevPhone = studentSnap.getString("phoneNumber")
                val prevPhoneHash = studentSnap.getString("phoneHash")
                    ?: StudentContactPolicy.computePhoneHash(prevPhone)
                val phoneChanged = prevPhone != normalizedPhone || prevPhoneHash != newPhoneHash

                val newRegRef = newPhoneHash?.let { db.collection("phone_registry").document(it) }
                val oldRegRef = if (prevPhoneHash != null && prevPhoneHash != newPhoneHash) {
                    db.collection("phone_registry").document(prevPhoneHash)
                } else {
                    null
                }
                val newRegSnap = newRegRef?.let { tx.get(it) }
                val oldRegSnap = oldRegRef?.let { tx.get(it) }

                if (newRegSnap != null && newRegSnap.exists()) {
                    val ownerUid = newRegSnap.getString("uid")
                    if (ownerUid != null && ownerUid != cleanUid) {
                        throw IllegalStateException(
                            "This mobile number is already linked to another student account. One mobile number cannot be used on multiple accounts."
                        )
                    }
                }

                if (oldRegRef != null && oldRegSnap != null && oldRegSnap.exists() &&
                    oldRegSnap.getString("uid") == cleanUid
                ) {
                    tx.delete(oldRegRef)
                }
                if (newRegRef != null && newPhoneHash != null &&
                    (newRegSnap == null || !newRegSnap.exists())
                ) {
                    tx.set(
                        newRegRef,
                        mapOf<String, Any>(
                            "phoneHash" to newPhoneHash,
                            "uid" to cleanUid,
                            "verified" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val currentPoints = (studentSnap.getLong("rewardPoints") ?: 0L).coerceIn(0L, 1_000_000L)
                val studentUpdates = hashMapOf<String, Any?>(
                    "displayName" to cleanName,
                    "schoolName" to cleanSchool,
                    "district" to cleanDistrict,
                    "institutionType" to cleanType,
                    "gradeLevel" to cleanGrade,
                    "phoneNumber" to normalizedPhone,
                    "phoneHash" to newPhoneHash,
                    "address" to normalizedAddress,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (phoneChanged) {
                    studentUpdates["phoneVerified"] = false
                    studentUpdates["phoneVerifiedAt"] = null
                }
                tx.update(studentRef, studentUpdates)

                val synced = if (monthlySnap.exists()) {
                    tx.update(
                        monthlyRef,
                        hashMapOf<String, Any?>(
                            "studentName" to cleanName,
                            "schoolName" to cleanSchool,
                            "district" to cleanDistrict,
                            "institutionType" to cleanType,
                            "gradeLevel" to cleanGrade,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    true
                } else {
                    false
                }

                val districtTag = cleanDistrict?.let { " • $it" }.orEmpty()
                tx.set(
                    logRef,
                    buildAuditLogMap(
                        logId = logId,
                        actionType = "edit_profile",
                        adminUid = adminUid,
                        adminEmail = adminEmail,
                        targetUid = cleanUid,
                        targetName = cleanName,
                        summary = "Updated profile: $cleanName ($cleanSchool$districtTag • $cleanGrade)",
                        reason = cleanReason,
                        pointsDelta = 0L,
                        previousPoints = currentPoints,
                        newPoints = currentPoints,
                        monthlySynced = synced
                    )
                )
                synced
            }.await()

            Result.success(monthlySynced)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Edit or reset an individual student's Daily Streak count & best streak atomically with audit log.
     */
    suspend fun editStudentStreakAsAdmin(
        targetUid: String,
        currentStreak: Long,
        bestStreak: Long,
        resetStreak: Boolean = false,
        reason: String? = null
    ): Result<Unit> {
        val cleanUid = targetUid.trim()
        if (cleanUid.isBlank()) return Result.failure(IllegalArgumentException("Invalid student UID."))
        val safeCurrent = if (resetStreak) 0L else currentStreak.coerceIn(0L, 3650L)
        val safeBest = maxOf(safeCurrent, bestStreak.coerceIn(0L, 3650L))
        val cleanReason = reason?.trim()?.take(240)?.ifBlank { null }

        val path = "students/$cleanUid"
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val studentRef = db.collection("students").document(cleanUid)
            val logId = newAuditLogId("streak")
            val logRef = db.collection("admin_audit_logs").document(logId)

            db.runTransaction { tx ->
                val studentSnap = tx.get(studentRef)
                if (!studentSnap.exists()) {
                    throw IllegalStateException("Student account not found.")
                }
                val studentName = studentSnap.getString("displayName") ?: "Student"
                val prevCurrent = (studentSnap.get("currentStreak") as? Number)?.toLong() ?: 0L
                val prevBest = (studentSnap.get("bestStreak") as? Number)?.toLong() ?: 0L
                val points = (studentSnap.get("rewardPoints") as? Number)?.toLong()?.coerceIn(0L, 1_000_000L) ?: 0L

                val updates = hashMapOf<String, Any?>(
                    "currentStreak" to safeCurrent,
                    "bestStreak" to safeBest,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (resetStreak || safeCurrent == 0L) {
                    updates["lastStreakDate"] = null
                    updates["recentStreakDates"] = emptyList<String>()
                } else {
                    val todayKey = LeagueTimeUtils.todayDateKey()
                    updates["lastStreakDate"] = todayKey
                    val rawRecent = (studentSnap.get("recentStreakDates") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.filter { it.isNotBlank() }
                        .orEmpty()
                    updates["recentStreakDates"] = (rawRecent + todayKey)
                        .distinct()
                        .sorted()
                        .takeLast(DailyStreakRules.MAX_RECENT_DATES_STORED)
                }

                tx.update(studentRef, updates)
                val summary = if (resetStreak) {
                    "Reset streak to 0 (was $prevCurrent, best $safeBest)"
                } else {
                    "Updated streak: $prevCurrent -> $safeCurrent days (best $prevBest -> $safeBest)"
                }
                tx.set(
                    logRef,
                    buildAuditLogMap(
                        logId = logId,
                        actionType = "edit_streak",
                        adminUid = adminUid,
                        adminEmail = adminEmail,
                        targetUid = cleanUid,
                        targetName = studentName,
                        summary = summary,
                        reason = cleanReason,
                        pointsDelta = 0L,
                        previousPoints = points,
                        newPoints = points,
                        monthlySynced = false
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * 2. Atomically adjust a student's rewardPoints by a signed delta, sync the delta into
     * monthly_rankings/{currentMonthKey}_{uid}, and write an immutable admin_audit_logs entry.
     */
    suspend fun adjustStudentPointsAsAdmin(
        targetUid: String,
        pointsDelta: Long,
        reason: String
    ): Result<PointAdjustmentOutcome> {
        val cleanUid = targetUid.trim()
        val cleanReason = reason.trim().take(240)
        if (cleanUid.isBlank()) return Result.failure(IllegalArgumentException("Invalid student UID."))
        if (pointsDelta == 0L) return Result.failure(IllegalArgumentException("Point adjustment cannot be 0."))
        if (pointsDelta !in -1_000_000L..1_000_000L) {
            return Result.failure(IllegalArgumentException("Point adjustment is out of allowed range."))
        }
        if (cleanReason.length < 2) {
            return Result.failure(IllegalArgumentException("Please enter a short reason for the audit log."))
        }

        val path = "students/$cleanUid"
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val monthKey = LeagueTimeUtils.currentMonthKey()
            val studentRef = db.collection("students").document(cleanUid)
            val monthlyRef = db.collection("monthly_rankings").document("${monthKey}_$cleanUid")
            val logId = newAuditLogId("pts")
            val logRef = db.collection("admin_audit_logs").document(logId)

            val outcome = db.runTransaction { tx ->
                // All reads first
                val studentSnap = tx.get(studentRef)
                if (!studentSnap.exists()) {
                    throw IllegalStateException("Student account not found.")
                }
                val monthlySnap = tx.get(monthlyRef)

                val studentName = (studentSnap.getString("displayName") ?: "Student").trim().take(80).ifBlank { "Student" }
                val schoolName = (studentSnap.getString("schoolName") ?: "School").trim().take(120).ifBlank { "School" }
                val gradeLevel = (studentSnap.getString("gradeLevel") ?: "அனைத்து வயது").trim().take(40).ifBlank { "அனைத்து வயது" }

                val previousPoints = (studentSnap.getLong("rewardPoints") ?: 0L).coerceIn(0L, 1_000_000L)
                val newPoints = (previousPoints + pointsDelta).coerceIn(0L, 1_000_000L)
                val appliedDelta = newPoints - previousPoints

                tx.update(
                    studentRef,
                    mapOf(
                        "rewardPoints" to newPoints,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (appliedDelta != 0L) {
                    val ledgerId = PointLedgerFactory.newEntryId("adm")
                    val ledgerRef = studentRef.collection("point_ledger").document(ledgerId)
                    tx.set(
                        ledgerRef,
                        PointLedgerFactory.buildPayload(
                            entryId = ledgerId,
                            uid = cleanUid,
                            dateKey = LeagueTimeUtils.todayDateKey(),
                            source = PointLedgerSource.ADMIN_ADJUST,
                            delta = appliedDelta,
                            balanceBefore = previousPoints,
                            balanceAfter = newPoints,
                            referenceId = logId,
                            note = "Admin ($adminEmail): $cleanReason".take(200)
                        )
                    )
                }

                val newMonthlyScore = if (monthlySnap.exists()) {
                    val prevMonthly = (monthlySnap.getLong("monthlyScore") ?: 0L).coerceIn(0L, 1_000_000L)
                    val updatedMonthly = (prevMonthly + pointsDelta).coerceIn(0L, 1_000_000L)
                    tx.update(
                        monthlyRef,
                        mapOf(
                            "studentName" to studentName,
                            "schoolName" to schoolName,
                            "gradeLevel" to gradeLevel,
                            "monthlyScore" to updatedMonthly,
                            "lastSubmittedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    updatedMonthly
                } else {
                    val initialMonthly = pointsDelta.coerceIn(0L, 1_000_000L)
                    val monthlyDoc = hashMapOf<String, Any>(
                        "uid" to cleanUid,
                        "monthKey" to monthKey,
                        "studentName" to studentName,
                        "schoolName" to schoolName,
                        "gradeLevel" to gradeLevel,
                        "monthlyScore" to initialMonthly,
                        "tournamentsPlayed" to 0L,
                        "totalDurationMillis" to 0L,
                        "visibility" to "public_leaderboard",
                        "lastSubmittedAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    tx.set(monthlyRef, monthlyDoc)
                    initialMonthly
                }

                val signPrefix = if (pointsDelta > 0) "+" else ""
                tx.set(
                    logRef,
                    buildAuditLogMap(
                        logId = logId,
                        actionType = "adjust_points",
                        adminUid = adminUid,
                        adminEmail = adminEmail,
                        targetUid = cleanUid,
                        targetName = studentName,
                        summary = "Points ${signPrefix}$pointsDelta ($previousPoints -> $newPoints pts) • Monthly Top 100 synced ($newMonthlyScore pts)",
                        reason = cleanReason,
                        pointsDelta = appliedDelta,
                        previousPoints = previousPoints,
                        newPoints = newPoints,
                        monthlySynced = true
                    )
                )

                PointAdjustmentOutcome(
                    previousPoints = previousPoints,
                    newPoints = newPoints,
                    newMonthlyScore = newMonthlyScore,
                    appliedDelta = appliedDelta
                )
            }.await()

            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * 4. Ban or unban a student account with server-timestamped bannedAt, self-ban prevention,
     * and immutable audit trail recording.
     */
    suspend fun toggleStudentBanAsAdmin(
        targetUid: String,
        banned: Boolean,
        reason: String?
    ): Result<Unit> {
        val cleanUid = targetUid.trim()
        val cleanReason = reason?.trim()?.take(240)?.ifBlank { null }
        if (cleanUid.isBlank()) return Result.failure(IllegalArgumentException("Invalid student UID."))
        if (banned && cleanReason == null) {
            return Result.failure(IllegalArgumentException("Please enter a ban reason shown to the student."))
        }

        val path = "students/$cleanUid"
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            if (banned && cleanUid == adminUid) {
                return Result.failure(IllegalArgumentException("You cannot ban your own admin account."))
            }

            val studentRef = db.collection("students").document(cleanUid)
            val logId = newAuditLogId(if (banned) "ban" else "unban")
            val logRef = db.collection("admin_audit_logs").document(logId)

            db.runTransaction { tx ->
                val studentSnap = tx.get(studentRef)
                if (!studentSnap.exists()) {
                    throw IllegalStateException("Student account not found.")
                }
                val studentName = (studentSnap.getString("displayName") ?: "Student").trim().take(80).ifBlank { "Student" }
                val currentPoints = (studentSnap.getLong("rewardPoints") ?: 0L).coerceIn(0L, 1_000_000L)

                val updates = hashMapOf<String, Any?>(
                    "banned" to banned,
                    "banReason" to if (banned) cleanReason else null,
                    "bannedAt" to if (banned) FieldValue.serverTimestamp() else null,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.update(studentRef, updates)

                tx.set(
                    logRef,
                    buildAuditLogMap(
                        logId = logId,
                        actionType = if (banned) "ban_student" else "unban_student",
                        adminUid = adminUid,
                        adminEmail = adminEmail,
                        targetUid = cleanUid,
                        targetName = studentName,
                        summary = if (banned) "Suspended student account" else "Reinstated student account (ban removed)",
                        reason = cleanReason,
                        pointsDelta = 0L,
                        previousPoints = currentPoints,
                        newPoints = currentPoints,
                        monthlySynced = false
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CO-ADMIN REGISTRY CRUD ---

    suspend fun addAdminUser(
        targetUid: String,
        email: String,
        displayName: String
    ): Result<Unit> {
        val cleanUid = targetUid.trim()
        val cleanEmail = email.trim().take(120)
        val cleanName = displayName.trim().take(80)
        if (!cleanUid.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid Firebase UID (letters, numbers, _ or -)."))
        }
        if (cleanEmail.length < 3 || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Enter a valid co-admin email address."))
        }
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Display name must be at least 2 characters."))
        }

        val path = "admins/$cleanUid"
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val adminRef = db.collection("admins").document(cleanUid)
            val logId = newAuditLogId("addadmin")
            val logRef = db.collection("admin_audit_logs").document(logId)

            val batch = db.batch()
            batch.set(
                adminRef,
                hashMapOf(
                    "uid" to cleanUid,
                    "email" to cleanEmail,
                    "displayName" to cleanName,
                    "addedByUid" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                logRef,
                buildAuditLogMap(
                    logId = logId,
                    actionType = "add_admin",
                    adminUid = adminUid,
                    adminEmail = adminEmail,
                    targetUid = cleanUid,
                    targetName = cleanName,
                    summary = "Granted co-admin access to $cleanName ($cleanEmail)",
                    reason = null
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeAdminUser(targetUid: String, targetName: String): Result<Unit> {
        val cleanUid = targetUid.trim()
        if (cleanUid.isBlank()) return Result.failure(IllegalArgumentException("Invalid co-admin UID."))
        val path = "admins/$cleanUid"
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            if (cleanUid == adminUid) {
                return Result.failure(IllegalArgumentException("You cannot remove your own admin access."))
            }
            val adminRef = db.collection("admins").document(cleanUid)
            val logId = newAuditLogId("rmadmin")
            val logRef = db.collection("admin_audit_logs").document(logId)

            val batch = db.batch()
            batch.delete(adminRef)
            batch.set(
                logRef,
                buildAuditLogMap(
                    logId = logId,
                    actionType = "remove_admin",
                    adminUid = adminUid,
                    adminEmail = adminEmail,
                    targetUid = cleanUid,
                    targetName = targetName.ifBlank { cleanUid.take(20) },
                    summary = "Revoked co-admin access for ${targetName.ifBlank { cleanUid }}",
                    reason = null
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- TOURNAMENT SCHEDULE, QUESTION BANK & LOBBY MUTATIONS ---

    suspend fun saveTournamentSettings(
        startHourIst: Int,
        startMinuteIst: Int,
        entryWindowMinutes: Int,
        resultHourIst: Int = TournamentScheduleEngine.RESULT_HOUR_IST,
        resultMinuteIst: Int = TournamentScheduleEngine.RESULT_MINUTE_IST,
        totalQuestions: Int,
        timeLimitMinutes: Int,
        passMark: Double,
        paused: Boolean,
        announcement: String?,
        announcementTitle: String? = null,
        announcementPriority: String? = null
    ): Result<Unit> {
        val safeHour = startHourIst.coerceIn(0, 23)
        val safeMinute = startMinuteIst.coerceIn(0, 59)
        val safeWindow = entryWindowMinutes.coerceIn(5, 60)
        val safeResultHour = resultHourIst.coerceIn(0, 23)
        val safeResultMinute = resultMinuteIst.coerceIn(0, 59)
        val safeQuestions = totalQuestions.coerceIn(5, 50)
        val safeTime = timeLimitMinutes.coerceIn(5, 30)
        val safePass = passMark.coerceIn(1.0, safeQuestions.toDouble())
        val cleanAnnouncement = announcement?.trim()?.take(240)?.ifBlank { null }
        val cleanTitle = announcementTitle?.trim()?.take(80)?.ifBlank { null }
        val cleanPriority = announcementPriority?.trim()?.lowercase()?.takeIf {
            it in setOf(AnnouncementPriority.INFO, AnnouncementPriority.IMPORTANT, AnnouncementPriority.URGENT)
        }

        val path = "app_config/tournament_settings"
        return try {
            requireAdminUid()
            val payload = hashMapOf<String, Any>(
                "startHourIst" to safeHour,
                "startMinuteIst" to safeMinute,
                "entryWindowMinutes" to safeWindow,
                "resultHourIst" to safeResultHour,
                "resultMinuteIst" to safeResultMinute,
                "totalQuestions" to safeQuestions,
                "timeLimitMinutes" to safeTime,
                "passMark" to safePass,
                "paused" to paused,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanAnnouncement != null) {
                payload["announcement"] = cleanAnnouncement
            }
            if (cleanTitle != null) {
                payload["announcementTitle"] = cleanTitle
            }
            if (cleanPriority != null) {
                payload["announcementPriority"] = cleanPriority
            }
            db.collection("app_config").document("tournament_settings").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAnnouncementAsAdmin(
        currentSettings: TournamentSettings,
        title: String?,
        message: String?,
        priority: String?
    ): Result<Unit> {
        val cleanTitle = title?.trim()?.take(80)?.ifBlank { null }
        val cleanMessage = message?.trim()?.take(240)?.ifBlank { null }
        val cleanPriority = AnnouncementPriority.normalize(priority)
        val path = "app_config/tournament_settings"
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val payload = hashMapOf<String, Any>(
                "startHourIst" to currentSettings.startHourIst.coerceIn(0, 23),
                "startMinuteIst" to currentSettings.startMinuteIst.coerceIn(0, 59),
                "entryWindowMinutes" to currentSettings.entryWindowMinutes.coerceIn(5, 60),
                "resultHourIst" to currentSettings.resultHourIst.coerceIn(0, 23),
                "resultMinuteIst" to currentSettings.resultMinuteIst.coerceIn(0, 59),
                "totalQuestions" to currentSettings.totalQuestions.coerceIn(5, 50),
                "timeLimitMinutes" to currentSettings.timeLimitMinutes.coerceIn(5, 30),
                "passMark" to currentSettings.passMark.coerceIn(1.0, currentSettings.totalQuestions.coerceIn(5, 50).toDouble()),
                "paused" to currentSettings.paused,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanMessage != null) payload["announcement"] = cleanMessage
            if (cleanTitle != null) payload["announcementTitle"] = cleanTitle
            if (cleanMessage != null || cleanTitle != null) {
                payload["announcementPriority"] = cleanPriority
            }
            val batch = db.batch()
            batch.set(db.collection("app_config").document("tournament_settings"), payload)
            val logId = newAuditLogId("announce")
            val summary = if (cleanMessage == null && cleanTitle == null) {
                "Cleared app-wide student announcement banner"
            } else {
                "Published [${cleanPriority.uppercase()}] announcement: ${(cleanTitle ?: cleanMessage.orEmpty()).take(120)}"
            }
            batch.set(
                db.collection("admin_audit_logs").document(logId),
                buildAuditLogMap(
                    logId = logId,
                    actionType = "update_announcement",
                    adminUid = adminUid,
                    adminEmail = adminEmail,
                    targetUid = "tournament_settings",
                    targetName = "App Announcement",
                    summary = summary,
                    reason = null,
                    pointsDelta = 0L,
                    previousPoints = 0L,
                    newPoints = 0L,
                    monthlySynced = false
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStreakSettingsAsAdmin(settings: StreakSettings): Result<Unit> {
        val cfg = settings.normalized()
        val path = "app_config/streak_settings"
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val payload = hashMapOf<String, Any>(
                "enabled" to cfg.enabled,
                "day1Bonus" to cfg.day1Bonus,
                "day2Bonus" to cfg.day2Bonus,
                "day3Bonus" to cfg.day3Bonus,
                "day4Bonus" to cfg.day4Bonus,
                "day5PlusBonus" to cfg.day5PlusBonus,
                "milestone3Bonus" to cfg.milestone3Bonus,
                "milestone7Bonus" to cfg.milestone7Bonus,
                "milestone14Bonus" to cfg.milestone14Bonus,
                "milestone30Bonus" to cfg.milestone30Bonus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(db.collection("app_config").document("streak_settings"), payload)
            val logId = newAuditLogId("streakcfg")
            val stateLabel = if (cfg.enabled) "Active" else "Paused"
            batch.set(
                db.collection("admin_audit_logs").document(logId),
                buildAuditLogMap(
                    logId = logId,
                    actionType = "update_streak_settings",
                    adminUid = adminUid,
                    adminEmail = adminEmail,
                    targetUid = "streak_settings",
                    targetName = "Daily Streak Config",
                    summary = "Streak rules ($stateLabel): D1..5+ = ${cfg.day1Bonus}/${cfg.day2Bonus}/${cfg.day3Bonus}/${cfg.day4Bonus}/${cfg.day5PlusBonus}; M3/7/14/30 = ${cfg.milestone3Bonus}/${cfg.milestone7Bonus}/${cfg.milestone14Bonus}/${cfg.milestone30Bonus}",
                    reason = null,
                    pointsDelta = 0L,
                    previousPoints = 0L,
                    newPoints = 0L,
                    monthlySynced = false
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- TAMIL NADU SCHOOLS & COLLEGES DIRECTORY MODERATION ---

    suspend fun saveInstitutionAsAdmin(
        existing: InstitutionDirectoryEntry?,
        name: String,
        type: String,
        district: String,
        verified: Boolean,
        currentDirectory: List<InstitutionDirectoryEntry>
    ): Result<InstitutionDirectoryEntry> {
        val cleanName = name.trim().replace(Regex("\\s+"), " ").take(120)
        val canonicalDistrict = TamilNaduDistricts.findByName(district)?.englishName
        val cleanType = when (type) {
            InstitutionType.COLLEGE -> InstitutionType.COLLEGE
            else -> InstitutionType.SCHOOL
        }
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Institution name must be at least 2 characters."))
        }
        if (canonicalDistrict.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Select a valid Tamil Nadu district."))
        }

        val normalizedKey = InstitutionDirectoryUtils.buildNormalizedKey(canonicalDistrict, cleanName)
        val isEditing = existing != null && existing.effectiveId.isNotBlank()
        val docId = if (isEditing) {
            existing!!.effectiveId
        } else {
            val duplicate = InstitutionDirectoryUtils.findDuplicate(currentDirectory, canonicalDistrict, cleanName)
            if (duplicate != null) {
                return Result.failure(IllegalArgumentException("This institution already exists in $canonicalDistrict."))
            }
            InstitutionDirectoryUtils.buildInstitutionId(canonicalDistrict, cleanName)
        }

        val docRef = db.collection("institutions").document(docId)
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val snap = docRef.get().await()
            val batch = db.batch()
            if (snap.exists()) {
                val createdByUid = snap.getString("createdByUid").orEmpty().ifBlank { adminUid }
                val existingCreatedAt = snap.getTimestamp("createdAt")
                val updateMap = hashMapOf<String, Any>(
                    "institutionId" to docId,
                    "name" to cleanName,
                    "type" to cleanType,
                    "district" to canonicalDistrict,
                    "normalizedKey" to normalizedKey,
                    "verified" to verified,
                    "visibility" to "public_institutions",
                    "createdByUid" to createdByUid
                )
                if (existingCreatedAt != null) {
                    updateMap["createdAt"] = existingCreatedAt
                }
                batch.update(docRef, updateMap)
            } else {
                batch.set(
                    docRef,
                    mapOf(
                        "institutionId" to docId,
                        "name" to cleanName,
                        "type" to cleanType,
                        "district" to canonicalDistrict,
                        "normalizedKey" to normalizedKey,
                        "verified" to verified,
                        "visibility" to "public_institutions",
                        "createdByUid" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val logId = newAuditLogId("inst")
            val verb = if (isEditing) "Updated" else "Added"
            val verifiedTag = if (verified) "Verified" else "Unverified"
            batch.set(
                db.collection("admin_audit_logs").document(logId),
                buildAuditLogMap(
                    logId = logId,
                    actionType = "save_institution",
                    adminUid = adminUid,
                    adminEmail = adminEmail,
                    targetUid = docId,
                    targetName = cleanName.take(80),
                    summary = "$verb $cleanType in $canonicalDistrict ($verifiedTag): $cleanName",
                    reason = null,
                    pointsDelta = 0L,
                    previousPoints = 0L,
                    newPoints = 0L,
                    monthlySynced = false
                )
            )
            batch.commit().await()

            Result.success(
                InstitutionDirectoryEntry(
                    docId = docId,
                    institutionId = docId,
                    name = cleanName,
                    type = cleanType,
                    district = canonicalDistrict,
                    normalizedKey = normalizedKey,
                    verified = verified,
                    visibility = "public_institutions",
                    createdByUid = existing?.createdByUid?.ifBlank { adminUid } ?: adminUid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun setInstitutionVerifiedAsAdmin(
        entry: InstitutionDirectoryEntry,
        verified: Boolean
    ): Result<Unit> {
        val docId = entry.effectiveId
        if (docId.isBlank()) return Result.failure(IllegalArgumentException("Invalid institution ID."))
        val docRef = db.collection("institutions").document(docId)
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val snap = docRef.get().await()
            val batch = db.batch()
            if (snap.exists()) {
                batch.update(docRef, "verified", verified)
            } else {
                batch.set(
                    docRef,
                    mapOf(
                        "institutionId" to docId,
                        "name" to entry.name.trim().take(120),
                        "type" to if (entry.type == InstitutionType.COLLEGE) InstitutionType.COLLEGE else InstitutionType.SCHOOL,
                        "district" to entry.district.trim().take(60),
                        "normalizedKey" to entry.normalizedKey.ifBlank {
                            InstitutionDirectoryUtils.buildNormalizedKey(entry.district, entry.name)
                        },
                        "verified" to verified,
                        "visibility" to "public_institutions",
                        "createdByUid" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val logId = newAuditLogId("verinst")
            val verb = if (verified) "Verified" else "Marked unverified"
            batch.set(
                db.collection("admin_audit_logs").document(logId),
                buildAuditLogMap(
                    logId = logId,
                    actionType = "verify_institution",
                    adminUid = adminUid,
                    adminEmail = adminEmail,
                    targetUid = docId,
                    targetName = entry.name.take(80),
                    summary = "$verb institution (${entry.district}): ${entry.name}",
                    reason = null,
                    pointsDelta = 0L,
                    previousPoints = 0L,
                    newPoints = 0L,
                    monthlySynced = false
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteInstitutionAsAdmin(entry: InstitutionDirectoryEntry): Result<Unit> {
        val docId = entry.effectiveId
        if (docId.isBlank()) return Result.failure(IllegalArgumentException("Invalid institution ID."))
        val docRef = db.collection("institutions").document(docId)
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val batch = db.batch()
            batch.delete(docRef)
            val logId = newAuditLogId("delinst")
            batch.set(
                db.collection("admin_audit_logs").document(logId),
                buildAuditLogMap(
                    logId = logId,
                    actionType = "delete_institution",
                    adminUid = adminUid,
                    adminEmail = adminEmail,
                    targetUid = docId,
                    targetName = entry.name.take(80),
                    summary = "Deleted institution (${entry.district}): ${entry.name}",
                    reason = null,
                    pointsDelta = 0L,
                    previousPoints = 0L,
                    newPoints = 0L,
                    monthlySynced = false
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveQuestionAsAdmin(
        existing: TextbookQuestion?,
        standard: Int,
        subject: String,
        difficulty: String,
        prompt: String,
        correctAnswer: String,
        wrongAnswers: List<String>,
        explanation: String
    ): Result<Unit> {
        val safeStandard = standard.coerceIn(6, 12)
        val cleanSubject = subject.trim().take(60)
        val cleanDifficulty = difficulty.trim().take(30).ifBlank { "நடுத்தரம்" }
        val cleanPrompt = prompt.trim().take(500)
        val cleanCorrect = correctAnswer.trim().take(200)
        val cleanWrongs = wrongAnswers.map { it.trim().take(200) }.filter { it.isNotBlank() }
        val cleanExplanation = explanation.trim().take(400)

        if (cleanSubject.length < 2) return Result.failure(IllegalArgumentException("Subject must be at least 2 characters."))
        if (cleanPrompt.length < 5) return Result.failure(IllegalArgumentException("Question prompt must be at least 5 characters."))
        if (cleanCorrect.isEmpty()) return Result.failure(IllegalArgumentException("Correct answer is required."))
        if (cleanWrongs.size != 3) return Result.failure(IllegalArgumentException("Exactly 3 wrong answer distractors are required."))
        if (cleanWrongs.any { it.equals(cleanCorrect, ignoreCase = true) } || cleanWrongs.distinct().size != 3) {
            return Result.failure(IllegalArgumentException("All 4 answer choices must be unique."))
        }
        if (cleanExplanation.length < 3) return Result.failure(IllegalArgumentException("Explanation must be at least 3 characters."))

        val shuffledOptions = (listOf(cleanCorrect) + cleanWrongs).shuffled()
        val correctIndex = shuffledOptions.indexOf(cleanCorrect).coerceIn(0, 3)
        val category = "வகுப்பு $safeStandard • $cleanSubject".take(80)

        var path = "question_bank"
        return try {
            val adminUid = requireAdminUid()
            val docId = existing?.docId?.takeIf { it.isNotBlank() }
                ?: "q_adm_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val docRef = db.collection("question_bank").document(docId)
            path = docRef.path

            if (existing == null) {
                val payload = mapOf<String, Any>(
                    "standard" to safeStandard,
                    "subject" to cleanSubject,
                    "category" to category,
                    "difficulty" to cleanDifficulty,
                    "prompt" to cleanPrompt,
                    "correctAnswer" to cleanCorrect,
                    "wrongAnswers" to cleanWrongs,
                    "options" to shuffledOptions,
                    "correctIndex" to correctIndex,
                    "explanation" to cleanExplanation,
                    "visibility" to "public_question_bank",
                    "createdByUid" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf<String, Any>(
                    "standard" to safeStandard,
                    "subject" to cleanSubject,
                    "category" to category,
                    "difficulty" to cleanDifficulty,
                    "prompt" to cleanPrompt,
                    "correctAnswer" to cleanCorrect,
                    "wrongAnswers" to cleanWrongs,
                    "options" to shuffledOptions,
                    "correctIndex" to correctIndex,
                    "explanation" to cleanExplanation
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existing == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteQuestionAsAdmin(questionId: String): Result<Unit> {
        val path = "question_bank/$questionId"
        return try {
            requireAdminUid()
            db.collection("question_bank").document(questionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun removeLobbyEntryAsAdmin(registrationId: String): Result<Unit> {
        val path = "tournament_lobby/$registrationId"
        return try {
            requireAdminUid()
            db.collection("tournament_lobby").document(registrationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically edit a live tournament leaderboard entry as an admin:
     * updates tournament_submissions/{dateKey}_{uid}, students/{uid}/attempts/{dateKey} (if present),
     * students/{uid} (rewardPoints & totalScore delta), monthly_rankings/{monthKey}_{uid} (score & duration delta),
     * and records an immutable admin_audit_logs entry.
     */
    suspend fun editTournamentSubmissionAsAdmin(
        existing: TournamentSubmission,
        rank: Int,
        adminRankOverride: Boolean,
        totalQuestions: Int,
        correctCount: Int,
        wrongCount: Int,
        score: Double,
        passed: Boolean,
        durationSeconds: Int,
        pointsEarned: Long,
        pointsAllocated: Boolean,
        maxDurationMillis: Long = DailyExamRules.TIME_LIMIT_MILLIS,
        reason: String? = null
    ): Result<LeaderboardEntryEditOutcome> {
        val targetUid = existing.uid.trim()
        val dateKey = existing.dateKey.trim()
        if (targetUid.isBlank() || dateKey.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid leaderboard entry identifier."))
        }

        val safeTotal = totalQuestions.coerceIn(5, 50)
        val safeCorrect = correctCount.coerceIn(0, safeTotal)
        val safeWrong = wrongCount.coerceIn(0, safeTotal - safeCorrect)
        if (correctCount + wrongCount > safeTotal) {
            return Result.failure(IllegalArgumentException("Correct + Wrong answers cannot exceed Total Questions ($safeTotal)."))
        }
        val safeUnanswered = (safeTotal - safeCorrect - safeWrong).coerceAtLeast(0)
        val safeScore = score.coerceIn(-safeTotal.toDouble(), safeTotal.toDouble())
        val safeRank = rank.coerceIn(1, 1_000_000)
        val safeDurationMillis = (durationSeconds.toLong() * 1000L)
            .coerceIn(1_000L, maxDurationMillis.coerceAtLeast(60_000L))
        val validPoints = setOf(0L, 5L, 10L, 20L, 50L)
        val tierPoints = if (!passed) {
            0L
        } else if (pointsEarned in validPoints) {
            pointsEarned
        } else {
            DailyExamRules.rewardPointsForRank(safeRank, true)
        }
        val effectiveStoredPoints = if (pointsAllocated) tierPoints else 0L
        val cleanReason = reason?.trim()?.take(240)?.ifBlank { null }
        val monthKey = existing.monthKey.ifBlank { dateKey.take(7) }
        val submissionId = existing.docId.ifBlank { "${dateKey}_$targetUid" }
        val path = "tournament_submissions/$submissionId"

        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val submissionRef = db.collection("tournament_submissions").document(submissionId)
            val attemptRef = db.collection("students").document(targetUid)
                .collection("attempts").document(dateKey)
            val studentRef = db.collection("students").document(targetUid)
            val monthlyRef = db.collection("monthly_rankings").document("${monthKey}_$targetUid")
            val logId = newAuditLogId("lbedit")
            val logRef = db.collection("admin_audit_logs").document(logId)

            val outcome = db.runTransaction { tx ->
                // All reads first
                val subSnap = tx.get(submissionRef)
                if (!subSnap.exists()) {
                    throw IllegalStateException("Tournament leaderboard entry not found.")
                }
                val attemptSnap = tx.get(attemptRef)
                val studentSnap = tx.get(studentRef)
                val monthlySnap = tx.get(monthlyRef)

                val cleanName = (studentSnap.getString("displayName")
                    ?: subSnap.getString("studentName")
                    ?: existing.studentName)
                    .trim().take(80).ifBlank { "தமிழ் மாணவர்" }
                val cleanSchool = (studentSnap.getString("schoolName")
                    ?: subSnap.getString("schoolName")
                    ?: existing.schoolName)
                    .trim().take(120).ifBlank { "அரசு பள்ளி" }
                val cleanGrade = (studentSnap.getString("gradeLevel")
                    ?: subSnap.getString("gradeLevel")
                    ?: existing.gradeLevel)
                    .trim().take(40).ifBlank { "அனைத்து வயது" }

                val prevSubPoints = (subSnap.get("pointsEarned") as? Number)?.toLong() ?: 0L
                val prevSubAllocated = subSnap.getBoolean("pointsAllocated") ?: (prevSubPoints > 0L)
                val prevCreditedPoints = if (prevSubAllocated || prevSubPoints > 0L) prevSubPoints else 0L
                val newCreditedPoints = effectiveStoredPoints
                val pointsDelta = newCreditedPoints - prevCreditedPoints

                val prevCorrect = (subSnap.get("correctCount") as? Number)?.toLong() ?: existing.correctCount
                val correctDelta = safeCorrect.toLong() - prevCorrect
                val prevDuration = (subSnap.get("durationMillis") as? Number)?.toLong() ?: existing.durationMillis
                val durationDelta = safeDurationMillis - prevDuration

                val previousWallet = if (studentSnap.exists()) {
                    (studentSnap.get("rewardPoints") as? Number)?.toLong()?.coerceIn(0L, 1_000_000L) ?: 0L
                } else {
                    0L
                }
                val newWallet = (previousWallet + pointsDelta).coerceIn(0L, 1_000_000L)
                val appliedWalletDelta = newWallet - previousWallet

                // 1. Update public daily leaderboard entry
                tx.update(
                    submissionRef,
                    mapOf<String, Any>(
                        "studentName" to cleanName,
                        "schoolName" to cleanSchool,
                        "gradeLevel" to cleanGrade,
                        "score" to safeScore,
                        "correctCount" to safeCorrect.toLong(),
                        "wrongCount" to safeWrong.toLong(),
                        "unansweredCount" to safeUnanswered.toLong(),
                        "totalQuestions" to safeTotal.toLong(),
                        "passed" to passed,
                        "rank" to safeRank.toLong(),
                        "adminRankOverride" to adminRankOverride,
                        "durationMillis" to safeDurationMillis,
                        "pointsEarned" to newCreditedPoints,
                        "pointsAllocated" to pointsAllocated
                    )
                )

                // 2. Update student's private quiz attempt (if present)
                if (attemptSnap.exists()) {
                    tx.update(
                        attemptRef,
                        mapOf<String, Any>(
                            "score" to safeScore,
                            "correctCount" to safeCorrect.toLong(),
                            "wrongCount" to safeWrong.toLong(),
                            "unansweredCount" to safeUnanswered.toLong(),
                            "totalQuestions" to safeTotal.toLong(),
                            "passed" to passed,
                            "rank" to safeRank.toLong(),
                            "adminRankOverride" to adminRankOverride,
                            "durationMillis" to safeDurationMillis,
                            "pointsEarned" to newCreditedPoints,
                            "pointsAllocated" to pointsAllocated
                        )
                    )
                }

                // 3. Sync student's wallet rewardPoints & totalScore
                if (studentSnap.exists()) {
                    val prevTotalScore = (studentSnap.get("totalScore") as? Number)?.toLong() ?: 0L
                    val newTotalScore = (prevTotalScore + correctDelta).coerceIn(0L, 1_000_000L)
                    tx.update(
                        studentRef,
                        mapOf<String, Any>(
                            "rewardPoints" to newWallet,
                            "totalScore" to newTotalScore,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                // 4. Sync monthly leaderboard standing
                val monthlySynced = if (monthlySnap.exists()) {
                    val prevMonthlyScore = (monthlySnap.get("monthlyScore") as? Number)?.toLong() ?: 0L
                    val newMonthlyScore = (prevMonthlyScore + pointsDelta).coerceIn(0L, 1_000_000L)
                    val prevMonthlyDur = (monthlySnap.get("totalDurationMillis") as? Number)?.toLong() ?: 0L
                    val newMonthlyDur = (prevMonthlyDur + durationDelta).coerceIn(0L, 2_678_400_000L)
                    tx.update(
                        monthlyRef,
                        mapOf<String, Any>(
                            "studentName" to cleanName,
                            "schoolName" to cleanSchool,
                            "gradeLevel" to cleanGrade,
                            "monthlyScore" to newMonthlyScore,
                            "totalDurationMillis" to newMonthlyDur,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    true
                } else {
                    false
                }

                // 5. Append immutable admin audit log
                val summaryText = "Edited live leaderboard ($dateKey): Rank #$safeRank" +
                    (if (adminRankOverride) " [Pinned]" else "") +
                    " • Score ${DailyExamRules.formatScore(safeScore)}/$safeTotal" +
                    " (✓$safeCorrect ✗$safeWrong ⏭$safeUnanswered • ${durationSeconds}s)" +
                    " • Points: ${if (pointsAllocated) "+$newCreditedPoints Allocated" else "Pending Result Time"}"
                tx.set(
                    logRef,
                    buildAuditLogMap(
                        logId = logId,
                        actionType = "edit_leaderboard_entry",
                        adminUid = adminUid,
                        adminEmail = adminEmail,
                        targetUid = targetUid,
                        targetName = cleanName,
                        summary = summaryText,
                        reason = cleanReason,
                        pointsDelta = appliedWalletDelta,
                        previousPoints = previousWallet,
                        newPoints = newWallet,
                        monthlySynced = monthlySynced
                    )
                )

                LeaderboardEntryEditOutcome(
                    studentName = cleanName,
                    rank = safeRank,
                    netScore = safeScore,
                    pointsEarned = newCreditedPoints,
                    pointsAllocated = pointsAllocated,
                    pointsDelta = appliedWalletDelta,
                    newWalletBalance = newWallet
                )
            }.await()

            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- REWARD CATALOG & CLAIMS MUTATIONS ---

    suspend fun seedDefaultRewardCatalogIfEmpty(): Result<Unit> {
        val path = "reward_catalog"
        return try {
            requireAdminUid()
            val existing = db.collection(path)
                .whereEqualTo("visibility", "public_catalog")
                .get()
                .await()
            if (!existing.isEmpty) return Result.success(Unit)

            val batch = db.batch()
            RewardCatalog.items.forEachIndexed { idx, item ->
                val ref = db.collection(path).document(item.id)
                batch.set(
                    ref,
                    mapOf<String, Any>(
                        "rewardId" to item.id,
                        "title" to item.title.take(100),
                        "subtitle" to item.subtitle.take(240),
                        "category" to item.category.wireValue,
                        "pointsCost" to item.pointsCost.coerceIn(0L, 100_000L),
                        "badgeText" to item.badgeText.take(40).ifBlank { "சிறப்பு" },
                        "requiresMonthlyTopRank" to item.requiresMonthlyTopRank,
                        "active" to true,
                        "sortOrder" to (idx + 1),
                        "visibility" to "public_catalog",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveRewardCatalogItem(
        existing: RewardCatalogRecord?,
        title: String,
        subtitle: String,
        category: RewardCategory,
        pointsCost: Long,
        badgeText: String,
        requiresMonthlyTopRank: Boolean,
        active: Boolean,
        sortOrder: Int
    ): Result<Unit> {
        val cleanTitle = title.trim().take(100)
        val cleanSubtitle = subtitle.trim().take(240)
        val cleanBadge = badgeText.trim().take(40).ifBlank { "சிறப்பு" }
        val safeCost = if (requiresMonthlyTopRank && pointsCost == 0L) {
            0L
        } else {
            pointsCost.coerceIn(0L, 1_000_000L)
        }
        val safeSort = sortOrder.coerceIn(0, 10_000)

        if (cleanTitle.length < 2) return Result.failure(IllegalArgumentException("Reward title must be at least 2 characters."))
        if (cleanSubtitle.length < 2) return Result.failure(IllegalArgumentException("Reward subtitle must be at least 2 characters."))
        if (!requiresMonthlyTopRank && safeCost < PrizeValuePolicy.MIN_REDEEM_POINTS) {
            return Result.failure(
                IllegalArgumentException("Paid rewards require at least ${PrizeValuePolicy.MIN_REDEEM_POINTS} points (₹${PrizeValuePolicy.MIN_REDEEM_RUPEES} worth).")
            )
        }

        var path = "reward_catalog"
        return try {
            requireAdminUid()
            val rewardId = existing?.rewardId?.takeIf { it.isNotBlank() }
                ?: existing?.docId?.takeIf { it.isNotBlank() }
                ?: "rw_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val docRef = db.collection("reward_catalog").document(rewardId)
            path = docRef.path

            if (existing == null) {
                val payload = mapOf<String, Any>(
                    "rewardId" to rewardId,
                    "title" to cleanTitle,
                    "subtitle" to cleanSubtitle,
                    "category" to category.wireValue,
                    "pointsCost" to safeCost,
                    "badgeText" to cleanBadge,
                    "requiresMonthlyTopRank" to requiresMonthlyTopRank,
                    "active" to active,
                    "sortOrder" to safeSort,
                    "visibility" to "public_catalog",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf<String, Any>(
                    "title" to cleanTitle,
                    "subtitle" to cleanSubtitle,
                    "category" to category.wireValue,
                    "pointsCost" to safeCost,
                    "badgeText" to cleanBadge,
                    "requiresMonthlyTopRank" to requiresMonthlyTopRank,
                    "active" to active,
                    "sortOrder" to safeSort,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existing == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRewardActive(record: RewardCatalogRecord, active: Boolean): Result<Unit> {
        val rewardId = record.rewardId.ifBlank { record.docId }
        val path = "reward_catalog/$rewardId"
        return try {
            requireAdminUid()
            db.collection("reward_catalog").document(rewardId).update(
                mapOf<String, Any>(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRewardCatalogItem(rewardId: String): Result<Unit> {
        val path = "reward_catalog/$rewardId"
        return try {
            requireAdminUid()
            db.collection("reward_catalog").document(rewardId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRewardClaimStatus(
        studentUid: String,
        claimId: String,
        newStatus: String
    ): Result<Unit> {
        val safeStatus = if (newStatus == "issued") "issued" else "confirmed"
        val path = "students/$studentUid/reward_claims/$claimId"
        return try {
            requireAdminUid()
            db.collection("students").document(studentUid)
                .collection("reward_claims").document(claimId)
                .update("status", safeStatus)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun handleFlowError(
        error: Throwable,
        operation: OperationType,
        path: String,
        @Suppress("UNUSED_PARAMETER") uid: String
    ): Nothing {
        if (error is CancellationException) throw error
        handleFirestoreError(error, operation, path)
        throw error
    }

    companion object {
        const val ROOT_ADMIN_EMAIL = "manojkumar975192@gmail.com"
    }
}
