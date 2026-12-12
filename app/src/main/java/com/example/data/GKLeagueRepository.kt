package com.example.data

import android.content.Context
import com.example.R
import com.example.security.PointSecurityPolicy
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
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
    val projectedPoints: Long = pointsEarned,
    val pointsAllocated: Boolean = false,
    val streakAfter: Long,
    val timedOut: Boolean = false,
    val endedEarlyByQuit: Boolean = false,
    val rewardCreditError: String? = null
)

data class TournamentResultSettlementOutcome(
    val dateKey: String,
    val finalRank: Int,
    val pointsAllocated: Long,
    val passed: Boolean,
    val newBalance: Long
)

class DailyPointsCapExceededException(
    val dailyEarned: Long,
    val attemptedDelta: Long,
    val studentName: String,
    val schoolName: String?,
    val district: String?,
    val currentPoints: Long
) : IllegalStateException(
    "தினசரி 500 புள்ளி பாதுகாப்பு வரம்பு முடிந்தது ($dailyEarned/500 புள்ளிகள்). நாளை மீண்டும் புள்ளிகள் சேர்க்கலாம். (Daily 500-point security cap reached.)"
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

    private val recentQuestionHistoryStore: RecentQuestionHistoryStore? by lazy {
        appContext?.let { RecentQuestionHistoryStore(it) }
    }

    @Volatile
    private var cachedMergedQuestionBank: List<TextbookQuestion>? = null

    @Volatile
    private var cachedRemoteSyncMillis: Long = 0L

    fun getRecentQuestionIds(uid: String): Set<String> {
        return recentQuestionHistoryStore?.getRecentIds(uid).orEmpty()
    }

    fun recordServedQuestionIds(uid: String, questionIds: Collection<String>) {
        recentQuestionHistoryStore?.recordServedIds(uid, questionIds)
    }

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
            val (normDistrict, normInstType) = normalizeDistrictAndInstitutionType(
                district = student.district,
                institutionType = student.institutionType,
                schoolName = cleanSchool
            )

            val payload = hashMapOf<String, Any>(
                "uid" to uid,
                "dateKey" to dateKey,
                "studentName" to cleanName,
                "schoolName" to cleanSchool,
                "gradeLevel" to cleanGrade,
                "visibility" to "public_lobby",
                "joinedAt" to FieldValue.serverTimestamp()
            )
            if (normDistrict != null) payload["district"] = normDistrict
            if (normInstType != null) payload["institutionType"] = normInstType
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
                "தினசரி 20 வினா தேர்வில் 12+ மதிப்பெண் பெற்றால் தரவரிசைப்படி 5–50 புள்ளிகளும், 10 வினா சிறிய பயிற்சிப் போட்டியில் -0.25 எதிர்மறை மதிப்பெண்ணுடன் 6/10 தேர்ச்சி பெற்றால் +2 புள்ளிகளும் உங்கள் கணக்கில் மற்றும் நடப்பு மாத முதல் 100 பட்டியலில் சேரும்."
            topic.contains("தினசரி") ->
                "தினசரி 20 வினா தேர்வு (10 நிமிடம்) தினமும் இரவு 8:00 முதல் 8:15 வரை (IST) மட்டுமே திறக்கும். ஒரு நாளைக்கு ஒரு முறை மட்டுமே எழுத முடியும்; இடையில் வெளியேறினால் அதுவரை குறித்த விடைகள் தானாகப் பதிவாகும்."
            topic.contains("பயிற்சி") || topic.contains("விளம்பரம்") ->
                "இரவு 8:00–8:15 தவிர மற்ற நேரங்களில் முழு விளம்பரத்தைப் பார்த்து 10 வினா (5 நிமிடம், -0.25 எதிர்மறை மதிப்பெண்) பயிற்சிப் போட்டியை எத்தனை முறை வேண்டுமானாலும் விளையாடி 6/10 தேர்ச்சி பெற்றால் ஒவ்வொரு முறையும் +2 புள்ளிகள் வெல்லலாம்."
            topic.contains("பரிசு") ->
                "பரிசுக் கடையில் பெற்ற பரிசுகள் மற்றும் சான்றிதழ்களின் குறியீடுகள் அனைத்தும் வரலாறு மற்றும் பரிசுகள் பக்கத்தில் பாதுகாப்பாகச் சேமிக்கப்பட்டுள்ளன."
            topic.contains("சுயவிவரம்") ->
                "மெனுவில் உள்ள 'சுயவிவரம் திருத்து' மூலம் உங்கள் பெயர், பள்ளி மற்றும் வகுப்பை எப்போது வேண்டுமானாலும் புதுப்பிக்கலாம்."
            else ->
                "Vinaval உதவிக்குழு உங்கள் கோரிக்கையைப் பெற்றுக்கொண்டது. மேலும் தகவலுக்கு உதவி & FAQ அல்லது விதிகள் பக்கத்தையும் பார்க்கலாம்."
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

    private fun normalizeDistrictAndInstitutionType(
        district: String?,
        institutionType: String?,
        schoolName: String
    ): Pair<String?, String?> {
        val rawDistrict = district?.trim().orEmpty()
        val normDistrict = if (rawDistrict.isEmpty()) {
            null
        } else {
            TamilNaduDistricts.findByName(rawDistrict)?.englishName
                ?: rawDistrict.take(60).takeIf { it.length >= 2 }
        }
        val normType = when {
            InstitutionType.isGovtAspirant(institutionType, schoolName) -> InstitutionType.GOVT_ASPIRANT
            institutionType == InstitutionType.SCHOOL -> InstitutionType.SCHOOL
            institutionType == InstitutionType.COLLEGE -> InstitutionType.COLLEGE
            institutionType == InstitutionType.GOVT_ASPIRANT -> InstitutionType.GOVT_ASPIRANT
            else -> null
        }
        return normDistrict to normType
    }

    suspend fun updateStudentProfile(
        displayName: String,
        schoolName: String,
        gradeLevel: String,
        district: String? = null,
        institutionType: String? = null,
        phoneNumber: String? = null,
        address: String? = null,
        profilePictureUrl: String? = null
    ): Result<Unit> {
        val cleanName = displayName.trim().take(80)
        val cleanSchool = schoolName.trim().take(120)
        val cleanGrade = gradeLevel.trim().take(40).ifBlank { "அனைத்து வயது" }
        val (normalizedDistrict, normalizedInstType) = normalizeDistrictAndInstitutionType(
            district = district,
            institutionType = institutionType,
            schoolName = cleanSchool
        )

        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("உங்கள் முழுப் பெயரை உள்ளிடவும் (குறைந்தது 2 எழுத்துகள்)."))
        if (cleanSchool.length < 2) return Result.failure(IllegalArgumentException("உங்கள் பள்ளி, கல்லூரி அல்லது அரசுத் தேர்வுப் பிரிவைத் தேர்ந்தெடுக்கவும்."))

        val rawPhone = phoneNumber?.trim().orEmpty()
        val normalizedPhone = if (rawPhone.isEmpty()) {
            null
        } else {
            if (!StudentContactPolicy.isValidPhoneNumber(rawPhone)) {
                return Result.failure(
                    IllegalArgumentException("சரியான 10 இலக்க கைபேசி எண்ணை உள்ளிடவும் (எ.கா: 9876543210).")
                )
            }
            StudentContactPolicy.normalizePhoneNumber(rawPhone)
        }

        val rawAddress = address?.trim().orEmpty()
        val normalizedAddress = if (rawAddress.isEmpty()) {
            null
        } else {
            if (!StudentContactPolicy.isValidAddress(rawAddress)) {
                return Result.failure(
                    IllegalArgumentException("பரிசு அனுப்ப முழு முகவரி மற்றும் பின்கோடை உள்ளிடவும் (குறைந்தது 10 எழுத்துகள்).")
                )
            }
            StudentContactPolicy.normalizeAddress(rawAddress)
        }

        if (!StudentContactPolicy.isValidProfilePictureUrl(profilePictureUrl)) {
            return Result.failure(
                IllegalArgumentException("தேர்ந்தெடுத்த சுயவிவரப் படம் செல்லுபடியாகவில்லை. வேறொரு படத்தைத் தேர்ந்தெடுக்கவும்.")
            )
        }
        val normalizedPhoto = StudentContactPolicy.normalizeProfilePictureUrl(profilePictureUrl)

        val newPhoneHash = normalizedPhone?.let { StudentContactPolicy.computePhoneHash(it) }
        var docPath = "students/unauthenticated"
        var operation = OperationType.UPDATE
        return try {
            val uid = requireUserId()
            val docRef = db.collection("students").document(uid)
            docPath = docRef.path
            val existingCheck = docRef.get().await()

            if (!existingCheck.exists()) {
                operation = OperationType.CREATE
                val createMap = hashMapOf<String, Any>(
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
                if (normalizedDistrict != null) createMap["district"] = normalizedDistrict
                if (normalizedInstType != null) createMap["institutionType"] = normalizedInstType
                if (normalizedAddress != null) createMap["address"] = normalizedAddress
                if (normalizedPhoto != null) createMap["profilePictureUrl"] = normalizedPhoto
                docRef.set(createMap).await()
                if (normalizedPhone == null) {
                    return Result.success(Unit)
                }
            }

            operation = OperationType.UPDATE
            db.runTransaction { tx ->
                // All reads MUST execute before any writes in a Firestore transaction
                val studentSnap = tx.get(docRef)
                val prevName = studentSnap.getString("displayName") ?: ""
                val prevSchool = studentSnap.getString("schoolName") ?: ""
                val prevDistrict = studentSnap.getString("district")
                val prevInstType = studentSnap.getString("institutionType")
                val prevGrade = studentSnap.getString("gradeLevel") ?: ""
                val prevPhone = studentSnap.getString("phoneNumber")
                val prevPhoneHash = studentSnap.getString("phoneHash")
                    ?: StudentContactPolicy.computePhoneHash(prevPhone)
                val wasPhoneVerified = studentSnap.getBoolean("phoneVerified") == true
                val prevAddress = studentSnap.getString("address")
                val prevPhoto = studentSnap.getString("profilePictureUrl")

                if (wasPhoneVerified && normalizedPhone != prevPhone) {
                    throw IllegalStateException(
                        "OTP சரிபார்க்கப்பட்ட கைபேசி எண்ணை நேரடியாக மாற்ற முடியாது. 'எண்ணை மாற்று (OTP)' பொத்தான் வழியாக புதிய எண்ணை OTP சரிபார்த்து மாற்றவும்."
                    )
                }

                val effectivePhone = if (wasPhoneVerified) prevPhone else normalizedPhone
                val effectivePhoneHash = if (wasPhoneVerified) prevPhoneHash else newPhoneHash

                val newRegRef = effectivePhoneHash?.let { db.collection("phone_registry").document(it) }
                val oldRegRef = if (!wasPhoneVerified && prevPhoneHash != null && prevPhoneHash != effectivePhoneHash) {
                    db.collection("phone_registry").document(prevPhoneHash)
                } else {
                    null
                }
                val newRegSnap = newRegRef?.let { tx.get(it) }
                val oldRegSnap = oldRegRef?.let { tx.get(it) }

                if (!wasPhoneVerified && newRegSnap != null && newRegSnap.exists()) {
                    val ownerUid = newRegSnap.getString("uid")
                    if (ownerUid != null && ownerUid != uid) {
                        throw IllegalStateException(
                            "இந்த கைபேசி எண் ஏற்கனவே வேறொரு மாணவர் கணக்கில் பயன்படுத்தப்படுகிறது. ஒரு கைபேசி எண்ணை ஒரு கணக்கில் மட்டுமே சேர்க்க முடியும்."
                        )
                    }
                }

                val isNoOp = prevName == cleanName &&
                    prevSchool == cleanSchool &&
                    prevDistrict == normalizedDistrict &&
                    prevInstType == normalizedInstType &&
                    prevGrade == cleanGrade &&
                    prevPhone == effectivePhone &&
                    prevPhoneHash == effectivePhoneHash &&
                    prevAddress == normalizedAddress &&
                    prevPhoto == normalizedPhoto &&
                    (effectivePhoneHash == null || (newRegSnap != null && newRegSnap.exists()))
                if (isNoOp) {
                    return@runTransaction Unit
                }

                if (!wasPhoneVerified) {
                    if (oldRegRef != null && oldRegSnap != null && oldRegSnap.exists() &&
                        oldRegSnap.getString("uid") == uid
                    ) {
                        tx.delete(oldRegRef)
                    }
                    if (newRegRef != null && effectivePhoneHash != null &&
                        (newRegSnap == null || !newRegSnap.exists())
                    ) {
                        tx.set(
                            newRegRef,
                            mapOf<String, Any>(
                                "phoneHash" to effectivePhoneHash,
                                "uid" to uid,
                                "verified" to false,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                val updateMap = hashMapOf<String, Any?>(
                    "displayName" to cleanName,
                    "schoolName" to cleanSchool,
                    "district" to normalizedDistrict,
                    "institutionType" to normalizedInstType,
                    "gradeLevel" to cleanGrade,
                    "phoneNumber" to effectivePhone,
                    "phoneHash" to effectivePhoneHash,
                    "address" to normalizedAddress,
                    "profilePictureUrl" to normalizedPhoto,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.update(docRef, updateMap)
            }.await()

            // Best-effort non-fatal display sync to active month & today's leaderboard documents
            // so district / institution / Government Exam Aspirant filters immediately reflect updates
            runCatching {
                val monthKey = LeagueTimeUtils.currentMonthKey()
                val monthlyRef = db.collection("monthly_rankings").document("${monthKey}_$uid")
                if (monthlyRef.get().await().exists()) {
                    monthlyRef.update(
                        hashMapOf<String, Any?>(
                            "studentName" to cleanName,
                            "schoolName" to cleanSchool,
                            "district" to normalizedDistrict,
                            "institutionType" to normalizedInstType,
                            "gradeLevel" to cleanGrade,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            runCatching {
                val dateKey = LeagueTimeUtils.todayDateKey()
                val dailyRef = db.collection("tournament_submissions").document("${dateKey}_$uid")
                if (dailyRef.get().await().exists()) {
                    dailyRef.update(
                        hashMapOf<String, Any?>(
                            "studentName" to cleanName,
                            "schoolName" to cleanSchool,
                            "district" to normalizedDistrict,
                            "institutionType" to normalizedInstType,
                            "gradeLevel" to cleanGrade
                        )
                    ).await()
                }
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
     * Checks whether a 10-digit Indian mobile number is available for the currently signed-in
     * student via an exact hash lookup on `/phone_registry/{phoneHash}`.
     * Returns `true` if unowned or already owned by the current student, `false` if owned by another account.
     */
    suspend fun checkPhoneNumberAvailability(rawPhone: String): Result<Boolean> {
        val normalized = StudentContactPolicy.normalizePhoneNumber(rawPhone)
        val phoneHash = StudentContactPolicy.computePhoneHash(normalized)
        if (normalized == null || phoneHash == null) {
            return Result.failure(
                IllegalArgumentException("சரியான 10 இலக்க இந்திய கைபேசி எண்ணை உள்ளிடவும் (6–9 இல் தொடங்க வேண்டும்).")
            )
        }
        val path = "phone_registry/$phoneHash"
        return try {
            val uid = requireUserId()
            val snap = db.collection("phone_registry").document(phoneHash).get().await()
            val available = !snap.exists() || snap.getString("uid") == uid
            Result.success(available)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically commits a Firebase SMS OTP-verified mobile number to `/students/{uid}`
     * and `/phone_registry/{newHash}` while releasing any previously owned `/phone_registry/{oldHash}`.
     * Must be invoked immediately after [com.example.security.PhoneOtpVerificationManager]
     * links/updates the phone credential and refreshes the Firebase Auth ID token.
     */
    suspend fun commitVerifiedPhoneNumber(rawPhone: String): Result<String> {
        val normalized = StudentContactPolicy.normalizePhoneNumber(rawPhone)
        val newPhoneHash = StudentContactPolicy.computePhoneHash(normalized)
        if (normalized == null || newPhoneHash == null) {
            return Result.failure(
                IllegalArgumentException("சரியான 10 இலக்க இந்திய கைபேசி எண்ணை உள்ளிடவும்.")
            )
        }
        var docPath = "students/unauthenticated"
        return try {
            val uid = requireUserId()
            val studentRef = db.collection("students").document(uid)
            val newRegRef = db.collection("phone_registry").document(newPhoneHash)
            docPath = studentRef.path

            db.runTransaction { tx ->
                // All reads MUST execute before any writes in a Firestore transaction
                val studentSnap = tx.get(studentRef)
                if (!studentSnap.exists()) {
                    throw IllegalStateException("மாணவர் சுயவிவரம் கிடைக்கவில்லை. மீண்டும் முயற்சிக்கவும்.")
                }
                val oldPhone = studentSnap.getString("phoneNumber")
                val oldPhoneHash = studentSnap.getString("phoneHash")
                    ?: StudentContactPolicy.computePhoneHash(oldPhone)
                val oldRegRef = if (oldPhoneHash != null && oldPhoneHash != newPhoneHash) {
                    db.collection("phone_registry").document(oldPhoneHash)
                } else {
                    null
                }

                val newRegSnap = tx.get(newRegRef)
                val oldRegSnap = oldRegRef?.let { tx.get(it) }

                if (newRegSnap.exists()) {
                    val ownerUid = newRegSnap.getString("uid")
                    if (ownerUid != null && ownerUid != uid) {
                        throw IllegalStateException(
                            "இந்த கைபேசி எண் ஏற்கனவே வேறொரு மாணவர் கணக்குடன் இணைக்கப்பட்டுள்ளது. ஒரு கைபேசி எண்ணை ஒரு கணக்கில் மட்டுமே பயன்படுத்த முடியும்."
                        )
                    }
                }

                if (oldRegRef != null && oldRegSnap != null && oldRegSnap.exists() &&
                    oldRegSnap.getString("uid") == uid
                ) {
                    tx.delete(oldRegRef)
                }

                if (newRegSnap.exists()) {
                    tx.update(
                        newRegRef,
                        mapOf<String, Any>(
                            "verified" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        newRegRef,
                        mapOf<String, Any>(
                            "phoneHash" to newPhoneHash,
                            "uid" to uid,
                            "verified" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    studentRef,
                    mapOf<String, Any>(
                        "phoneNumber" to normalized,
                        "phoneHash" to newPhoneHash,
                        "phoneVerified" to true,
                        "phoneVerifiedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(normalized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Local-first hybrid loader for the Tamil Nadu State Board (Samacheer Kalvi) Class 6–12
     * textbook question bank (8,050+ bundled verified questions across 14 JSONL files) merged
     * with any custom/admin-edited Firestore `question_bank` documents by `docId`.
     *
     * Avoids slow client-side bulk uploads of 8,050+ documents while keeping custom Firestore
     * additions and edits live across all quiz and tournament modes.
     */
    suspend fun ensureAndFetchQuestionBank(
        forceRefreshRemote: Boolean = false
    ): Result<List<TextbookQuestion>> {
        val collectionPath = "question_bank"
        return try {
            val now = System.currentTimeMillis()
            val cached = cachedMergedQuestionBank
            if (!forceRefreshRemote && cached != null && (now - cachedRemoteSyncMillis) < REMOTE_BANK_CACHE_TTL_MS) {
                return Result.success(cached)
            }

            // 1. Load 8,050+ verified Samacheer Kalvi questions locally on Dispatchers.IO (cached in memory)
            val localQuestions = withContext(Dispatchers.IO) {
                val ctx = appContext
                    ?: throw IllegalStateException("பாடநூல் வினா வங்கியை ஏற்ற ApplicationContext தேவை.")
                TamilNaduTextbookData.loadAllQuestions(ctx).map { it.toTextbookQuestion() }
            }

            // 2. Fetch any custom/admin Firestore overlay questions (gracefully falls back to local bank if offline)
            val remoteDocs: List<TextbookQuestion> = if (auth.currentUser != null) {
                try {
                    val querySnap = db.collection(collectionPath)
                        .whereEqualTo("visibility", "public_question_bank")
                        .get()
                        .await()
                    querySnap.toObjects(
                        TextbookQuestion::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.LIST, collectionPath)
                    emptyList()
                }
            } else {
                emptyList()
            }

            // 3. Merge by docId off the main thread: built-in 8,050+ bank first, then Firestore custom additions/overrides on top
            val mergedList = withContext(Dispatchers.Default) {
                val mergedById = LinkedHashMap<String, TextbookQuestion>(localQuestions.size + remoteDocs.size)
                for (q in localQuestions) {
                    mergedById[q.docId] = q
                }
                for (remote in remoteDocs) {
                    val id = remote.docId.trim()
                    if (id.isNotBlank() && remote.prompt.isNotBlank()) {
                        mergedById[id] = remote
                    }
                }
                mergedById.values.toList()
            }
            cachedMergedQuestionBank = mergedList
            cachedRemoteSyncMillis = now
            Result.success(mergedList)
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
     * Builds a fresh 20-question Tamil Nadu Class 6–12 Samacheer Kalvi exam paper from the
     * 8,050+ hybrid question bank, stratified across Classes 6–12 & subjects while avoiding
     * recently served questions for this student, and shuffles each question's 4 choices fresh.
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
                    IllegalStateException("வினா வங்கியில் போதுமான பாடநூல் வினாக்கள் இல்லை (${bank.size}/${DailyExamRules.TOTAL_QUESTIONS}).")
                )
            }

            val recentIds = getRecentQuestionIds(uid)
            val chosenRaw = QuestionBankSampler.selectMixedTournamentQuestions(
                bank = bank,
                count = DailyExamRules.TOTAL_QUESTIONS,
                recentlySeenIds = recentIds
            )
            recordServedQuestionIds(uid, chosenRaw.map { it.docId })

            val selectedQuestions = chosenRaw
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
            val uid = requireUserId()
            // Load 8,050+ Samacheer Kalvi Class 6–12 local + Firestore hybrid bank and filter by class/subject
            val allBank = ensureAndFetchQuestionBank().getOrElse { return Result.failure(it) }
            val requiredCount = PracticeTournamentRules.TOTAL_QUESTIONS
            val recentIds = getRecentQuestionIds(uid)

            val chosenRaw = QuestionBankSampler.selectFilteredPracticeQuestions(
                bank = allBank,
                standard = standard,
                subject = subject,
                count = requiredCount,
                recentlySeenIds = recentIds
            )
            recordServedQuestionIds(uid, chosenRaw.map { it.docId })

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
                !subject.isNullOrBlank() -> {
                    val rangeTag = if (subject in TamilNaduTextbookData.HIGHER_SECONDARY_SUBJECTS) "11–12" else "6–12"
                    "$subject சிறிய பயிற்சிப் போட்டி ($rangeTag)"
                }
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
            val netScore = PracticeTournamentRules.calculateNetScore(
                correctCount = safeCorrect,
                wrongCount = safeWrong
            )
            val passed = PracticeTournamentRules.isPassed(netScore)
            val earnedPoints = PracticeTournamentRules.rewardPointsForScore(netScore)

            val todayKey = LeagueTimeUtils.todayDateKey()
            val monthKey = dateKey.take(7)
            val studentRef = db.collection("students").document(uid)
            val attemptRef = studentRef.collection("practice_attempts").document(cleanAttemptId)
            val monthlyRef = db.collection("monthly_rankings").document("${monthKey}_$uid")
            val ledgerId = PointLedgerFactory.newEntryId("prac")
            val ledgerRef = studentRef.collection("point_ledger").document(ledgerId)
            docPath = attemptRef.path

            val newBalance = try {
                db.runTransaction { tx ->
                    // All reads MUST happen before any writes inside a Firestore transaction
                    val studentSnap = tx.get(studentRef)
                    val existingAttempt = tx.get(attemptRef)
                    val monthlySnap = if (earnedPoints > 0L) tx.get(monthlyRef) else null

                    val currentPts = (studentSnap.get("rewardPoints") as? Number)?.toLong() ?: 0L
                    if (existingAttempt.exists()) {
                        return@runTransaction currentPts
                    }
                    val currentPracticeCount = (studentSnap.get("practiceTournamentsCompleted") as? Number)?.toLong() ?: 0L

                    val studentName = studentSnap.getString("displayName")
                        ?.trim()?.take(80)?.takeIf { it.length >= 2 } ?: "தமிழ் மாணவர்"
                    val schoolName = studentSnap.getString("schoolName")
                        ?.trim()?.take(120)?.takeIf { it.length >= 2 } ?: "அரசு பள்ளி"
                    val gradeLevel = studentSnap.getString("gradeLevel")
                        ?.trim()?.take(40)?.takeIf { it.length >= 2 } ?: "அனைத்து வயது"
                    val (normDistrict, normInstType) = normalizeDistrictAndInstitutionType(
                        district = studentSnap.getString("district"),
                        institutionType = studentSnap.getString("institutionType"),
                        schoolName = schoolName
                    )

                    val prevDailyDate = studentSnap.getString("dailyPointsDate")
                    val prevDailyEarned = (studentSnap.get("dailyPointsEarned") as? Number)?.toLong() ?: 0L
                    val effectiveDailyToday = if (prevDailyDate == todayKey) prevDailyEarned.coerceAtLeast(0L) else 0L
                    if (earnedPoints > 0L && effectiveDailyToday + earnedPoints > PointSecurityPolicy.DAILY_POINTS_HARD_CAP) {
                        throw DailyPointsCapExceededException(
                            dailyEarned = effectiveDailyToday,
                            attemptedDelta = earnedPoints,
                            studentName = studentName,
                            schoolName = schoolName,
                            district = normDistrict,
                            currentPoints = currentPts
                        )
                    }

                    val updatedPts = currentPts + earnedPoints
                    val studentUpdate = hashMapOf<String, Any>(
                        "rewardPoints" to updatedPts,
                        "practiceTournamentsCompleted" to (currentPracticeCount + 1L),
                        "lastPracticeAttemptId" to cleanAttemptId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (earnedPoints > 0L) {
                        studentUpdate["dailyPointsDate"] = todayKey
                        studentUpdate["dailyPointsEarned"] = effectiveDailyToday + earnedPoints
                    }

                    tx.update(studentRef, studentUpdate)
                    tx.set(
                        attemptRef,
                        mapOf<String, Any>(
                            "attemptId" to cleanAttemptId,
                            "uid" to uid,
                            "dateKey" to dateKey,
                            "modeLabel" to safeModeLabel,
                            "score" to netScore,
                            "correctCount" to safeCorrect.toLong(),
                            "wrongCount" to safeWrong.toLong(),
                            "unansweredCount" to safeUnanswered.toLong(),
                            "totalQuestions" to safeTotal.toLong(),
                            "passed" to passed,
                            "durationMillis" to safeDuration,
                            "pointsEarned" to earnedPoints,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (earnedPoints > 0L) {
                        tx.set(
                            ledgerRef,
                            PointLedgerFactory.buildPayload(
                                entryId = ledgerId,
                                uid = uid,
                                dateKey = todayKey,
                                source = PointLedgerSource.PRACTICE_QUIZ,
                                delta = earnedPoints,
                                balanceBefore = currentPts,
                                balanceAfter = updatedPts,
                                referenceId = cleanAttemptId,
                                note = "Practice quiz passed ($safeCorrect/$safeTotal)"
                            )
                        )
                        if (monthlySnap == null || !monthlySnap.exists()) {
                            val createMonthly = hashMapOf<String, Any>(
                                "uid" to uid,
                                "monthKey" to monthKey,
                                "studentName" to studentName,
                                "schoolName" to schoolName,
                                "gradeLevel" to gradeLevel,
                                "monthlyScore" to earnedPoints,
                                "tournamentsPlayed" to 0L,
                                "totalDurationMillis" to safeDuration,
                                "visibility" to "public_leaderboard",
                                "lastSubmittedAt" to FieldValue.serverTimestamp(),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            if (normDistrict != null) createMonthly["district"] = normDistrict
                            if (normInstType != null) createMonthly["institutionType"] = normInstType
                            tx.set(monthlyRef, createMonthly)
                        } else {
                            val prevScore = (monthlySnap.get("monthlyScore") as? Number)?.toLong() ?: 0L
                            val prevPlayed = (monthlySnap.get("tournamentsPlayed") as? Number)?.toLong() ?: 0L
                            val prevDur = (monthlySnap.get("totalDurationMillis") as? Number)?.toLong() ?: 0L
                            val updateMonthly = hashMapOf<String, Any?>(
                                "studentName" to studentName,
                                "schoolName" to schoolName,
                                "district" to normDistrict,
                                "institutionType" to normInstType,
                                "gradeLevel" to gradeLevel,
                                "monthlyScore" to (prevScore + earnedPoints),
                                "tournamentsPlayed" to prevPlayed,
                                "totalDurationMillis" to (prevDur + safeDuration),
                                "lastSubmittedAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            tx.update(monthlyRef, updateMonthly)
                        }
                    }
                    updatedPts
                }.await()
            } catch (cap: DailyPointsCapExceededException) {
                appContext?.let { ctx ->
                    SecurityAlertRepository(ctx).logStudentSecurityAlert(
                        uid = uid,
                        studentName = cap.studentName,
                        schoolName = cap.schoolName,
                        district = cap.district,
                        alertType = SecurityAlertType.DAILY_POINTS_CAP_EXCEEDED,
                        severity = SecurityAlertSeverity.HIGH,
                        summary = "Blocked +${cap.attemptedDelta} practice pts: already earned ${cap.dailyEarned}/500 pts today",
                        details = "Student attempted to exceed the 500 pts/day hard limit via Practice Quiz ($safeModeLabel).",
                        dailyPointsSnapshot = cap.dailyEarned + cap.attemptedDelta,
                        totalPointsSnapshot = cap.currentPoints,
                        dateKey = todayKey
                    )
                }
                return Result.failure(cap)
            }

            if (PointSecurityPolicy.isSuspiciousExamSpeed(safeTotal, safeCorrect, safeDuration)) {
                appContext?.let { ctx ->
                    SecurityAlertRepository(ctx).logStudentSecurityAlert(
                        uid = uid,
                        studentName = auth.currentUser?.displayName ?: "Student",
                        alertType = SecurityAlertType.SUSPICIOUS_EXAM_SPEED,
                        severity = SecurityAlertSeverity.MEDIUM,
                        summary = "Ultra-fast practice score: $safeCorrect/$safeTotal in ${safeDuration / 1000}s",
                        details = "Completed $safeTotal questions with $safeCorrect correct in ${safeDuration}ms.",
                        dailyPointsSnapshot = earnedPoints,
                        totalPointsSnapshot = newBalance,
                        dateKey = todayKey
                    )
                }
            }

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
            val projectedPoints = evaluation.rewardPoints
            // Points are allocated ONLY after tournament Result Time (9:30 PM IST default, Admin configurable)
            val pointsEarned = 0L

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

            // Preview projected streak after today's exam; claimDailyStreakBonus performs the authoritative atomic streak update.
            val yesterday = LeagueTimeUtils.yesterdayDateKey()
            val newStreak = if (student.lastStreakDate == dateKey) {
                student.currentStreak.coerceAtLeast(1L)
            } else {
                DailyStreakRules.computeNextStreakDay(
                    student = student,
                    todayDateKey = dateKey,
                    yesterdayDateKey = yesterday
                )
            }

            val submissionRef = db.collection("tournament_submissions").document("${dateKey}_$uid")
            val attemptRef = db.collection("students").document(uid).collection("attempts").document(dateKey)
            val studentRef = db.collection("students").document(uid)
            val monthlyRef = db.collection("monthly_rankings").document("${monthKey}_$uid")

            val existingMonthlySnap = monthlyRef.get().await()

            val batch = db.batch()

            val (normDistrict, normInstType) = normalizeDistrictAndInstitutionType(
                district = student.district,
                institutionType = student.institutionType,
                schoolName = student.schoolName
            )

            // 1. Live public daily leaderboard entry (pointsAllocated = false until Result Time)
            currentPath = submissionRef.path
            val submissionPayload = hashMapOf<String, Any>(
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
                "pointsAllocated" to false,
                "visibility" to "public_leaderboard",
                "submittedAt" to FieldValue.serverTimestamp()
            )
            if (normDistrict != null) submissionPayload["district"] = normDistrict
            if (normInstType != null) submissionPayload["institutionType"] = normInstType
            batch.set(submissionRef, submissionPayload)

            // 2. Private quiz attempt breakdown + exact 20 shuffled questions for accurate post-exam review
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
                    "pointsAllocated" to false,
                    "selectedAnswers" to selectedAnswers.map { it.toLong() },
                    "questions" to questionsSnapshot,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            // 3. Update private student stats (rewardPoints remains unchanged until Result Time; streak updated atomically via claimDailyStreakBonus)
            batch.update(
                studentRef,
                mapOf<String, Any>(
                    "rewardPoints" to student.rewardPoints,
                    "totalScore" to (student.totalScore + correctCount.toLong()),
                    "tournamentsCompleted" to (student.tournamentsCompleted + 1L),
                    "lastPlayedDate" to dateKey,
                    "categoryStats" to updatedCategoryStats.mapValues { it.value.toMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // 4. Create or update monthly top-rankers standing (tournamentsPlayed & duration recorded; points added at Result Time)
            if (!existingMonthlySnap.exists()) {
                val createMonthly = hashMapOf<String, Any>(
                    "uid" to uid,
                    "monthKey" to monthKey,
                    "studentName" to student.displayName,
                    "schoolName" to student.schoolName,
                    "gradeLevel" to student.gradeLevel,
                    "monthlyScore" to 0L,
                    "tournamentsPlayed" to 1L,
                    "totalDurationMillis" to safeDuration,
                    "visibility" to "public_leaderboard",
                    "lastSubmittedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (normDistrict != null) createMonthly["district"] = normDistrict
                if (normInstType != null) createMonthly["institutionType"] = normInstType
                batch.set(monthlyRef, createMonthly)
            } else {
                val prevScore = (existingMonthlySnap.get("monthlyScore") as? Number)?.toLong() ?: 0L
                val prevPlayed = (existingMonthlySnap.get("tournamentsPlayed") as? Number)?.toLong() ?: 0L
                val prevDur = (existingMonthlySnap.get("totalDurationMillis") as? Number)?.toLong() ?: 0L
                batch.update(
                    monthlyRef,
                    hashMapOf<String, Any?>(
                        "studentName" to student.displayName,
                        "schoolName" to student.schoolName,
                        "district" to normDistrict,
                        "institutionType" to normInstType,
                        "gradeLevel" to student.gradeLevel,
                        "monthlyScore" to prevScore,
                        "tournamentsPlayed" to (prevPlayed + 1L),
                        "totalDurationMillis" to (prevDur + safeDuration),
                        "lastSubmittedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()

            if (PointSecurityPolicy.isSuspiciousExamSpeed(totalQuestions, correctCount, safeDuration)) {
                appContext?.let { ctx ->
                    SecurityAlertRepository(ctx).logStudentSecurityAlert(
                        uid = uid,
                        studentName = student.displayName,
                        schoolName = student.schoolName,
                        district = normDistrict,
                        alertType = SecurityAlertType.SUSPICIOUS_EXAM_SPEED,
                        severity = SecurityAlertSeverity.MEDIUM,
                        summary = "Ultra-fast daily exam: $correctCount/$totalQuestions in ${safeDuration / 1000}s",
                        details = "Official exam ($dateKey) finished with $correctCount/$totalQuestions correct in ${safeDuration}ms.",
                        dailyPointsSnapshot = PointSecurityPolicy.dailyEarnedToday(student, dateKey),
                        totalPointsSnapshot = student.rewardPoints,
                        dateKey = dateKey
                    )
                }
            }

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
                    projectedPoints = projectedPoints,
                    pointsAllocated = false,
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

    /**
     * Settles final tournament rank and auto-allocates reward points (50 / 20 / 10 / 5 / 0) once
     * the official Result Time (9:30 PM IST default, customizable by Admin) has arrived for [dateKey].
     * Idempotent: guarded by `pointsAllocated == true` inside a Firestore transaction.
     */
    suspend fun settleTournamentResultForDate(
        dateKey: String
    ): Result<TournamentResultSettlementOutcome?> {
        var currentPath = "tournament_submissions/${dateKey}_unauthenticated"
        return try {
            val uid = requireUserId()
            val monthKey = dateKey.take(7)

            // 1. Fetch all submissions for dateKey to compute deterministic final 1-based rank
            val dailySnap = db.collection("tournament_submissions")
                .whereEqualTo("visibility", "public_leaderboard")
                .whereEqualTo("dateKey", dateKey)
                .get()
                .await()
            val rankedSubmissions = TournamentScoringEngine.rankSubmissions(
                dailySnap.toObjects(
                    TournamentSubmission::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )
            val myIndex = rankedSubmissions.indexOfFirst { it.uid == uid }
            val finalRank = if (myIndex >= 0) myIndex + 1 else 1

            val attemptRef = db.collection("students").document(uid).collection("attempts").document(dateKey)
            val submissionRef = db.collection("tournament_submissions").document("${dateKey}_$uid")
            val studentRef = db.collection("students").document(uid)
            val monthlyRef = db.collection("monthly_rankings").document("${monthKey}_$uid")
            currentPath = attemptRef.path

            val todayKey = LeagueTimeUtils.todayDateKey()
            val ledgerId = PointLedgerFactory.newEntryId("daily")
            val ledgerRef = studentRef.collection("point_ledger").document(ledgerId)

            val outcome = try {
                db.runTransaction { tx ->
                    val attemptSnap = tx.get(attemptRef)
                    if (!attemptSnap.exists()) return@runTransaction null

                    val alreadyAllocatedFlag = attemptSnap.getBoolean("pointsAllocated")
                    val existingPointsEarned = (attemptSnap.get("pointsEarned") as? Number)?.toLong() ?: 0L
                    // Legacy attempts created before deferred settlement had pointsAllocated == null and pointsEarned > 0
                    if (alreadyAllocatedFlag == true || (alreadyAllocatedFlag == null && existingPointsEarned > 0L)) {
                        return@runTransaction null
                    }

                    val subSnap = tx.get(submissionRef)
                    val studentSnap = tx.get(studentRef)
                    if (!studentSnap.exists()) return@runTransaction null
                    val monthlySnap = tx.get(monthlyRef)

                    val score = (attemptSnap.get("score") as? Number)?.toDouble() ?: 0.0
                    val passed = (attemptSnap.getBoolean("passed") == true) || DailyExamRules.isPassed(score)
                    val finalPoints = TournamentScoringEngine.calculateRewardPoints(
                        rank = finalRank,
                        passed = passed
                    )

                    val currentPoints = (studentSnap.get("rewardPoints") as? Number)?.toLong() ?: 0L
                    val studentName = (studentSnap.getString("displayName") ?: "தமிழ் மாணவர்").take(80)
                    val schoolName = (studentSnap.getString("schoolName") ?: "அரசு பள்ளி").take(120)
                    val gradeLevel = (studentSnap.getString("gradeLevel") ?: "அனைத்து வயது").take(40)
                    val (normDistrict, normInstType) = normalizeDistrictAndInstitutionType(
                        district = studentSnap.getString("district"),
                        institutionType = studentSnap.getString("institutionType"),
                        schoolName = schoolName
                    )
                    val prevDailyDate = studentSnap.getString("dailyPointsDate")
                    val prevDailyEarned = (studentSnap.get("dailyPointsEarned") as? Number)?.toLong() ?: 0L
                    val effectiveDailyToday = if (prevDailyDate == todayKey) prevDailyEarned.coerceAtLeast(0L) else 0L
                    if (finalPoints > 0L && effectiveDailyToday + finalPoints > PointSecurityPolicy.DAILY_POINTS_HARD_CAP) {
                        throw DailyPointsCapExceededException(
                            dailyEarned = effectiveDailyToday,
                            attemptedDelta = finalPoints,
                            studentName = studentName,
                            schoolName = schoolName,
                            district = normDistrict,
                            currentPoints = currentPoints
                        )
                    }

                    val newBalance = (currentPoints + finalPoints).coerceAtMost(1_000_000L)
                    val attemptDuration = ((attemptSnap.get("durationMillis") as? Number)?.toLong() ?: 60_000L)
                        .coerceIn(1_000L, DailyExamRules.TIME_LIMIT_MILLIS)

                    tx.update(
                        attemptRef,
                        mapOf<String, Any>(
                            "rank" to finalRank.toLong(),
                            "pointsEarned" to finalPoints,
                            "pointsAllocated" to true
                        )
                    )

                    if (subSnap.exists()) {
                        tx.update(
                            submissionRef,
                            mapOf<String, Any>(
                                "rank" to finalRank.toLong(),
                                "pointsEarned" to finalPoints,
                                "pointsAllocated" to true
                            )
                        )
                    }

                    if (finalPoints > 0L) {
                        tx.update(
                            studentRef,
                            mapOf<String, Any>(
                                "rewardPoints" to newBalance,
                                "dailyPointsDate" to todayKey,
                                "dailyPointsEarned" to (effectiveDailyToday + finalPoints),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        tx.set(
                            ledgerRef,
                            PointLedgerFactory.buildPayload(
                                entryId = ledgerId,
                                uid = uid,
                                dateKey = todayKey,
                                source = PointLedgerSource.DAILY_EXAM_RESULT,
                                delta = finalPoints,
                                balanceBefore = currentPoints,
                                balanceAfter = newBalance,
                                referenceId = dateKey,
                                note = "Daily Exam Rank #$finalRank settlement"
                            )
                        )
                    }

                if (monthlySnap.exists()) {
                    val prevMonthlyScore = (monthlySnap.get("monthlyScore") as? Number)?.toLong() ?: 0L
                    val prevPlayed = (monthlySnap.get("tournamentsPlayed") as? Number)?.toLong() ?: 1L
                    val prevDur = (monthlySnap.get("totalDurationMillis") as? Number)?.toLong() ?: attemptDuration
                    tx.update(
                        monthlyRef,
                        hashMapOf<String, Any?>(
                            "studentName" to studentName,
                            "schoolName" to schoolName,
                            "district" to normDistrict,
                            "institutionType" to normInstType,
                            "gradeLevel" to gradeLevel,
                            "monthlyScore" to (prevMonthlyScore + finalPoints),
                            "tournamentsPlayed" to prevPlayed,
                            "totalDurationMillis" to prevDur,
                            "lastSubmittedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val createMonthly = hashMapOf<String, Any>(
                        "uid" to uid,
                        "monthKey" to monthKey,
                        "studentName" to studentName,
                        "schoolName" to schoolName,
                        "gradeLevel" to gradeLevel,
                        "monthlyScore" to finalPoints,
                        "tournamentsPlayed" to 1L,
                        "totalDurationMillis" to attemptDuration,
                        "visibility" to "public_leaderboard",
                        "lastSubmittedAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (normDistrict != null) createMonthly["district"] = normDistrict
                    if (normInstType != null) createMonthly["institutionType"] = normInstType
                    tx.set(monthlyRef, createMonthly)
                }

                    TournamentResultSettlementOutcome(
                        dateKey = dateKey,
                        finalRank = finalRank,
                        pointsAllocated = finalPoints,
                        passed = passed,
                        newBalance = newBalance
                    )
                }.await()
            } catch (cap: DailyPointsCapExceededException) {
                appContext?.let { ctx ->
                    SecurityAlertRepository(ctx).logStudentSecurityAlert(
                        uid = uid,
                        studentName = cap.studentName,
                        schoolName = cap.schoolName,
                        district = cap.district,
                        alertType = SecurityAlertType.DAILY_POINTS_CAP_EXCEEDED,
                        severity = SecurityAlertSeverity.HIGH,
                        summary = "Blocked +${cap.attemptedDelta} daily result pts: already earned ${cap.dailyEarned}/500 pts today",
                        details = "Daily exam ($dateKey) Rank #$finalRank settlement exceeded 500 pts/day hard limit.",
                        dailyPointsSnapshot = cap.dailyEarned + cap.attemptedDelta,
                        totalPointsSnapshot = cap.currentPoints,
                        dateKey = todayKey
                    )
                }
                return Result.failure(cap)
            }

            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, currentPath)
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

            val (savedPhone, savedAddress) = db.runTransaction { tx ->
                // All reads MUST execute before any writes in a Firestore transaction
                val studentSnap = tx.get(studentRef)
                val rawPhone = studentSnap.getString("phoneNumber")
                val rawAddress = studentSnap.getString("address")
                if (!StudentContactPolicy.isValidPhoneNumber(rawPhone) ||
                    !StudentContactPolicy.isValidAddress(rawAddress)
                ) {
                    throw IllegalStateException(
                        "பரிசு பெற கைபேசி எண் மற்றும் முழு முகவரி கட்டாயம் தேவை. சுயவிவரத்தைத் திருத்தி சேமிக்கவும்."
                    )
                }
                val cleanPhone = StudentContactPolicy.normalizePhoneNumber(rawPhone)!!
                val cleanAddress = StudentContactPolicy.normalizeAddress(rawAddress)!!

                if (!isFreeTopRankCert) {
                    val isPhoneVerified = studentSnap.getBoolean("phoneVerified") == true
                    val storedPhoneHash = studentSnap.getString("phoneHash")
                    val expectedHash = StudentContactPolicy.computePhoneHash(cleanPhone)
                    if (!isPhoneVerified || storedPhoneHash.isNullOrBlank() || storedPhoneHash != expectedHash) {
                        throw IllegalStateException(
                            "பரிசு பெற முதலில் உங்கள் கைபேசி எண்ணை SMS OTP மூலம் சரிபார்க்க வேண்டும்."
                        )
                    }
                    val registrySnap = tx.get(db.collection("phone_registry").document(storedPhoneHash))
                    if (!registrySnap.exists() ||
                        registrySnap.getString("uid") != uid ||
                        registrySnap.getBoolean("verified") != true
                    ) {
                        throw IllegalStateException(
                            "இந்த கைபேசி எண் வேறொரு கணக்குடன் இணைக்கப்பட்டுள்ளது அல்லது OTP சரிபார்ப்பு முழுமையடையவில்லை."
                        )
                    }
                }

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
                    val ledgerId = PointLedgerFactory.newEntryId("rew")
                    val ledgerRef = studentRef.collection("point_ledger").document(ledgerId)
                    tx.update(
                        studentRef,
                        mapOf<String, Any>(
                            "rewardPoints" to (currentPoints - item.pointsCost),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        ledgerRef,
                        PointLedgerFactory.buildPayload(
                            entryId = ledgerId,
                            uid = uid,
                            dateKey = LeagueTimeUtils.todayDateKey(),
                            source = PointLedgerSource.REWARD_REDEEM,
                            delta = -item.pointsCost,
                            balanceBefore = currentPoints,
                            balanceAfter = currentPoints - item.pointsCost,
                            referenceId = claimId,
                            note = "Reward redeemed: ${item.title}".take(200)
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
                        "phoneNumber" to cleanPhone,
                        "deliveryAddress" to cleanAddress,
                        "claimCode" to claimCode,
                        "status" to status,
                        "monthKey" to monthKey,
                        "claimedAt" to FieldValue.serverTimestamp()
                    )
                )
                cleanPhone to cleanAddress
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
                    phoneNumber = savedPhone,
                    deliveryAddress = savedAddress,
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

            val (savedPhone, savedAddress) = db.runTransaction { tx ->
                // All reads MUST execute before any writes in a Firestore transaction
                val studentSnap = tx.get(studentRef)
                val rawPhone = studentSnap.getString("phoneNumber")
                val rawAddress = studentSnap.getString("address")
                if (!StudentContactPolicy.isValidPhoneNumber(rawPhone) ||
                    !StudentContactPolicy.isValidAddress(rawAddress)
                ) {
                    throw IllegalStateException(
                        "பணப் பரிசு பெற கைபேசி எண் மற்றும் முழு முகவரி கட்டாயம் தேவை. சுயவிவரத்தைத் திருத்தி சேமிக்கவும்."
                    )
                }
                val cleanPhone = StudentContactPolicy.normalizePhoneNumber(rawPhone)!!
                val cleanAddress = StudentContactPolicy.normalizeAddress(rawAddress)!!

                val isPhoneVerified = studentSnap.getBoolean("phoneVerified") == true
                val storedPhoneHash = studentSnap.getString("phoneHash")
                val expectedHash = StudentContactPolicy.computePhoneHash(cleanPhone)
                if (!isPhoneVerified || storedPhoneHash.isNullOrBlank() || storedPhoneHash != expectedHash) {
                    throw IllegalStateException(
                        "பணப் பரிசு பெற முதலில் உங்கள் கைபேசி எண்ணை SMS OTP மூலம் சரிபார்க்க வேண்டும்."
                    )
                }
                val registrySnap = tx.get(db.collection("phone_registry").document(storedPhoneHash))
                if (!registrySnap.exists() ||
                    registrySnap.getString("uid") != uid ||
                    registrySnap.getBoolean("verified") != true
                ) {
                    throw IllegalStateException(
                        "இந்த கைபேசி எண் வேறொரு கணக்குடன் இணைக்கப்பட்டுள்ளது அல்லது OTP சரிபார்ப்பு முழுமையடையவில்லை."
                    )
                }

                val currentPoints = (studentSnap.get("rewardPoints") as? Number)?.toLong() ?: 0L
                if (currentPoints < pointsToRedeem) {
                    throw IllegalStateException(
                        "பணப் பரிசு பெற மேலும் ${pointsToRedeem - currentPoints} லீக் புள்ளிகள் தேவை."
                    )
                }

                val cashLedgerId = PointLedgerFactory.newEntryId("cash")
                val cashLedgerRef = studentRef.collection("point_ledger").document(cashLedgerId)
                tx.update(
                    studentRef,
                    mapOf<String, Any>(
                        "rewardPoints" to (currentPoints - pointsToRedeem),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    cashLedgerRef,
                    PointLedgerFactory.buildPayload(
                        entryId = cashLedgerId,
                        uid = uid,
                        dateKey = LeagueTimeUtils.todayDateKey(),
                        source = PointLedgerSource.CASH_PAYOUT,
                        delta = -pointsToRedeem,
                        balanceBefore = currentPoints,
                        balanceAfter = currentPoints - pointsToRedeem,
                        referenceId = claimId,
                        note = "UPI payout request ($formattedRupees) to $trimmedUpi".take(200)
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
                        "phoneNumber" to cleanPhone,
                        "deliveryAddress" to cleanAddress,
                        "claimCode" to claimCode,
                        "status" to "confirmed",
                        "monthKey" to monthKey,
                        "claimedAt" to FieldValue.serverTimestamp()
                    )
                )
                cleanPhone to cleanAddress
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
                    phoneNumber = savedPhone,
                    deliveryAddress = savedAddress,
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
                ?.takeIf { it.length >= 2 } ?: "Vinaval மாணவர்"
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

            val todayKey = LeagueTimeUtils.todayDateKey()
            val studentRef = db.collection("students").document(uid)
            val referralRef = db.collection("referrals").document(referredUid)
            val ledgerId = PointLedgerFactory.newEntryId("ref")
            val ledgerRef = studentRef.collection("point_ledger").document(ledgerId)
            docPath = referralRef.path

            val newBalance = try {
                db.runTransaction { tx ->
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

                    val studentName = studentSnap.getString("displayName") ?: "Student"
                    val schoolName = studentSnap.getString("schoolName")
                    val district = studentSnap.getString("district")
                    val prevDailyDate = studentSnap.getString("dailyPointsDate")
                    val prevDailyEarned = (studentSnap.get("dailyPointsEarned") as? Number)?.toLong() ?: 0L
                    val effectiveDailyToday = if (prevDailyDate == todayKey) prevDailyEarned.coerceAtLeast(0L) else 0L
                    if (effectiveDailyToday + ReferralPolicy.BONUS_POINTS > PointSecurityPolicy.DAILY_POINTS_HARD_CAP) {
                        throw DailyPointsCapExceededException(
                            dailyEarned = effectiveDailyToday,
                            attemptedDelta = ReferralPolicy.BONUS_POINTS,
                            studentName = studentName,
                            schoolName = schoolName,
                            district = district,
                            currentPoints = currentPts
                        )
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
                            "dailyPointsDate" to todayKey,
                            "dailyPointsEarned" to (effectiveDailyToday + ReferralPolicy.BONUS_POINTS),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        ledgerRef,
                        PointLedgerFactory.buildPayload(
                            entryId = ledgerId,
                            uid = uid,
                            dateKey = todayKey,
                            source = PointLedgerSource.REFERRAL_BONUS,
                            delta = ReferralPolicy.BONUS_POINTS,
                            balanceBefore = currentPts,
                            balanceAfter = updatedPts,
                            referenceId = referredUid,
                            note = "Qualified referral bonus (+${ReferralPolicy.BONUS_POINTS} pts)"
                        )
                    )
                    updatedPts
                }.await()
            } catch (cap: DailyPointsCapExceededException) {
                appContext?.let { ctx ->
                    SecurityAlertRepository(ctx).logStudentSecurityAlert(
                        uid = uid,
                        studentName = cap.studentName,
                        schoolName = cap.schoolName,
                        district = cap.district,
                        alertType = SecurityAlertType.DAILY_POINTS_CAP_EXCEEDED,
                        severity = SecurityAlertSeverity.HIGH,
                        summary = "Blocked +${cap.attemptedDelta} referral pts: already earned ${cap.dailyEarned}/500 pts today",
                        details = "Referral credit for friend $referredUid exceeded the 500 pts/day hard limit.",
                        dailyPointsSnapshot = cap.dailyEarned + cap.attemptedDelta,
                        totalPointsSnapshot = cap.currentPoints,
                        dateKey = todayKey
                    )
                }
                return Result.failure(cap)
            }

            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Real-time stream of the student's most recent daily streak bonus check-in receipts
     * (`students/{uid}/streak_checkins/{YYYY-MM-DD}`), ordered newest-first.
     */
    fun observeRecentStreakCheckIns(uid: String, limit: Long = 14L): Flow<List<StreakCheckIn>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "students/$uid/streak_checkins"
        emitAll(
            db.collection("students").document(uid)
                .collection("streak_checkins")
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .limit(limit.coerceIn(1L, 30L))
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StreakCheckIn::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                }
        )
    }

    /**
     * Atomically records today's IST daily streak check-in (`students/{uid}/streak_checkins/{dateKey}`)
     * and credits the escalating daily streak bonus + any milestone bonus to `students/{uid}` (Action L).
     * Idempotent: returns [StreakBonusClaimResult.AlreadyClaimed] if today's bonus was already credited.
     */
    suspend fun claimDailyStreakBonus(
        uid: String,
        sourceType: String
    ): Result<StreakBonusClaimResult> {
        val safeSource = when (sourceType) {
            StreakSourceType.DAILY_EXAM,
            StreakSourceType.PAID_TOURNAMENT,
            StreakSourceType.PRACTICE_TEST -> sourceType
            else -> StreakSourceType.PRACTICE_TEST
        }
        val todayDateKey = LeagueTimeUtils.todayDateKey()
        val yesterdayDateKey = LeagueTimeUtils.yesterdayDateKey()
        var docPath = "students/$uid/streak_checkins/$todayDateKey"
        return try {
            val signedInUid = requireUserId()
            require(signedInUid == uid) { "உங்கள் கணக்கிற்கு மட்டுமே தொடர் போனஸ் பெற முடியும்." }

            val studentRef = db.collection("students").document(uid)
            val checkInRef = studentRef.collection("streak_checkins").document(todayDateKey)
            val streakConfigRef = db.collection("app_config").document("streak_settings")
            docPath = checkInRef.path

            val streakLedgerId = PointLedgerFactory.newEntryId("strk")
            val streakLedgerRef = studentRef.collection("point_ledger").document(streakLedgerId)

            val outcome = try {
                db.runTransaction { tx ->
                    // All reads before writes
                    val studentSnap = tx.get(studentRef)
                    val checkInSnap = tx.get(checkInRef)
                    val streakConfigSnap = tx.get(streakConfigRef)

                    if (!studentSnap.exists()) {
                        throw IllegalStateException("மாணவர் சுயவிவரம் காணப்படவில்லை.")
                    }
                    val banned = studentSnap.getBoolean("banned") == true
                    if (banned) {
                        throw IllegalStateException("தடை செய்யப்பட்ட கணக்கிற்கு தொடர் போனஸ் வழங்க முடியாது.")
                    }

                    val existingLastStreakDate = studentSnap.getString("lastStreakDate")
                    if (checkInSnap.exists() || existingLastStreakDate == todayDateKey) {
                        return@runTransaction StreakBonusClaimResult.AlreadyClaimed
                    }

                    val liveStreakSettings = if (streakConfigSnap.exists()) {
                        streakConfigSnap.toObject(
                            StreakSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.normalized() ?: StreakSettings()
                    } else {
                        StreakSettings()
                    }

                    val student = studentSnap.toObject(
                        StudentProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: StudentProfile(uid = uid)

                    val nextStreakDay = DailyStreakRules.computeNextStreakDay(
                        student = student,
                        todayDateKey = todayDateKey,
                        yesterdayDateKey = yesterdayDateKey
                    ).coerceIn(1L, 3650L)

                    val dailyBonus = DailyStreakRules.dailyBonusForStreakDay(nextStreakDay, liveStreakSettings)
                    val milestoneBonus = DailyStreakRules.milestoneBonusForStreakDay(nextStreakDay, liveStreakSettings)
                    val totalBonus = dailyBonus + milestoneBonus

                    val currentPoints = (studentSnap.get("rewardPoints") as? Number)?.toLong() ?: 0L
                    val prevDailyDate = studentSnap.getString("dailyPointsDate")
                    val prevDailyEarned = (studentSnap.get("dailyPointsEarned") as? Number)?.toLong() ?: 0L
                    val effectiveDailyToday = if (prevDailyDate == todayDateKey) prevDailyEarned.coerceAtLeast(0L) else 0L
                    if (totalBonus > 0L && effectiveDailyToday + totalBonus > PointSecurityPolicy.DAILY_POINTS_HARD_CAP) {
                        throw DailyPointsCapExceededException(
                            dailyEarned = effectiveDailyToday,
                            attemptedDelta = totalBonus,
                            studentName = student.displayName.ifBlank { "Student" },
                            schoolName = student.schoolName,
                            district = student.district,
                            currentPoints = currentPoints
                        )
                    }

                    val currentBestStreak = (studentSnap.get("bestStreak") as? Number)?.toLong() ?: 0L
                    val currentEarned = (studentSnap.get("streakBonusPointsEarned") as? Number)?.toLong() ?: 0L
                    val newBestStreak = maxOf(currentBestStreak, nextStreakDay)
                    val newPoints = (currentPoints + totalBonus).coerceAtMost(1_000_000L)
                    val newEarned = (currentEarned + totalBonus).coerceAtMost(1_000_000L)

                    val rawRecent = (studentSnap.get("recentStreakDates") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.filter { it.isNotBlank() }
                        .orEmpty()
                    val updatedRecentDates = (rawRecent + todayDateKey)
                        .distinct()
                        .sorted()
                        .takeLast(DailyStreakRules.MAX_RECENT_DATES_STORED)

                    tx.set(
                        checkInRef,
                        mapOf<String, Any>(
                            "uid" to uid,
                            "dateKey" to todayDateKey,
                            "streakDay" to nextStreakDay,
                            "dailyBonus" to dailyBonus,
                            "milestoneBonus" to milestoneBonus,
                            "totalBonus" to totalBonus,
                            "sourceType" to safeSource,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )

                    val streakUpdate = hashMapOf<String, Any>(
                        "rewardPoints" to newPoints,
                        "currentStreak" to nextStreakDay,
                        "bestStreak" to newBestStreak,
                        "lastStreakDate" to todayDateKey,
                        "streakBonusPointsEarned" to newEarned,
                        "recentStreakDates" to updatedRecentDates,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (totalBonus > 0L) {
                        streakUpdate["dailyPointsDate"] = todayDateKey
                        streakUpdate["dailyPointsEarned"] = effectiveDailyToday + totalBonus
                        tx.set(
                            streakLedgerRef,
                            PointLedgerFactory.buildPayload(
                                entryId = streakLedgerId,
                                uid = uid,
                                dateKey = todayDateKey,
                                source = PointLedgerSource.DAILY_STREAK,
                                delta = totalBonus,
                                balanceBefore = currentPoints,
                                balanceAfter = newPoints,
                                referenceId = todayDateKey,
                                note = "Day $nextStreakDay streak bonus (+$dailyBonus daily, +$milestoneBonus milestone)"
                            )
                        )
                    }
                    tx.update(studentRef, streakUpdate)

                    StreakBonusClaimResult.Awarded(
                        dateKey = todayDateKey,
                        streakDay = nextStreakDay,
                        dailyBonus = dailyBonus,
                        milestoneBonus = milestoneBonus,
                        totalBonus = totalBonus,
                        bestStreak = newBestStreak,
                        sourceType = safeSource
                    )
                }.await()
            } catch (cap: DailyPointsCapExceededException) {
                appContext?.let { ctx ->
                    SecurityAlertRepository(ctx).logStudentSecurityAlert(
                        uid = uid,
                        studentName = cap.studentName,
                        schoolName = cap.schoolName,
                        district = cap.district,
                        alertType = SecurityAlertType.DAILY_POINTS_CAP_EXCEEDED,
                        severity = SecurityAlertSeverity.HIGH,
                        summary = "Blocked +${cap.attemptedDelta} streak pts: already earned ${cap.dailyEarned}/500 pts today",
                        details = "Daily streak bonus exceeded the 500 pts/day hard limit.",
                        dailyPointsSnapshot = cap.dailyEarned + cap.attemptedDelta,
                        totalPointsSnapshot = cap.currentPoints,
                        dateKey = todayDateKey
                    )
                }
                return Result.failure(cap)
            }

            Result.success(outcome)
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

    companion object {
        private const val REMOTE_BANK_CACHE_TTL_MS = 10L * 60L * 1000L
    }
}
