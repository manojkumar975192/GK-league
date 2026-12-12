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
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

private const val TAG = "SecurityAlertRepo"

/**
 * Shared helpers for constructing immutable Point Ledger payloads and logging/triaging
 * real-time Security Alerts across GK League.
 */
object PointLedgerFactory {
    fun newEntryId(prefix: String): String {
        val cleanPrefix = prefix.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(12).ifBlank { "pl" }
        return "${cleanPrefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    }

    fun buildPayload(
        entryId: String,
        uid: String,
        dateKey: String,
        source: String,
        delta: Long,
        balanceBefore: Long,
        balanceAfter: Long,
        referenceId: String,
        note: String
    ): Map<String, Any> {
        return mapOf(
            "entryId" to entryId.take(64),
            "uid" to uid.take(128),
            "dateKey" to dateKey,
            "source" to source,
            "delta" to delta.coerceIn(-100_000L, 100_000L),
            "balanceBefore" to balanceBefore.coerceIn(0L, 1_000_000L),
            "balanceAfter" to balanceAfter.coerceIn(0L, 1_000_000L),
            "referenceId" to referenceId.trim().take(128).ifBlank { entryId },
            "note" to note.trim().take(200).ifBlank { PointLedgerSource.label(source) },
            "createdAt" to FieldValue.serverTimestamp()
        )
    }
}

class SecurityAlertRepository(
    context: Context,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val appContext = context.applicationContext
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    /**
     * Logs a real-time Security Alert into `/security_alerts/{alertId}` so signed-in Admins
     * receive an instant notification and see it in the Admin Security tab.
     * Best-effort: never crashes student flows if offline or already deduplicated.
     */
    suspend fun logStudentSecurityAlert(
        uid: String,
        studentName: String,
        schoolName: String? = null,
        district: String? = null,
        alertType: String,
        severity: String = SecurityAlertSeverity.HIGH,
        summary: String,
        details: String? = null,
        dailyPointsSnapshot: Long = 0L,
        totalPointsSnapshot: Long = 0L,
        dateKey: String = LeagueTimeUtils.todayDateKey(),
        dedupeKey: String? = null
    ): Result<String> {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank() || auth.currentUser == null) {
            return Result.failure(IllegalStateException("Not authenticated"))
        }
        val alertId = if (!dedupeKey.isNullOrBlank()) {
            dedupeKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64)
        } else {
            "sa_${dateKey.replace("-", "")}_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        }
        val alertRef = db.collection("security_alerts").document(alertId)
        return try {
            val payload = hashMapOf<String, Any>(
                "alertId" to alertId,
                "uid" to cleanUid,
                "studentName" to studentName.trim().take(80).ifBlank { "Student" },
                "alertType" to alertType,
                "severity" to severity,
                "status" to SecurityAlertStatus.OPEN,
                "summary" to summary.trim().take(200).ifBlank { SecurityAlertType.label(alertType) },
                "dailyPointsSnapshot" to dailyPointsSnapshot.coerceIn(0L, 100_000L),
                "totalPointsSnapshot" to totalPointsSnapshot.coerceIn(0L, 1_000_000L),
                "dateKey" to dateKey,
                "createdAt" to FieldValue.serverTimestamp()
            )
            schoolName?.trim()?.take(120)?.takeIf { it.isNotBlank() }?.let { payload["schoolName"] = it }
            district?.trim()?.take(60)?.takeIf { it.isNotBlank() }?.let { payload["district"] = it }
            details?.trim()?.take(400)?.takeIf { it.isNotBlank() }?.let { payload["details"] = it }

            alertRef.set(payload).await()
            Result.success(alertId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // If deduplicated alert already exists (permission denied on update by student), treat gracefully
            Log.w(TAG, "Security alert log skipped or already recorded ($alertId): ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Real-time stream of all security alerts ordered newest-first (Admin only).
     */
    fun observeSecurityAlerts(limit: Long = 100L): Flow<List<SecurityAlert>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("security_alerts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.coerceIn(10L, 250L))
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        SecurityAlert::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "observeSecurityAlerts error: ${error.message}")
                    emit(emptyList())
                }
        )
    }

    /**
     * Real-time stream of a student's immutable Point Ledger (`students/{uid}/point_ledger`).
     */
    fun observeStudentPointLedger(uid: String, limit: Long = 80L): Flow<List<PointLedgerEntry>> = flow {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank() || auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("students").document(cleanUid)
                .collection("point_ledger")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.coerceIn(10L, 200L))
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        PointLedgerEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "observeStudentPointLedger error: ${error.message}")
                    emit(emptyList())
                }
        )
    }

    /**
     * Admin triage action: marks a security alert as `reviewed` or `dismissed` and writes
     * an immutable `admin_audit_logs` record atomically.
     */
    suspend fun updateSecurityAlertStatus(
        alert: SecurityAlert,
        newStatus: String,
        resolutionNote: String? = null
    ): Result<Unit> {
        val admin = auth.currentUser ?: return Result.failure(IllegalStateException("Admin not signed in"))
        val cleanStatus = when (newStatus) {
            SecurityAlertStatus.REVIEWED, SecurityAlertStatus.DISMISSED, SecurityAlertStatus.OPEN -> newStatus
            else -> SecurityAlertStatus.REVIEWED
        }
        val cleanNote = resolutionNote?.trim()?.take(240)?.ifBlank { null }
        val alertRef = db.collection("security_alerts").document(alert.alertId)
        val logId = "aud_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val auditRef = db.collection("admin_audit_logs").document(logId)
        val actionType = if (cleanStatus == SecurityAlertStatus.DISMISSED) {
            "dismiss_security_alert"
        } else {
            "review_security_alert"
        }

        return try {
            val batch = db.batch()
            val updateMap = hashMapOf<String, Any?>(
                "status" to cleanStatus,
                "reviewedByUid" to admin.uid,
                "reviewedAt" to FieldValue.serverTimestamp(),
                "resolutionNote" to cleanNote
            )
            batch.update(alertRef, updateMap)

            val auditMap = hashMapOf<String, Any>(
                "logId" to logId,
                "actionType" to actionType,
                "adminUid" to admin.uid,
                "adminEmail" to (admin.email ?: "admin@gkleague.app").take(120),
                "targetUid" to alert.uid.take(128),
                "targetName" to alert.studentName.take(80).ifBlank { "Student" },
                "summary" to "${if (cleanStatus == SecurityAlertStatus.DISMISSED) "Dismissed" else "Reviewed"} alert: ${SecurityAlertType.label(alert.alertType)}".take(240),
                "pointsDelta" to 0L,
                "previousPoints" to alert.totalPointsSnapshot.coerceIn(0L, 1_000_000L),
                "newPoints" to alert.totalPointsSnapshot.coerceIn(0L, 1_000_000L),
                "monthlySynced" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (cleanNote != null) auditMap["reason"] = cleanNote
            batch.set(auditRef, auditMap)

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, alertRef.path)
            Result.failure(e)
        }
    }
}
