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
        reason: String? = null
    ): Result<Boolean> {
        val cleanUid = targetUid.trim()
        val cleanName = displayName.trim().take(80)
        val cleanSchool = schoolName.trim().take(120)
        val cleanGrade = gradeLevel.trim().take(40).ifBlank { "அனைத்து வயது" }
        val cleanReason = reason?.trim()?.take(240)?.ifBlank { null }

        if (cleanUid.isBlank()) return Result.failure(IllegalArgumentException("Invalid student UID."))
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Name must be at least 2 characters."))
        if (cleanSchool.length < 2) return Result.failure(IllegalArgumentException("School name must be at least 2 characters."))

        val path = "students/$cleanUid"
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val monthKey = LeagueTimeUtils.currentMonthKey()
            val studentRef = db.collection("students").document(cleanUid)
            val monthlyRef = db.collection("monthly_rankings").document("${monthKey}_$cleanUid")
            val logId = newAuditLogId("profile")
            val logRef = db.collection("admin_audit_logs").document(logId)

            val monthlySynced = db.runTransaction { tx ->
                // All reads MUST execute before any writes in a Firestore transaction
                val studentSnap = tx.get(studentRef)
                if (!studentSnap.exists()) {
                    throw IllegalStateException("Student account not found.")
                }
                val monthlySnap = tx.get(monthlyRef)

                val currentPoints = (studentSnap.getLong("rewardPoints") ?: 0L).coerceIn(0L, 1_000_000L)
                val studentUpdates = hashMapOf<String, Any?>(
                    "displayName" to cleanName,
                    "schoolName" to cleanSchool,
                    "gradeLevel" to cleanGrade,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.update(studentRef, studentUpdates)

                val synced = if (monthlySnap.exists()) {
                    tx.update(
                        monthlyRef,
                        mapOf(
                            "studentName" to cleanName,
                            "schoolName" to cleanSchool,
                            "gradeLevel" to cleanGrade,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    true
                } else {
                    false
                }

                tx.set(
                    logRef,
                    buildAuditLogMap(
                        logId = logId,
                        actionType = "edit_profile",
                        adminUid = adminUid,
                        adminEmail = adminEmail,
                        targetUid = cleanUid,
                        targetName = cleanName,
                        summary = "Updated profile: $cleanName ($cleanSchool • $cleanGrade)",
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
        totalQuestions: Int,
        timeLimitMinutes: Int,
        passMark: Double,
        paused: Boolean,
        announcement: String?
    ): Result<Unit> {
        val safeHour = startHourIst.coerceIn(0, 23)
        val safeMinute = startMinuteIst.coerceIn(0, 59)
        val safeWindow = entryWindowMinutes.coerceIn(5, 60)
        val safeQuestions = totalQuestions.coerceIn(5, 50)
        val safeTime = timeLimitMinutes.coerceIn(5, 30)
        val safePass = passMark.coerceIn(1.0, safeQuestions.toDouble())
        val cleanAnnouncement = announcement?.trim()?.take(200)?.ifBlank { null }

        val path = "app_config/tournament_settings"
        return try {
            requireAdminUid()
            val payload = hashMapOf<String, Any>(
                "startHourIst" to safeHour,
                "startMinuteIst" to safeMinute,
                "entryWindowMinutes" to safeWindow,
                "totalQuestions" to safeQuestions,
                "timeLimitMinutes" to safeTime,
                "passMark" to safePass,
                "paused" to paused,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanAnnouncement != null) {
                payload["announcement"] = cleanAnnouncement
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
