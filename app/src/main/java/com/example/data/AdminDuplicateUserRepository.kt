package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class AdminDuplicateUserRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireAdminIdentity(): Pair<String, String> {
        val user = auth.currentUser
            ?: throw IllegalStateException("Please sign in with an authorized admin account.")
        val uid = user.uid.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with an authorized admin account.")
        val email = user.email?.trim()?.take(120)?.takeIf { it.length >= 3 } ?: "admin@gkleague.app"
        return uid to email
    }

    private fun newAuditLogId(prefix: String): String {
        val token = UUID.randomUUID().toString().replace("-", "").take(14)
        return "audit_${prefix}_$token"
    }

    private fun newDuplicateUid(): String {
        val token = UUID.randomUUID().toString().replace("-", "").take(14)
        return "dup_$token"
    }

    private fun buildAuditLogMap(
        logId: String,
        actionType: String,
        adminUid: String,
        adminEmail: String,
        targetUid: String,
        targetName: String,
        summary: String,
        reason: String? = null,
        pointsDelta: Long = 0L,
        previousPoints: Long = 0L,
        newPoints: Long = 0L,
        monthlySynced: Boolean = false
    ): HashMap<String, Any?> {
        return hashMapOf(
            "logId" to logId,
            "actionType" to actionType,
            "adminUid" to adminUid,
            "adminEmail" to adminEmail,
            "targetUid" to targetUid,
            "targetName" to targetName.trim().take(80).ifBlank { targetUid.take(24) },
            "summary" to summary.trim().take(240).ifBlank { actionType },
            "reason" to reason?.trim()?.take(240)?.ifBlank { null },
            "pointsDelta" to pointsDelta.coerceIn(-1_000_000L, 1_000_000L),
            "previousPoints" to previousPoints.coerceIn(0L, 1_000_000L),
            "newPoints" to newPoints.coerceIn(0L, 1_000_000L),
            "monthlySynced" to monthlySynced,
            "createdAt" to FieldValue.serverTimestamp()
        )
    }

    private fun buildDuplicateStudentPayload(
        dupUid: String,
        displayName: String,
        schoolName: String,
        gradeLevel: String,
        startingPoints: Long,
        clonedFromUid: String?,
        adminUid: String
    ): HashMap<String, Any?> {
        return hashMapOf(
            "uid" to dupUid,
            "displayName" to displayName,
            "schoolName" to schoolName,
            "gradeLevel" to gradeLevel,
            "rewardPoints" to startingPoints.coerceIn(0L, 1_000_000L),
            "totalScore" to 0L,
            "tournamentsCompleted" to 0L,
            "practiceTournamentsCompleted" to 0L,
            "currentStreak" to 0L,
            "bestStreak" to 0L,
            "lastPlayedDate" to null,
            "adRewardCountToday" to 0L,
            "adRewardDate" to null,
            "banned" to false,
            "banReason" to null,
            "bannedAt" to null,
            "managedByAdmin" to true,
            "clonedFromUid" to clonedFromUid?.trim()?.take(128)?.ifBlank { null },
            "createdByAdminUid" to adminUid,
            "categoryStats" to emptyMap<String, Map<String, Long>>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private fun buildLobbyPayload(
        uid: String,
        dateKey: String,
        studentName: String,
        schoolName: String,
        gradeLevel: String
    ): HashMap<String, Any> {
        return hashMapOf(
            "uid" to uid,
            "dateKey" to dateKey,
            "studentName" to studentName.trim().take(80),
            "schoolName" to schoolName.trim().take(120),
            "gradeLevel" to gradeLevel.trim().take(40).ifBlank { "அனைத்து வயது" },
            "visibility" to "public_lobby",
            "joinedAt" to FieldValue.serverTimestamp()
        )
    }

    /**
     * Create a single custom or cloned admin-managed duplicate user in Firestore,
     * optionally enrolling them into the upcoming 8:00 PM tournament lobby atomically.
     */
    suspend fun createDuplicateStudent(
        displayName: String,
        schoolName: String,
        gradeLevel: String,
        startingPoints: Long,
        clonedFromUid: String?,
        enrollInUpcomingLobby: Boolean,
        upcomingDateKey: String
    ): Result<String> {
        val cleanName = displayName.trim().take(80)
        val cleanSchool = schoolName.trim().take(120)
        val cleanGrade = gradeLevel.trim().take(40).ifBlank { "உயர்நிலைப் பள்ளி" }
        val safePoints = startingPoints.coerceIn(0L, 1_000_000L)

        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Name must be at least 2 characters."))
        if (cleanSchool.length < 2) return Result.failure(IllegalArgumentException("School name must be at least 2 characters."))

        val dupUid = newDuplicateUid()
        val path = "students/$dupUid"
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val batch = db.batch()
            val studentRef = db.collection("students").document(dupUid)
            batch.set(
                studentRef,
                buildDuplicateStudentPayload(
                    dupUid = dupUid,
                    displayName = cleanName,
                    schoolName = cleanSchool,
                    gradeLevel = cleanGrade,
                    startingPoints = safePoints,
                    clonedFromUid = clonedFromUid,
                    adminUid = adminUid
                )
            )

            if (enrollInUpcomingLobby) {
                val lobbyRef = db.collection("tournament_lobby").document("${upcomingDateKey}_$dupUid")
                batch.set(
                    lobbyRef,
                    buildLobbyPayload(
                        uid = dupUid,
                        dateKey = upcomingDateKey,
                        studentName = cleanName,
                        schoolName = cleanSchool,
                        gradeLevel = cleanGrade
                    )
                )
            }

            val logId = newAuditLogId("dupnew")
            val cloneTag = if (!clonedFromUid.isNullOrBlank()) " (cloned)" else ""
            val lobbyTag = if (enrollInUpcomingLobby) " & enrolled in $upcomingDateKey Lobby" else ""
            batch.set(
                db.collection("admin_audit_logs").document(logId),
                buildAuditLogMap(
                    logId = logId,
                    actionType = "create_duplicate_user",
                    adminUid = adminUid,
                    adminEmail = adminEmail,
                    targetUid = dupUid,
                    targetName = cleanName,
                    summary = "Created managed duplicate user$cloneTag: $cleanName ($cleanSchool)$lobbyTag",
                    newPoints = safePoints
                )
            )

            batch.commit().await()
            Result.success(dupUid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Bulk-generate 1..15 realistic Tamil Nadu admin-managed duplicate student profiles in Firestore,
     * optionally enrolling the entire batch into the upcoming 8:00 PM tournament lobby.
     */
    suspend fun bulkGenerateDuplicateStudents(
        count: Int,
        gradeLevel: String,
        startingPoints: Long,
        enrollInUpcomingLobby: Boolean,
        upcomingDateKey: String
    ): Result<Int> {
        val safeCount = count.coerceIn(1, 15)
        val cleanGrade = gradeLevel.trim().take(40).ifBlank { "வகுப்பு 10" }
        val safePoints = startingPoints.coerceIn(0L, 1_000_000L)

        val path = "students"
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val batch = db.batch()
            val shuffledNames = SAMPLE_TN_NAMES.shuffled()
            val shuffledSchools = SAMPLE_TN_SCHOOLS.shuffled()

            repeat(safeCount) { idx ->
                val dupUid = newDuplicateUid()
                val name = shuffledNames[idx % shuffledNames.size]
                val school = shuffledSchools[idx % shuffledSchools.size]

                batch.set(
                    db.collection("students").document(dupUid),
                    buildDuplicateStudentPayload(
                        dupUid = dupUid,
                        displayName = name,
                        schoolName = school,
                        gradeLevel = cleanGrade,
                        startingPoints = safePoints,
                        clonedFromUid = null,
                        adminUid = adminUid
                    )
                )

                if (enrollInUpcomingLobby) {
                    batch.set(
                        db.collection("tournament_lobby").document("${upcomingDateKey}_$dupUid"),
                        buildLobbyPayload(
                            uid = dupUid,
                            dateKey = upcomingDateKey,
                            studentName = name,
                            schoolName = school,
                            gradeLevel = cleanGrade
                        )
                    )
                }
            }

            val logId = newAuditLogId("dupbulk")
            val lobbySuffix = if (enrollInUpcomingLobby) " & enrolled all in $upcomingDateKey Lobby" else ""
            batch.set(
                db.collection("admin_audit_logs").document(logId),
                buildAuditLogMap(
                    logId = logId,
                    actionType = "bulk_create_duplicates",
                    adminUid = adminUid,
                    adminEmail = adminEmail,
                    targetUid = "batch_${safeCount}_users",
                    targetName = "$safeCount Duplicate Users",
                    summary = "Bulk-created $safeCount managed Tamil Nadu students ($cleanGrade)$lobbySuffix",
                    newPoints = safePoints
                )
            )

            batch.commit().await()
            Result.success(safeCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Delete an admin-managed duplicate user from Firestore (and their upcoming lobby entry if present).
     */
    suspend fun deleteDuplicateStudent(
        student: StudentProfile,
        upcomingDateKey: String
    ): Result<Unit> {
        if (!student.managedByAdmin) {
            return Result.failure(IllegalArgumentException("Only admin-managed duplicate accounts can be deleted here."))
        }
        val targetUid = student.uid.ifBlank { student.docId }
        val path = "students/$targetUid"
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val lobbyRef = db.collection("tournament_lobby").document("${upcomingDateKey}_$targetUid")
            val lobbyExists = lobbyRef.get().await().exists()

            val batch = db.batch()
            batch.delete(db.collection("students").document(targetUid))
            if (lobbyExists) {
                batch.delete(lobbyRef)
            }
            val logId = newAuditLogId("dupdel")
            batch.set(
                db.collection("admin_audit_logs").document(logId),
                buildAuditLogMap(
                    logId = logId,
                    actionType = "delete_duplicate_user",
                    adminUid = adminUid,
                    adminEmail = adminEmail,
                    targetUid = targetUid,
                    targetName = student.displayName.ifBlank { targetUid },
                    summary = "Deleted admin-managed duplicate user (${student.schoolName.ifBlank { targetUid }})",
                    previousPoints = student.rewardPoints,
                    newPoints = 0L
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

    /**
     * Enroll one or more non-banned admin-managed duplicate users into the upcoming 8:00 PM Tournament Lobby.
     */
    suspend fun enrollDuplicateUsersInLobby(
        students: List<StudentProfile>,
        dateKey: String
    ): Result<Int> {
        val eligible = students.filter { it.managedByAdmin && !it.banned && it.uid.isNotBlank() }
        if (eligible.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one active admin-managed user."))
        }

        val path = "tournament_lobby"
        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val batch = db.batch()
            eligible.forEach { student ->
                val regId = "${dateKey}_${student.uid}"
                batch.set(
                    db.collection("tournament_lobby").document(regId),
                    buildLobbyPayload(
                        uid = student.uid,
                        dateKey = dateKey,
                        studentName = student.displayName,
                        schoolName = student.schoolName,
                        gradeLevel = student.gradeLevel
                    )
                )
            }

            val logId = newAuditLogId("lobbyadd")
            val targetName = if (eligible.size == 1) eligible.first().displayName else "${eligible.size} Managed Users"
            val targetUid = if (eligible.size == 1) eligible.first().uid else "lobby_batch_${eligible.size}"
            batch.set(
                db.collection("admin_audit_logs").document(logId),
                buildAuditLogMap(
                    logId = logId,
                    actionType = "enroll_duplicate_lobby",
                    adminUid = adminUid,
                    adminEmail = adminEmail,
                    targetUid = targetUid,
                    targetName = targetName,
                    summary = "Enrolled ${eligible.size} managed duplicate user(s) into $dateKey 8:00 PM Lobby"
                )
            )
            batch.commit().await()
            Result.success(eligible.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Post a controlled daily tournament score for an admin-managed duplicate user:
     * atomically writes tournament_submissions/{dateKey}_{uid}, syncs monthly_rankings/{monthKey}_{uid},
     * updates students/{uid} stats & rewardPoints, and appends an immutable admin_audit_logs entry.
     */
    suspend fun submitDuplicateTournamentScore(
        student: StudentProfile,
        dateKey: String,
        totalQuestions: Int,
        passMark: Double,
        maxDurationMillis: Long,
        correctCount: Int,
        wrongCount: Int,
        durationSeconds: Int,
        rank: Int,
        pointsEarned: Long
    ): Result<Double> {
        if (!student.managedByAdmin) {
            return Result.failure(IllegalArgumentException("Controlled tournament scores are only allowed for admin-managed duplicate accounts."))
        }
        if (student.banned) {
            return Result.failure(IllegalArgumentException("Unban this duplicate user before posting a tournament score."))
        }
        val safeTotal = totalQuestions.coerceIn(5, 50)
        val safeCorrect = correctCount.coerceIn(0, safeTotal)
        val safeWrong = wrongCount.coerceIn(0, safeTotal - safeCorrect)
        val unanswered = safeTotal - safeCorrect - safeWrong
        val netScore = safeCorrect.toDouble() - (safeWrong.toDouble() * 0.25)
        val passed = netScore >= passMark
        val validRankPoints = setOf(5L, 10L, 20L, 50L)
        val safePointsEarned = if (passed) {
            if (pointsEarned in validRankPoints) pointsEarned else 5L
        } else {
            0L
        }
        val safeDurationMillis = (durationSeconds.toLong() * 1000L).coerceIn(1_000L, maxDurationMillis.coerceAtLeast(60_000L))
        val safeRank = rank.coerceIn(1, 1_000_000)
        val monthKey = dateKey.take(7)
        val targetUid = student.uid.ifBlank { student.docId }
        val submissionId = "${dateKey}_$targetUid"
        val monthlyId = "${monthKey}_$targetUid"
        val path = "tournament_submissions/$submissionId"

        return try {
            val (adminUid, adminEmail) = requireAdminIdentity()
            val studentRef = db.collection("students").document(targetUid)
            val submissionRef = db.collection("tournament_submissions").document(submissionId)
            val monthlyRef = db.collection("monthly_rankings").document(monthlyId)
            val logId = newAuditLogId("dupscore")
            val logRef = db.collection("admin_audit_logs").document(logId)

            db.runTransaction { tx ->
                // All reads first
                val studentSnap = tx.get(studentRef)
                if (!studentSnap.exists()) {
                    throw IllegalStateException("Duplicate user document not found.")
                }
                if (studentSnap.getBoolean("managedByAdmin") != true) {
                    throw IllegalStateException("Target account is not admin-managed.")
                }
                val existingSub = tx.get(submissionRef)
                if (existingSub.exists()) {
                    throw IllegalStateException("A tournament score for $dateKey already exists for this user.")
                }
                val monthlySnap = tx.get(monthlyRef)

                val displayName = (studentSnap.getString("displayName") ?: student.displayName).trim().take(80)
                val schoolName = (studentSnap.getString("schoolName") ?: student.schoolName).trim().take(120)
                val gradeLevel = (studentSnap.getString("gradeLevel") ?: student.gradeLevel).trim().take(40)

                val prevPoints = (studentSnap.getLong("rewardPoints") ?: 0L).coerceIn(0L, 1_000_000L)
                val newPoints = (prevPoints + safePointsEarned).coerceIn(0L, 1_000_000L)
                val prevTotalScore = (studentSnap.getLong("totalScore") ?: 0L).coerceIn(0L, 1_000_000L)
                val newTotalScore = (prevTotalScore + safeCorrect).coerceIn(0L, 1_000_000L)
                val prevTournaments = (studentSnap.getLong("tournamentsCompleted") ?: 0L).coerceIn(0L, 10_000L)
                val newTournaments = (prevTournaments + 1L).coerceIn(0L, 10_000L)
                val prevStreak = (studentSnap.getLong("currentStreak") ?: 0L).coerceIn(0L, 3650L)
                val newStreak = (prevStreak + 1L).coerceIn(0L, 3650L)
                val prevBest = (studentSnap.getLong("bestStreak") ?: 0L).coerceIn(0L, 3650L)
                val newBest = maxOf(prevBest, newStreak)

                // 1. Write Daily Speed Leaderboard submission
                tx.set(
                    submissionRef,
                    hashMapOf<String, Any>(
                        "uid" to targetUid,
                        "dateKey" to dateKey,
                        "monthKey" to monthKey,
                        "studentName" to displayName,
                        "schoolName" to schoolName,
                        "gradeLevel" to gradeLevel,
                        "score" to netScore,
                        "correctCount" to safeCorrect,
                        "wrongCount" to safeWrong,
                        "unansweredCount" to unanswered,
                        "totalQuestions" to safeTotal,
                        "passed" to passed,
                        "rank" to safeRank,
                        "durationMillis" to safeDurationMillis,
                        "pointsEarned" to safePointsEarned,
                        "visibility" to "public_leaderboard",
                        "submittedAt" to FieldValue.serverTimestamp()
                    )
                )

                // 2. Sync Monthly Top 100 leaderboard
                if (monthlySnap.exists()) {
                    val prevMonthlyScore = (monthlySnap.getLong("monthlyScore") ?: 0L).coerceIn(0L, 1_000_000L)
                    val prevMonthlyPlayed = (monthlySnap.getLong("tournamentsPlayed") ?: 0L).coerceIn(0L, 31L)
                    val prevMonthlyDuration = (monthlySnap.getLong("totalDurationMillis") ?: 0L).coerceIn(0L, 2_678_400_000L)
                    tx.update(
                        monthlyRef,
                        mapOf<String, Any>(
                            "studentName" to displayName,
                            "schoolName" to schoolName,
                            "gradeLevel" to gradeLevel,
                            "monthlyScore" to (prevMonthlyScore + safePointsEarned).coerceIn(0L, 1_000_000L),
                            "tournamentsPlayed" to (prevMonthlyPlayed + 1L).coerceIn(0L, 31L),
                            "totalDurationMillis" to (prevMonthlyDuration + safeDurationMillis).coerceIn(0L, 2_678_400_000L),
                            "lastSubmittedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        monthlyRef,
                        hashMapOf<String, Any>(
                            "uid" to targetUid,
                            "monthKey" to monthKey,
                            "studentName" to displayName,
                            "schoolName" to schoolName,
                            "gradeLevel" to gradeLevel,
                            "monthlyScore" to safePointsEarned,
                            "tournamentsPlayed" to 1L,
                            "totalDurationMillis" to safeDurationMillis,
                            "visibility" to "public_leaderboard",
                            "lastSubmittedAt" to FieldValue.serverTimestamp(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                // 3. Update managed student's lifetime stats & reward points
                tx.update(
                    studentRef,
                    mapOf<String, Any>(
                        "rewardPoints" to newPoints,
                        "totalScore" to newTotalScore,
                        "tournamentsCompleted" to newTournaments,
                        "currentStreak" to newStreak,
                        "bestStreak" to newBest,
                        "lastPlayedDate" to dateKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                // 4. Write immutable audit log
                val passText = if (passed) "PASS" else "FAIL"
                tx.set(
                    logRef,
                    buildAuditLogMap(
                        logId = logId,
                        actionType = "submit_duplicate_score",
                        adminUid = adminUid,
                        adminEmail = adminEmail,
                        targetUid = targetUid,
                        targetName = displayName,
                        summary = "Posted $dateKey tournament score $netScore/$safeTotal ($passText, +$safePointsEarned pts) to Daily & Monthly Top 100",
                        pointsDelta = safePointsEarned,
                        previousPoints = prevPoints,
                        newPoints = newPoints,
                        monthlySynced = true
                    )
                )
            }.await()

            Result.success(netScore)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    companion object {
        private val SAMPLE_TN_NAMES = listOf(
            "காவ்யா சுப்பிரமணியன்",
            "அரவிந்த் நடராஜன்",
            "திவ்யா முருகேசன்",
            "கார்த்திக் செல்வம்",
            "நிவேதா பழனிசாமி",
            "பிரவீன் குமார்",
            "சந்தியா ராஜேந்திரன்",
            "விக்னேஷ் கண்ணன்",
            "அபிநயா சரவணன்",
            "மதன் மோகன்",
            "ஹரிணி வெங்கடேஷ்",
            "சுரேஷ் பாபு",
            "கீர்த்தனா ரமேஷ்",
            "தருண் பிரகாஷ்",
            "ஐஸ்வர்யா செந்தில்"
        )

        private val SAMPLE_TN_SCHOOLS = listOf(
            "அரசு மேல்நிலைப் பள்ளி, சென்னை",
            "அரசு மாதிரி மேல்நிலைப் பள்ளி, மதுரை",
            "கோவை மாநகராட்சி மேல்நிலைப் பள்ளி",
            "திருச்சி செயின்ட் ஜோசப் மேல்நிலைப் பள்ளி",
            "சேலம் அரசு மேல்நிலைப் பள்ளி",
            "திருநெல்வேலி ம.தி.தா இந்துக் கல்லூரிப் பள்ளி",
            "ஈரோடு செங்குந்தர் மேல்நிலைப் பள்ளி",
            "தஞ்சாவூர் அரசு மேல்நிலைப் பள்ளி",
            "வேலூர் அரசு மாதிரி மேல்நிலைப் பள்ளி",
            "தூத்துக்குடி பி.எம்.சி மேல்நிலைப் பள்ளி",
            "நாகர்கோவில் எஸ்.எல்.பி அரசு பள்ளி",
            "நாமக்கல் குறிஞ்சி மேல்நிலைப் பள்ளி",
            "விருதுநகர் கே.வி.எஸ் மேல்நிலைப் பள்ளி",
            "கரூர் அரசு மேல்நிலைப் பள்ளி",
            "திண்டுக்கல் அரசு மேல்நிலைப் பள்ளி"
        )
    }
}
