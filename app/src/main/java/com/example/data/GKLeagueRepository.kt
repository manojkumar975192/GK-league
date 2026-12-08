package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

data class TournamentSubmitSummary(
    val score: Double,
    val correctCount: Int,
    val wrongCount: Int,
    val unansweredCount: Int,
    val totalQuestions: Int,
    val passed: Boolean,
    val rank: Int,
    val durationMillis: Long,
    val pointsEarned: Long,
    val streakAfter: Long,
    val timedOut: Boolean = false,
    val endedEarlyByQuit: Boolean = false,
    val rewardCreditError: String? = null
)

class GKLeagueRepository(
    private val db: FirebaseFirestore,
    private val appContext: Context? = null
) {

    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        appContext = context.applicationContext
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("தொடர்வதற்கு முன் Google மூலம் உள்நுழையவும்.")
    }

    fun observeStudentProfile(uid: String): Flow<StudentProfile?> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(null)
            return@flow
        }
        val path = "students/$uid"
        emitAll(
            db.collection("students").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        StudentProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                }
        )
    }

    fun observeDailyLeaderboard(dateKey: String, uid: String): Flow<List<TournamentSubmission>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "tournament_submissions"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public_leaderboard")
                .whereEqualTo("dateKey", dateKey)
                .snapshots()
                .map { snapshot ->
                    TournamentScoringEngine.rankSubmissions(
                        snapshot.toObjects(
                            TournamentSubmission::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeMonthlyLeaderboard(monthKey: String, uid: String): Flow<List<MonthlyRanking>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "monthly_rankings"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public_leaderboard")
                .whereEqualTo("monthKey", monthKey)
                .snapshots()
                .map { snapshot ->
                    TournamentScoringEngine.rankMonthlyRankings(
                        snapshot.toObjects(
                            MonthlyRanking::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    /**
     * Live Firestore stream of the Top 100 students for the given month (`yyyy-MM`),
     * ranked by highest accumulated monthly points (with fastest cumulative time tie-breaker).
     */
    fun observeTop100MonthlyStudents(monthKey: String, uid: String): Flow<List<MonthlyRanking>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "monthly_rankings"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public_leaderboard")
                .whereEqualTo("monthKey", monthKey)
                .snapshots()
                .map { snapshot ->
                    TournamentScoringEngine.rankTop100MonthlyRankings(
                        snapshot.toObjects(
                            MonthlyRanking::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeTodayAttempt(uid: String, dateKey: String): Flow<QuizAttempt?> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(null)
            return@flow
        }
        val path = "students/$uid/attempts/$dateKey"
        emitAll(
            db.collection("students").document(uid)
                .collection("attempts").document(dateKey)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        QuizAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                }
        )
    }

    fun observeRewardClaims(uid: String): Flow<List<RewardClaim>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "students/$uid/reward_claims"
        emitAll(
            db.collection("students").document(uid)
                .collection("reward_claims")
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

    fun observeAllDailyAttempts(uid: String): Flow<List<QuizAttempt>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "students/$uid/attempts"
        emitAll(
            db.collection("students").document(uid)
                .collection("attempts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        QuizAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<QuizAttempt> { it.dateKey }
                            .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observePracticeAttempts(uid: String): Flow<List<PracticeAttempt>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "students/$uid/practice_attempts"
        emitAll(
            db.collection("students").document(uid)
                .collection("practice_attempts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PracticeAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeSupportMessages(uid: String): Flow<List<SupportMessage>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "students/$uid/support_messages"
        emitAll(
            db.collection("students").document(uid)
                .collection("support_messages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SupportMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<SupportMessage> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                            .thenBy { if (it.senderRole == "student") 0 else 1 }
                            .thenBy { it.messageId }
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeTournamentLobby(dateKey: String, uid: String): Flow<List<TournamentLobbyEntry>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "tournament_lobby"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public_lobby")
                .whereEqualTo("dateKey", dateKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TournamentLobbyEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<TournamentLobbyEntry> { it.joinedAt?.toDate()?.time ?: Long.MAX_VALUE }
                            .thenBy { it.studentName.lowercase() }
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    /**
     * Registers the signed-in student into the upcoming 8:00 PM IST tournament lobby in Firestore
     * (`tournament_lobby/{dateKey}_{uid}`). Idempotent if the student has already joined.
     */
    suspend fun joinTournamentLobby(
        student: StudentProfile,
        dateKey: String
    ): Result<Unit> {
        var docPath = "tournament_lobby/${dateKey}_unauthenticated"
        return try {
            val uid = requireUserId()
            require(uid == student.uid) { "உள்நுழைந்த கணக்கு பொருந்தவில்லை." }

            val regId = "${dateKey}_$uid"
            val docRef = db.collection("tournament_lobby").document(regId)
            docPath = docRef.path

            val existing = docRef.get().await()
            if (existing.exists()) {
                return Result.success(Unit)
            }

            val cleanName = student.displayName.trim().take(80).takeIf { it.length >= 2 } ?: "தமிழ் மாணவர்"
            val cleanSchool = student.schoolName.trim().take(120).takeIf { it.length >= 2 } ?: "அரசு பள்ளி"
            val cleanGrade = student.gradeLevel.trim().take(40).takeIf { it.length >= 2 } ?: "அனைத்து வயது"

            val payload = mapOf<String, Any>(
                "uid" to uid,
                "dateKey" to dateKey,
                "studentName" to cleanName,
                "schoolName" to cleanSchool,
                "gradeLevel" to cleanGrade,
                "visibility" to "public_lobby",
                "joinedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Persists a student's in-app support message and an instant topic-aware receipt reply
     * directly in Firestore (`students/{uid}/support_messages`) with zero external AI calls.
     */
    suspend fun sendSupportMessage(topic: String, body: String): Result<Unit> {
        val cleanTopic = topic.trim().take(60).ifBlank { "பொது உதவி" }
        val cleanBody = body.trim().take(600)
        if (cleanBody.isEmpty()) {
            return Result.failure(IllegalArgumentException("தயவுசெய்து உங்கள் செய்தியை உள்ளிடவும்."))
        }

        var docPath = "students/unauthenticated/support_messages"
        return try {
            val uid = requireUserId()
            val collectionRef = db.collection("students").document(uid).collection("support_messages")
            val nonce = UUID.randomUUID().toString().replace("-", "").take(12)
            val stamp = System.currentTimeMillis()
            val studentMsgId = "msg_${stamp}_a_$nonce"
            val replyMsgId = "msg_${stamp}_b_$nonce"
            val studentMsgRef = collectionRef.document(studentMsgId)
            val replyMsgRef = collectionRef.document(replyMsgId)
            docPath = studentMsgRef.path

            val ticketRefCode = "GKL-${nonce.take(6).uppercase()}"
            val autoReply = buildSupportAutoReply(cleanTopic, ticketRefCode)

            val batch = db.batch()
            batch.set(
                studentMsgRef,
                mapOf<String, Any>(
                    "messageId" to studentMsgId,
                    "uid" to uid,
                    "senderRole" to "student",
                    "topic" to cleanTopic,
                    "body" to cleanBody,
                    "status" to "sent",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                replyMsgRef,
                mapOf<String, Any>(
                    "messageId" to replyMsgId,
                    "uid" to uid,
                    "senderRole" to "support",
                    "topic" to cleanTopic,
                    "body" to autoReply,
                    "status" to "replied",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private fun buildSupportAutoReply(topic: String, ticketCode: String): String {
        val guidance = when {
            topic.contains("புள்ளி") ->
                "தினசரி 20 வினா தேர்வில் 12+ மதிப்பெண் பெற்றால் தரவரிசைப்படி 5–50 புள்ளிகளும், ஒவ்வொரு 10 வினா பயிற்சிப் போட்டிக்கும் +1 புள்ளியும் உடனடியாக உங்கள் கணக்கில் மற்றும் நடப்பு மாத முதல் 100 பட்டியலில் சேரும்."
            topic.contains("தினசரி") ->
                "தினசரி 20 வினா தேர்வு (10 நிமிடம்) தினமும் இரவு 8:00 முதல் 8:15 வரை (IST) மட்டுமே திறக்கும். ஒரு நாளைக்கு ஒரு முறை மட்டுமே எழுத முடியும்; இடையில் வெளியேறினால் அதுவரை குறித்த விடைகள் தானாகப் பதிவாகும்."
            topic.contains("பயிற்சி") || topic.contains("விளம்பரம்") ->
                "இரவு 8:00–8:15 தவிர மற்ற நேரங்களில் முழு விளம்பரத்தைப் பார்த்து 10 வினா (5 நிமிடம்) பயிற்சிப் போட்டியை எத்தனை முறை வேண்டுமானாலும் விளையாடி ஒவ்வொரு முறையும் +1 புள்ளி வெல்லலாம்."
            topic.contains("பரிசு") ->
                "பரிசுக் கடையில் பெற்ற பரிசுகள் மற்றும் சான்றிதழ்களின் குறியீடுகள் அனைத்தும் வரலாறு மற்றும் பரிசுகள் பக்கத்தில் பாதுகாப்பாகச் சேமிக்கப்பட்டுள்ளன."
            topic.contains("சுயவிவரம்") ->
                "மெனுவில் உள்ள 'சுயவிவரம் திருத்து' மூலம் உங்கள் பெயர், பள்ளி மற்றும் வகுப்பை எப்போது வேண்டுமானாலும் புதுப்பிக்கலாம்."
            else ->
                "GK League உதவிக்குழு உங்கள் கோரிக்கையைப் பெற்றுக்கொண்டது. மேலும் தகவலுக்கு உதவி & FAQ அல்லது விதிகள் பக்கத்தையும் பார்க்கலாம்."
        }
        return "பதிவு எண் $ticketCode பெறப்பட்டது! $guidance"
    }

    suspend fun ensureStarterStudentProfile(
        displayNameHint: String?,
        emailHint: String?
    ): Result<Unit> {
        var docPath = "students/unauthenticated"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("students").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                return Result.success(Unit)
            }

            val rawName = displayNameHint?.trim()
                ?.takeIf { it.length >= 2 }
                ?: emailHint?.substringBefore("@")?.trim()?.takeIf { it.length >= 2 }
                ?: "தமிழ் மாணவர்"
            val cleanName = rawName.take(80)

            val createMap = mapOf<String, Any>(
                "uid" to uid,
                "displayName" to cleanName,
                "schoolName" to "தமிழ்நாடு மாணவர்",
                "gradeLevel" to "அனைத்து வயது",
                "rewardPoints" to 50L,
                "totalScore" to 0L,
                "tournamentsCompleted" to 0L,
                "practiceTournamentsCompleted" to 0L,
                "currentStreak" to 0L,
                "bestStreak" to 0L,
                "adRewardCountToday" to 0L,
                "referralCode" to ReferralPolicy.codeForUid(uid),
                "referralCount" to 0L,
                "referralPointsEarned" to 0L,
                "categoryStats" to emptyMap<String, Map<String, Long>>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(createMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateStudentProfile(
        displayName: String,
        schoolName: String,
        gradeLevel: String
    ): Result<Unit> {
        val cleanName = displayName.trim().take(80)
        val cleanSchool = schoolName.trim().take(120)
        val cleanGrade = gradeLevel.trim().take(40).ifBlank { "அனைத்து வயது" }

        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("உங்கள் முழுப் பெயரை உள்ளிடவும் (குறைந்தது 2 எழுத்துகள்)."))
        if (cleanSchool.length < 2) return Result.failure(IllegalArgumentException("உங்கள் பள்ளி அல்லது கல்லூரிப் பெயரை உள்ளிடவும்."))

        var docPath = "students/unauthenticated"
        var operation = OperationType.UPDATE
        return try {
            val uid = requireUserId()
            val docRef = db.collection("students").document(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().await()

            if (existingSnap.exists()) {
                val prevName = existingSnap.getString("displayName") ?: ""
                val prevSchool = existingSnap.getString("schoolName") ?: ""
                val prevGrade = existingSnap.getString("gradeLevel") ?: ""
                if (prevName == cleanName && prevSchool == cleanSchool && prevGrade == cleanGrade) {
                    return Result.success(Unit)
                }
                operation = OperationType.UPDATE
                val updateMap = mapOf<String, Any>(
                    "displayName" to cleanName,
                    "schoolName" to cleanSchool,
                    "gradeLevel" to cleanGrade,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).await()
            } else {
                operation = OperationType.CREATE
                val createMap = mapOf<String, Any>(
                    "uid" to uid,
                    "displayName" to cleanName,
                    "schoolName" to cleanSchool,
                    "gradeLevel" to cleanGrade,
                    "rewardPoints" to 50L,
                    "totalScore" to 0L,
                    "tournamentsCompleted" to 0L,
                    "practiceTournamentsCompleted" to 0L,
                    "currentStreak" to 0L,
                    "bestStreak" to 0L,
                    "adRewardCountToday" to 0L,
                    "referralCode" to ReferralPolicy.codeForUid(uid),
                    "referralCount" to 0L,
                    "referralPointsEarned" to 0L,
                    "categoryStats" to emptyMap<String, Map<String, Long>>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, operation, docPath)
            Result.failure(e)
        }
    }

    /**
     * Ensures the full Tamil Nadu State Board (Samacheer Kalvi) Class 6 to Class 12 textbook
     * question bank (1,050+ questions with explicit correctAnswer, 3 wrongAnswers, and shuffled
     * options) exists in Firebase Firestore (`question_bank`). Silently uploads missing docs
     * and upgrades any legacy docs in 250-op WriteBatch chunks in the background.
     */
    suspend fun ensureAndFetchQuestionBank(): Result<List<TextbookQuestion>> {
        val collectionPath = "question_bank"
        return try {
            val uid = requireUserId()
            val seedItems = withContext(Dispatchers.IO) {
                val ctx = appContext
                    ?: throw IllegalStateException("பாடநூல் வினா வங்கியை ஏற்ற ApplicationContext தேவை.")
                TamilNaduTextbookData.loadAllQuestions(ctx)
            }

            val querySnap = db.collection(collectionPath)
                .whereEqualTo("visibility", "public_question_bank")
                .get()
                .await()

            val existingDocs = querySnap.toObjects(
                TextbookQuestion::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val existingById = existingDocs.associateBy { it.docId }

            val missing = seedItems.filter { it.id !in existingById }
            val legacyToUpgrade = seedItems.filter { item ->
                val existing = existingById[item.id]
                existing != null && (existing.correctAnswer.isBlank() || existing.wrongAnswers.size != 3)
            }

            // Firestore WriteBatch supports up to 500 ops; chunk into 250-op batches for safety & speed.
            val batchChunkSize = 250
            if (missing.isNotEmpty()) {
                for (chunk in missing.chunked(batchChunkSize)) {
                    val batch = db.batch()
                    chunk.forEach { item ->
                        val ref = db.collection(collectionPath).document(item.id)
                        val payload = mapOf<String, Any>(
                            "standard" to item.standard,
                            "subject" to item.subject,
                            "category" to item.category,
                            "difficulty" to item.difficulty,
                            "prompt" to item.prompt,
                            "correctAnswer" to item.correctAnswer,
                            "wrongAnswers" to item.wrongAnswers,
                            "options" to item.options,
                            "correctIndex" to item.correctIndex,
                            "explanation" to item.explanation,
                            "visibility" to "public_question_bank",
                            "createdByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                        batch.set(ref, payload)
                    }
                    try {
                        batch.commit().await()
                    } catch (batchErr: Exception) {
                        if (batchErr is CancellationException) throw batchErr
                        // Another student may have raced to seed this chunk concurrently; continue safely.
                    }
                }
            }

            if (legacyToUpgrade.isNotEmpty()) {
                for (chunk in legacyToUpgrade.chunked(batchChunkSize)) {
                    val batch = db.batch()
                    chunk.forEach { item ->
                        val ref = db.collection(collectionPath).document(item.id)
                        val updatePayload = mapOf<String, Any>(
                            "subject" to item.subject,
                            "category" to item.category,
                            "difficulty" to item.difficulty,
                            "prompt" to item.prompt,
                            "correctAnswer" to item.correctAnswer,
                            "wrongAnswers" to item.wrongAnswers,
                            "options" to item.options,
                            "correctIndex" to item.correctIndex,
                            "explanation" to item.explanation
                        )
                        batch.update(ref, updatePayload)
                    }
                    try {
                        batch.commit().await()
                    } catch (upgradeErr: Exception) {
                        if (upgradeErr is CancellationException) throw upgradeErr
                        // Legacy doc may already have been upgraded by another client; continue safely.
                    }
                }
            }

            if (missing.isNotEmpty() || legacyToUpgrade.isNotEmpty()) {
                val refreshed = db.collection(collectionPath)
                    .whereEqualTo("visibility", "public_question_bank")
                    .get()
                    .await()
                    .toObjects(
                        TextbookQuestion::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                if (refreshed.isNotEmpty()) {
                    return Result.success(refreshed.sortedBy { it.docId })
                }
            }

            Result.success(existingDocs.sortedBy { it.docId })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, collectionPath)
            Result.failure(e)
        }
    }

    /**
     * Checks Firestore directly to verify whether the signed-in student has already recorded
     * today's single official daily tournament attempt.
     */
    suspend fun hasAttemptForDate(dateKey: String): Boolean {
        return try {
            val uid = requireUserId()
            val snap = db.collection("students").document(uid)
                .collection("attempts").document(dateKey)
                .get()
                .await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Fetches Tamil Nadu Class 6–12 Samacheer Kalvi multiple-choice questions directly from
     * Firebase Firestore (`question_bank`), picks 20 random unique questions for this student,
     * and shuffles each question's correct + wrong answers fresh for this exam session.
     */
    suspend fun createDailyTournamentFromQuestionBank(
        dateKey: String
    ): Result<DailyTournament> {
        val collectionPath = "question_bank"
        return try {
            val uid = requireUserId()

            val bank = ensureAndFetchQuestionBank().getOrElse { err ->
                return Result.failure(err)
            }
            if (bank.size < DailyExamRules.TOTAL_QUESTIONS) {
                return Result.failure(
                    IllegalStateException("Firebase வினா வங்கியில் போதுமான பாடநூல் வினாக்கள் இல்லை (${bank.size}/${DailyExamRules.TOTAL_QUESTIONS}).")
                )
            }

            val selectedQuestions = bank
                .shuffled()
                .take(DailyExamRules.TOTAL_QUESTIONS)
                .mapIndexed { idx, tq -> tq.toShuffledQuizQuestion(overrideId = "q${idx + 1}") }

            Result.success(
                DailyTournament(
                    docId = "${dateKey}_$uid",
                    dateKey = dateKey,
                    title = "தமிழ்நாடு சமச்சீர் கல்வி GK தேர்வு • $dateKey",
                    theme = TamilNaduTextbookData.DAILY_TOURNAMENT_THEME,
                    questions = selectedQuestions,
                    createdByUid = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, collectionPath)
            Result.failure(e)
        }
    }

    /**
     * Fallback reader for older daily attempts saved before per-student question snapshots
     * were stored directly inside `students/{uid}/attempts/{dateKey}`.
     */
    suspend fun fetchLegacyDailyTournament(dateKey: String): DailyTournament? {
        return try {
            requireUserId()
            val snap = db.collection("daily_tournaments").document(dateKey).get().await()
            if (!snap.exists()) null
            else snap.toObject(
                DailyTournament::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchPracticeQuizFromFirebase(
        standard: Int? = null,
        subject: String? = null
    ): Result<DailyTournament> {
        val collectionPath = "question_bank"
        return try {
            requireUserId()
            // Fetch live Tamil Nadu Class 6–12 textbook questions from Firebase Firestore and filter by class/subject
            val allBank = ensureAndFetchQuestionBank().getOrElse { return Result.failure(it) }
            val requiredCount = PracticeTournamentRules.TOTAL_QUESTIONS
            val filtered = allBank
                .asSequence()
                .filter { standard == null || it.standard == standard }
                .filter { subject.isNullOrBlank() || it.subject == subject }
                .toList()
                .shuffled()

            val chosenRaw = if (filtered.size >= requiredCount) {
                filtered.take(requiredCount)
            } else {
                val chosenIds = filtered.map { it.docId }.toSet()
                val filler = allBank
                    .filter { it.docId !in chosenIds }
                    .shuffled()
                    .take((requiredCount - filtered.size).coerceAtLeast(0))
                filtered + filler
            }

            val fetched = chosenRaw
                .take(requiredCount)
                .mapIndexed { idx, tq -> tq.toShuffledQuizQuestion(overrideId = "p${idx + 1}") }

            if (fetched.size < requiredCount) {
                return Result.failure(
                    IllegalStateException("பயிற்சிப் போட்டிக்கு போதுமான பாடநூல் வினாக்கள் கிடைக்கவில்லை (${fetched.size}/$requiredCount).")
                )
            }

            val title = when {
                standard != null -> "வகுப்பு $standard சிறிய பயிற்சிப் போட்டி"
                !subject.isNullOrBlank() -> "$subject சிறிய பயிற்சிப் போட்டி (6–12)"
                else -> "சிறிய பயிற்சிப் போட்டி • சமச்சீர் (6–12)"
            }
            Result.success(
                DailyTournament(
                    docId = "practice_${standard ?: subject ?: "mixed"}",
                    dateKey = LeagueTimeUtils.todayDateKey(),
                    title = title,
                    theme = "10 வினாக்கள் • 5 நிமிடம் • +1 பரிசுப் புள்ளி",
                    questions = fetched
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, collectionPath)
            Result.failure(e)
        }
    }

    /**
     * Atomically records a completed 10-question, 5-minute Small Practice Tournament participation
     * receipt and credits exact +1 reward point (unlimited plays per day, idempotent per attemptId).
     */
    suspend fun recordPracticeTournamentParticipation(
        attemptId: String,
        dateKey: String,
        modeLabel: String,
        correctCount: Int,
        wrongCount: Int,
        unansweredCount: Int,
        totalQuestions: Int,
        durationMillis: Long
    ): Result<Long> {
        var docPath = "students/unauthenticated/practice_attempts/$attemptId"
        return try {
            val uid = requireUserId()
            val cleanAttemptId = attemptId.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(64)
                .ifBlank { "prac_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
            val safeModeLabel = modeLabel.trim().take(100).ifBlank { "சிறிய பயிற்சிப் போட்டி" }
            val safeTotal = PracticeTournamentRules.TOTAL_QUESTIONS
            val safeCorrect = correctCount.coerceIn(0, safeTotal)
            val safeWrong = wrongCount.coerceIn(0, (safeTotal - safeCorrect).coerceAtLeast(0))
            val safeUnanswered = (safeTotal - safeCorrect - safeWrong).coerceAtLeast(0)
            val safeDuration = durationMillis.coerceIn(1000L, PracticeTournamentRules.TIME_LIMIT_MILLIS)

            val monthKey = dateKey.take(7)
            val studentRef = db.collection("students").document(uid)
            val attemptRef = studentRef.collection("practice_attempts").document(cleanAttemptId)
            val monthlyRef = db.collection("monthly_rankings").document("${monthKey}_$uid")
            docPath = attemptRef.path

            val newBalance = db.runTransaction { tx ->
                // All reads MUST happen before any writes inside a Firestore transaction
                val studentSnap = tx.get(studentRef)
                val existingAttempt = tx.get(attemptRef)
                val monthlySnap = tx.get(monthlyRef)

                val currentPts = (studentSnap.get("rewardPoints") as? Number)?.toLong() ?: 0L
                if (existingAttempt.exists()) {
                    return@runTransaction currentPts
                }
                val currentPracticeCount = (studentSnap.get("practiceTournamentsCompleted") as? Number)?.toLong() ?: 0L
                val updatedPts = currentPts + PracticeTournamentRules.PARTICIPATION_REWARD_POINTS

                val studentName = studentSnap.getString("displayName")
                    ?.trim()?.take(80)?.takeIf { it.length >= 2 } ?: "தமிழ் மாணவர்"
                val schoolName = studentSnap.getString("schoolName")
                    ?.trim()?.take(120)?.takeIf { it.length >= 2 } ?: "அரசு பள்ளி"
                val gradeLevel = studentSnap.getString("gradeLevel")
                    ?.trim()?.take(40)?.takeIf { it.length >= 2 } ?: "அனைத்து வயது"

                tx.update(
                    studentRef,
                    mapOf<String, Any>(
                        "rewardPoints" to updatedPts,
                        "practiceTournamentsCompleted" to (currentPracticeCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    attemptRef,
                    mapOf<String, Any>(
                        "attemptId" to cleanAttemptId,
                        "uid" to uid,
                        "dateKey" to dateKey,
                        "modeLabel" to safeModeLabel,
                        "score" to safeCorrect.toDouble(),
                        "correctCount" to safeCorrect.toLong(),
                        "wrongCount" to safeWrong.toLong(),
                        "unansweredCount" to safeUnanswered.toLong(),
                        "totalQuestions" to safeTotal.toLong(),
                        "durationMillis" to safeDuration,
                        "pointsEarned" to PracticeTournamentRules.PARTICIPATION_REWARD_POINTS,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                if (!monthlySnap.exists()) {
                    tx.set(
                        monthlyRef,
                        mapOf<String, Any>(
                            "uid" to uid,
                            "monthKey" to monthKey,
                            "studentName" to studentName,
                            "schoolName" to schoolName,
                            "gradeLevel" to gradeLevel,
                            "monthlyScore" to PracticeTournamentRules.PARTICIPATION_REWARD_POINTS,
                            "tournamentsPlayed" to 0L,
                            "totalDurationMillis" to safeDuration,
                            "visibility" to "public_leaderboard",
                            "lastSubmittedAt" to FieldValue.serverTimestamp(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val prevScore = (monthlySnap.get("monthlyScore") as? Number)?.toLong() ?: 0L
                    val prevPlayed = (monthlySnap.get("tournamentsPlayed") as? Number)?.toLong() ?: 0L
                    val prevDur = (monthlySnap.get("totalDurationMillis") as? Number)?.toLong() ?: 0L
                    tx.update(
                        monthlyRef,
                        mapOf<String, Any>(
                            "studentName" to studentName,
                            "schoolName" to schoolName,
                            "gradeLevel" to gradeLevel,
                            "monthlyScore" to (prevScore + PracticeTournamentRules.PARTICIPATION_REWARD_POINTS),
                            "tournamentsPlayed" to prevPlayed,
                            "totalDurationMillis" to (prevDur + safeDuration),
                            "lastSubmittedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                updatedPts
            }.await()

            // Best-effort first-quiz qualification hook for incoming referral
            runCatching { qualifyMyReferralIfPending() }

            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitOfficialTournament(
        student: StudentProfile,
        tournament: DailyTournament,
        selectedAnswers: List<Int>,
        durationMillis: Long,
        timedOut: Boolean = false,
        endedEarlyByQuit: Boolean = false
    ): Result<TournamentSubmitSummary> {
        val dateKey = tournament.dateKey
        val monthKey = dateKey.take(7)
        val safeDuration = durationMillis.coerceIn(1000L, DailyExamRules.TIME_LIMIT_MILLIS)

        var currentPath = "tournament_submissions/${dateKey}_${student.uid}"
        return try {
            val uid = requireUserId()
            require(uid == student.uid) { "உள்நுழைந்த கணக்கு பொருந்தவில்லை." }

            // Fetch today's existing submissions from Firebase to compute completion-time priority rank
            val existingDailySnap = db.collection("tournament_submissions")
                .whereEqualTo("visibility", "public_leaderboard")
                .whereEqualTo("dateKey", dateKey)
                .get()
                .await()
            val existingSubmissions = existingDailySnap.toObjects(
                TournamentSubmission::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            // Evaluate exam via TournamentScoringEngine:
            // +1.0 correct, -0.25 wrong, 0 skipped, pass mark = 35, faster completion time wins score ties,
            // rank-tier rewards: 1..10 -> 50 pts | 11..20 -> 20 pts | 21..30 -> 10 pts | 31+ -> 5 pts | fail -> 0 pts
            val evaluation = TournamentScoringEngine.evaluateExam(
                questions = tournament.questions,
                selectedAnswers = selectedAnswers,
                completionDurationMillis = safeDuration,
                existingSubmissions = existingSubmissions,
                currentUid = uid
            )

            val totalQuestions = evaluation.totalQuestions
            val correctCount = evaluation.correctCount
            val wrongCount = evaluation.wrongCount
            val unansweredCount = evaluation.unansweredCount
            val netScore = evaluation.netScore
            val passed = evaluation.passed
            val rank = evaluation.rank
            val pointsEarned = evaluation.rewardPoints

            val updatedCategoryStats = student.categoryStats.mapValues { (_, counts) ->
                mutableMapOf(
                    "correct" to (counts["correct"] ?: 0L),
                    "total" to (counts["total"] ?: 0L)
                )
            }.toMutableMap()

            evaluation.categoryPerformance.forEach { (rawCategory, pair) ->
                val catKey = rawCategory.take(24).ifBlank { "பொது அறிவு" }
                if (updatedCategoryStats.size < 12 || updatedCategoryStats.containsKey(catKey)) {
                    val bucket = updatedCategoryStats.getOrPut(catKey) {
                        mutableMapOf("correct" to 0L, "total" to 0L)
                    }
                    bucket["correct"] = (bucket["correct"] ?: 0L) + pair.first.toLong()
                    bucket["total"] = (bucket["total"] ?: 0L) + pair.second.toLong()
                }
            }

            // Compute daily streak
            val yesterday = LeagueTimeUtils.yesterdayDateKey()
            val newStreak = when (student.lastPlayedDate) {
                dateKey -> student.currentStreak.coerceAtLeast(1L)
                yesterday -> student.currentStreak + 1L
                else -> 1L
            }
            val newBestStreak = maxOf(student.bestStreak, newStreak)

            val submissionRef = db.collection("tournament_submissions").document("${dateKey}_$uid")
            val attemptRef = db.collection("students").document(uid).collection("attempts").document(dateKey)
            val studentRef = db.collection("students").document(uid)
            val monthlyRef = db.collection("monthly_rankings").document("${monthKey}_$uid")

            val existingMonthlySnap = monthlyRef.get().await()

            val batch = db.batch()

            // 1. Immutable public daily leaderboard entry (server timestamp decides first-submit priority!)
            currentPath = submissionRef.path
            batch.set(
                submissionRef,
                mapOf<String, Any>(
                    "uid" to uid,
                    "dateKey" to dateKey,
                    "monthKey" to monthKey,
                    "studentName" to student.displayName,
                    "schoolName" to student.schoolName,
                    "gradeLevel" to student.gradeLevel,
                    "score" to netScore,
                    "correctCount" to correctCount.toLong(),
                    "wrongCount" to wrongCount.toLong(),
                    "unansweredCount" to unansweredCount.toLong(),
                    "totalQuestions" to totalQuestions.toLong(),
                    "passed" to passed,
                    "rank" to rank.toLong(),
                    "durationMillis" to safeDuration,
                    "pointsEarned" to pointsEarned,
                    "visibility" to "public_leaderboard",
                    "submittedAt" to FieldValue.serverTimestamp()
                )
            )

            // 2. Private quiz attempt breakdown + exact 50 shuffled questions for accurate post-exam review
            val questionsSnapshot = tournament.questions.map { q ->
                mapOf(
                    "id" to q.id,
                    "category" to q.category,
                    "difficulty" to q.difficulty,
                    "prompt" to q.prompt,
                    "options" to q.options,
                    "correctIndex" to q.correctIndex,
                    "explanation" to q.explanation
                )
            }
            batch.set(
                attemptRef,
                mapOf<String, Any>(
                    "dateKey" to dateKey,
                    "score" to netScore,
                    "correctCount" to correctCount.toLong(),
                    "wrongCount" to wrongCount.toLong(),
                    "unansweredCount" to unansweredCount.toLong(),
                    "totalQuestions" to totalQuestions.toLong(),
                    "passed" to passed,
                    "rank" to rank.toLong(),
                    "durationMillis" to safeDuration,
                    "pointsEarned" to pointsEarned,
                    "selectedAnswers" to selectedAnswers.map { it.toLong() },
                    "questions" to questionsSnapshot,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            // 3. Update private student stats & rank-tier points (Action A)
            batch.update(
                studentRef,
                mapOf<String, Any>(
                    "rewardPoints" to (student.rewardPoints + pointsEarned),
                    "totalScore" to (student.totalScore + correctCount.toLong()),
                    "tournamentsCompleted" to (student.tournamentsCompleted + 1L),
                    "currentStreak" to newStreak,
                    "bestStreak" to newBestStreak,
                    "lastPlayedDate" to dateKey,
                    "categoryStats" to updatedCategoryStats.mapValues { it.value.toMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // 4. Create or update monthly top-rankers standing
            if (!existingMonthlySnap.exists()) {
                batch.set(
                    monthlyRef,
                    mapOf<String, Any>(
                        "uid" to uid,
                        "monthKey" to monthKey,
                        "studentName" to student.displayName,
                        "schoolName" to student.schoolName,
                        "gradeLevel" to student.gradeLevel,
                        "monthlyScore" to pointsEarned,
                        "tournamentsPlayed" to 1L,
                        "totalDurationMillis" to safeDuration,
                        "visibility" to "public_leaderboard",
                        "lastSubmittedAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val prevScore = (existingMonthlySnap.get("monthlyScore") as? Number)?.toLong() ?: 0L
                val prevPlayed = (existingMonthlySnap.get("tournamentsPlayed") as? Number)?.toLong() ?: 0L
                val prevDur = (existingMonthlySnap.get("totalDurationMillis") as? Number)?.toLong() ?: 0L
                batch.update(
                    monthlyRef,
                    mapOf<String, Any>(
                        "studentName" to student.displayName,
                        "schoolName" to student.schoolName,
                        "gradeLevel" to student.gradeLevel,
                        "monthlyScore" to (prevScore + pointsEarned),
                        "tournamentsPlayed" to (prevPlayed + 1L),
                        "totalDurationMillis" to (prevDur + safeDuration),
                        "lastSubmittedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()

            // Best-effort first-quiz qualification hook for incoming referral
            runCatching { qualifyMyReferralIfPending() }

            Result.success(
                TournamentSubmitSummary(
                    score = netScore,
                    correctCount = correctCount,
                    wrongCount = wrongCount,
                    unansweredCount = unansweredCount,
                    totalQuestions = totalQuestions,
                    passed = passed,
                    rank = rank,
                    durationMillis = safeDuration,
                    pointsEarned = pointsEarned,
                    streakAfter = newStreak,
                    timedOut = timedOut,
                    endedEarlyByQuit = endedEarlyByQuit
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun claimCatalogReward(
        item: RewardCatalogItem,
        monthKey: String,
        monthlyRank: Int?
    ): Result<RewardClaim> {
        var docPath = "students/unauthenticated/reward_claims"
        return try {
            val uid = requireUserId()
            val isFreeTopRankCert = item.requiresMonthlyTopRank && item.pointsCost == 0L
            if (item.requiresMonthlyTopRank && (monthlyRank == null || monthlyRank > 3)) {
                return Result.failure(
                    IllegalStateException("மாதாந்திர வெற்றியாளர் சான்றிதழைப் பெற இந்த மாதத் தரவரிசையில் முதல் 3 இடங்களுக்குள் வரவும்.")
                )
            }
            if (!isFreeTopRankCert && item.pointsCost < PrizeValuePolicy.MIN_REDEEM_POINTS) {
                return Result.failure(
                    IllegalStateException("பரிசு அல்லது பணம் பெற குறைந்தபட்சம் 1,000 புள்ளிகள் (₹50) தேவை.")
                )
            }

            val studentRef = db.collection("students").document(uid)
            val claimId = "clm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val claimRef = studentRef.collection("reward_claims").document(claimId)
            docPath = claimRef.path

            val codePrefix = when (item.category) {
                RewardCategory.CASH_PAYOUT -> "GKL-CASH"
                RewardCategory.GIFT_CARD -> "GKL-GC"
                RewardCategory.TECH_ACCESSORY -> "GKL-TECH"
                RewardCategory.WINNER_CERTIFICATE -> "GKL-CERT"
            }
            val claimCode = "$codePrefix-${monthKey.replace("-", "")}-${claimId.takeLast(6).uppercase()}"
            val status = if (item.category == RewardCategory.WINNER_CERTIFICATE) "issued" else "confirmed"
            val cashValue = PrizeValuePolicy.pointsToRupees(item.pointsCost)

            db.runTransaction { tx ->
                val studentSnap = tx.get(studentRef)
                val currentPoints = (studentSnap.get("rewardPoints") as? Number)?.toLong() ?: 0L
                if (!isFreeTopRankCert && currentPoints < PrizeValuePolicy.MIN_REDEEM_POINTS) {
                    throw IllegalStateException(
                        "பரிசு பெற குறைந்தபட்சம் 1,000 புள்ளிகள் (₹50) தேவை. இன்னும் ${PrizeValuePolicy.MIN_REDEEM_POINTS - currentPoints} புள்ளிகள் சேர்க்கவும்."
                    )
                }
                if (currentPoints < item.pointsCost) {
                    throw IllegalStateException("இந்தப் பரிசைப் பெற மேலும் ${item.pointsCost - currentPoints} லீக் புள்ளிகள் தேவை.")
                }

                if (item.pointsCost > 0L) {
                    tx.update(
                        studentRef,
                        mapOf<String, Any>(
                            "rewardPoints" to (currentPoints - item.pointsCost),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.set(
                    claimRef,
                    mapOf<String, Any>(
                        "uid" to uid,
                        "rewardId" to item.id,
                        "rewardTitle" to item.title,
                        "rewardCategory" to item.category.wireValue,
                        "pointsCost" to item.pointsCost,
                        "cashValueRupees" to cashValue,
                        "claimCode" to claimCode,
                        "status" to status,
                        "monthKey" to monthKey,
                        "claimedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(
                RewardClaim(
                    docId = claimId,
                    uid = uid,
                    rewardId = item.id,
                    rewardTitle = item.title,
                    rewardCategory = item.category.wireValue,
                    pointsCost = item.pointsCost,
                    cashValueRupees = cashValue,
                    claimCode = claimCode,
                    status = status,
                    monthKey = monthKey,
                    claimedAt = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimCashPayout(
        pointsToRedeem: Long,
        upiId: String,
        monthKey: String
    ): Result<RewardClaim> {
        var docPath = "students/unauthenticated/reward_claims"
        return try {
            val uid = requireUserId()
            val trimmedUpi = upiId.trim()
            if (pointsToRedeem < PrizeValuePolicy.MIN_REDEEM_POINTS) {
                return Result.failure(
                    IllegalArgumentException("பணப் பரிசு பெற குறைந்தபட்சம் 1,000 புள்ளிகள் (₹50) தேவை.")
                )
            }
            if (pointsToRedeem > 1_000_000L || pointsToRedeem % PrizeValuePolicy.POINTS_PER_RUPEE != 0L) {
                return Result.failure(
                    IllegalArgumentException("20 புள்ளிகளின் மடங்கில் (₹1 வீதம்) புள்ளிகளை உள்ளிடவும்.")
                )
            }
            if (!PrizeValuePolicy.isValidUpiId(trimmedUpi)) {
                return Result.failure(
                    IllegalArgumentException("சரியான UPI ID-ஐ உள்ளிடவும் (எ.கா: name@okaxis).")
                )
            }

            val rupeeValue = PrizeValuePolicy.pointsToRupees(pointsToRedeem)
            val formattedRupees = PrizeValuePolicy.formatRupees(rupeeValue)
            val studentRef = db.collection("students").document(uid)
            val claimId = "cash_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val claimRef = studentRef.collection("reward_claims").document(claimId)
            docPath = claimRef.path

            val claimCode = "GKL-CASH-${monthKey.replace("-", "")}-${claimId.takeLast(6).uppercase()}"
            val rewardId = "cash_upi_$pointsToRedeem"
            val rewardTitle = "$formattedRupees UPI பணப் பரிசு (Cash Payout)"

            db.runTransaction { tx ->
                val studentSnap = tx.get(studentRef)
                val currentPoints = (studentSnap.get("rewardPoints") as? Number)?.toLong() ?: 0L
                if (currentPoints < pointsToRedeem) {
                    throw IllegalStateException(
                        "பணப் பரிசு பெற மேலும் ${pointsToRedeem - currentPoints} லீக் புள்ளிகள் தேவை."
                    )
                }

                tx.update(
                    studentRef,
                    mapOf<String, Any>(
                        "rewardPoints" to (currentPoints - pointsToRedeem),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    claimRef,
                    mapOf<String, Any>(
                        "uid" to uid,
                        "rewardId" to rewardId,
                        "rewardTitle" to rewardTitle,
                        "rewardCategory" to RewardCategory.CASH_PAYOUT.wireValue,
                        "pointsCost" to pointsToRedeem,
                        "cashValueRupees" to rupeeValue,
                        "payoutMethod" to "upi",
                        "payoutDestination" to trimmedUpi,
                        "claimCode" to claimCode,
                        "status" to "confirmed",
                        "monthKey" to monthKey,
                        "claimedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(
                RewardClaim(
                    docId = claimId,
                    uid = uid,
                    rewardId = rewardId,
                    rewardTitle = rewardTitle,
                    rewardCategory = RewardCategory.CASH_PAYOUT.wireValue,
                    pointsCost = pointsToRedeem,
                    cashValueRupees = rupeeValue,
                    payoutMethod = "upi",
                    payoutDestination = trimmedUpi,
                    claimCode = claimCode,
                    status = "confirmed",
                    monthKey = monthKey,
                    claimedAt = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyReferrals(uid: String): Flow<List<ReferralRecord>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "referrals"
        emitAll(
            db.collection(path)
                .whereEqualTo("referrerUid", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ReferralRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    fun observeIncomingReferral(uid: String): Flow<ReferralRecord?> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(null)
            return@flow
        }
        val path = "referrals/$uid"
        emitAll(
            db.collection("referrals").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        ReferralRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                }
        )
    }

    /**
     * Ensures the signed-in student has a deterministic unique referral code saved on their
     * profile (one-time backfill for legacy profiles via Action G) and published in the
     * lookup directory `referral_codes/{code}`. Idempotent and safe to call on every startup.
     */
    suspend fun ensureReferralCodeRegistered(student: StudentProfile): Result<String> {
        var docPath = "referral_codes/unauthenticated"
        return try {
            val uid = requireUserId()
            require(uid == student.uid) { "உள்நுழைந்த கணக்கு பொருந்தவில்லை." }

            val code = student.referralCode
                ?.takeIf { ReferralPolicy.isValidCodeFormat(it) }
                ?: ReferralPolicy.codeForUid(uid)
            val cleanName = student.displayName.trim().take(80).takeIf { it.length >= 2 } ?: "தமிழ் மாணவர்"

            // 1. One-time backfill on legacy StudentProfile docs lacking referralCode
            if (student.referralCode.isNullOrBlank()) {
                val studentRef = db.collection("students").document(uid)
                docPath = studentRef.path
                runCatching {
                    studentRef.update(
                        mapOf<String, Any>(
                            "referralCode" to code,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // 2. Ensure exact-lookup directory doc referral_codes/{code} exists
            val codeRef = db.collection("referral_codes").document(code)
            docPath = codeRef.path
            val existingCodeSnap = codeRef.get().await()
            if (!existingCodeSnap.exists()) {
                codeRef.set(
                    mapOf<String, Any>(
                        "code" to code,
                        "ownerUid" to uid,
                        "ownerName" to cleanName,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Links the signed-in student to a friend's referral code before their first quiz completion.
     * Enforces valid format, exact lookup in `referral_codes/{code}`, no self-referral,
     * pre-first-quiz eligibility, and max one referral per student (`referrals/{uid}`).
     */
    suspend fun applyReferralCode(
        student: StudentProfile,
        rawCode: String
    ): Result<ReferralRecord> {
        var docPath = "referral_codes/lookup"
        return try {
            val uid = requireUserId()
            require(uid == student.uid) { "உள்நுழைந்த கணக்கு பொருந்தவில்லை." }

            val normalized = ReferralPolicy.normalizeCode(rawCode)
            if (!ReferralPolicy.isValidCodeFormat(normalized)) {
                return Result.failure(
                    IllegalArgumentException("சரியான பரிந்துரை குறியீட்டை உள்ளிடவும் (எ.கா: GKL4K9M2P).")
                )
            }

            val myCode = student.referralCode?.takeIf { ReferralPolicy.isValidCodeFormat(it) }
                ?: ReferralPolicy.codeForUid(uid)
            if (normalized == myCode) {
                return Result.failure(
                    IllegalArgumentException("உங்கள் சொந்த பரிந்துரை குறியீட்டைப் பயன்படுத்த முடியாது.")
                )
            }

            if (student.tournamentsCompleted > 0L || student.practiceTournamentsCompleted > 0L) {
                return Result.failure(
                    IllegalStateException("முதல் வினாடி வினாவை முடிப்பதற்கு முன்பு மட்டுமே பரிந்துரை குறியீட்டைப் பயன்படுத்த முடியும்.")
                )
            }

            val referralRef = db.collection("referrals").document(uid)
            docPath = referralRef.path
            val existingReferral = referralRef.get().await()
            if (existingReferral.exists()) {
                return Result.failure(
                    IllegalStateException("உங்கள் கணக்கில் ஏற்கனவே பரிந்துரை குறியீடு இணைக்கப்பட்டுள்ளது.")
                )
            }

            val codeRef = db.collection("referral_codes").document(normalized)
            docPath = codeRef.path
            val codeSnap = codeRef.get().await()
            if (!codeSnap.exists()) {
                return Result.failure(
                    IllegalArgumentException("இந்தப் பரிந்துரை குறியீடு ($normalized) இல்லை. சரியான குறியீட்டைச் சரிபார்க்கவும்.")
                )
            }

            val referrerUid = codeSnap.getString("ownerUid")?.trim().orEmpty()
            val referrerName = codeSnap.getString("ownerName")?.trim()?.take(80)
                ?.takeIf { it.length >= 2 } ?: "GK League மாணவர்"
            if (referrerUid.isBlank() || referrerUid == uid) {
                return Result.failure(
                    IllegalArgumentException("உங்கள் சொந்த பரிந்துரை குறியீட்டைப் பயன்படுத்த முடியாது.")
                )
            }

            val myName = student.displayName.trim().take(80).takeIf { it.length >= 2 } ?: "தமிழ் மாணவர்"
            docPath = referralRef.path
            referralRef.set(
                mapOf<String, Any>(
                    "referredUid" to uid,
                    "referredName" to myName,
                    "referrerUid" to referrerUid,
                    "referrerName" to referrerName,
                    "referralCode" to normalized,
                    "status" to "pending",
                    "rewardPoints" to ReferralPolicy.BONUS_POINTS,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                ReferralRecord(
                    docId = uid,
                    referredUid = uid,
                    referredName = myName,
                    referrerUid = referrerUid,
                    referrerName = referrerName,
                    referralCode = normalized,
                    status = "pending",
                    rewardPoints = ReferralPolicy.BONUS_POINTS,
                    createdAt = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Marks the signed-in student's own incoming referral (`referrals/{uid}`) as `qualified`
     * once they have completed at least 1 official daily exam or small practice tournament.
     */
    suspend fun qualifyMyReferralIfPending(): Result<Boolean> {
        var docPath = "referrals/unauthenticated"
        return try {
            val uid = requireUserId()
            val referralRef = db.collection("referrals").document(uid)
            docPath = referralRef.path
            val snap = referralRef.get().await()
            if (!snap.exists() || snap.getString("status") != "pending") {
                return Result.success(false)
            }
            referralRef.update(
                mapOf<String, Any>(
                    "status" to "qualified",
                    "qualifiedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Atomically settles a qualified friend's referral (`referrals/{referredUid}`: qualified -> credited)
     * and credits exact +100 reward points to the referrer (`students/{uid}` Action F).
     * Idempotent if already credited.
     */
    suspend fun creditQualifiedReferral(referredUid: String): Result<Long> {
        var docPath = "referrals/$referredUid"
        return try {
            val uid = requireUserId()
            require(referredUid.isNotBlank() && referredUid != uid) { "செல்லாத பரிந்துரை பதிவு." }

            val studentRef = db.collection("students").document(uid)
            val referralRef = db.collection("referrals").document(referredUid)
            docPath = referralRef.path

            val newBalance = db.runTransaction { tx ->
                // Reads before writes
                val studentSnap = tx.get(studentRef)
                val referralSnap = tx.get(referralRef)

                val currentPts = (studentSnap.get("rewardPoints") as? Number)?.toLong() ?: 0L
                if (!referralSnap.exists()) return@runTransaction currentPts
                val status = referralSnap.getString("status") ?: ""
                val ownerReferrer = referralSnap.getString("referrerUid") ?: ""
                if (ownerReferrer != uid || status != "qualified") {
                    return@runTransaction currentPts
                }

                val currentCount = (studentSnap.get("referralCount") as? Number)?.toLong() ?: 0L
                val currentEarned = (studentSnap.get("referralPointsEarned") as? Number)?.toLong() ?: 0L
                val updatedPts = currentPts + ReferralPolicy.BONUS_POINTS

                tx.update(
                    referralRef,
                    mapOf<String, Any>(
                        "status" to "credited",
                        "creditedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    studentRef,
                    mapOf<String, Any>(
                        "rewardPoints" to updatedPts,
                        "referralCount" to (currentCount + 1L),
                        "referralPointsEarned" to (currentEarned + ReferralPolicy.BONUS_POINTS),
                        "lastCreditedReferralUid" to referredUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                updatedPts
            }.await()

            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }
}
