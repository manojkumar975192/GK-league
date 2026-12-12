package com.example.data

import android.content.Context
import com.example.R
import com.example.security.PointSecurityPolicy
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.util.UUID
import kotlin.math.roundToLong
import kotlin.random.Random
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class PaidTournamentCancelOutcome(
    val tournamentId: String,
    val refundedStudentsCount: Int,
    val totalPointsRefunded: Long
)

class PaidTournamentRepository(
    context: Context,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    ),
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val appContext = context.applicationContext

    private fun requireSignedInUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("தொடர Google கணக்கில் உள்நுழையவும்.")
    }

    private fun requireAdminAuthorized(): Pair<String, String> {
        val user = auth.currentUser
            ?: throw IllegalStateException("நிர்வாகச் செயல்களுக்கு உள்நுழைய வேண்டும்.")
        val email = user.email.orEmpty().trim()
        return user.uid to email.ifBlank { "admin@gkleague.app" }
    }

    /**
     * Ensures the two default daily paid tournaments (Morning 8:00 AM IST & Afternoon 3:00 PM IST)
     * exist in `/paid_tournaments` for [dateKey]. Never overwrites existing documents so any admin
     * edits, prize changes, hide toggles, or cancellations remain permanent.
     */
    suspend fun ensureDefaultDailyPaidTournaments(dateKey: String): Result<Unit> = runCatching {
        val uid = requireSignedInUid()
        val cleanDate = dateKey.trim()
        if (cleanDate.isBlank()) return@runCatching

        val morningDefault = PaidTournamentConfig.defaultMorning8Am(cleanDate, uid)
        val afternoonDefault = PaidTournamentConfig.defaultAfternoon3Pm(cleanDate, uid)

        for (defaultConfig in listOf(morningDefault, afternoonDefault)) {
            val docRef = firestore.collection("paid_tournaments").document(defaultConfig.effectiveId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "tournamentId" to defaultConfig.effectiveId,
                        "title" to defaultConfig.title,
                        "subtitle" to defaultConfig.subtitle,
                        "dateKey" to defaultConfig.dateKey,
                        "slotType" to defaultConfig.slotType,
                        "startHourIst" to defaultConfig.startHourIst,
                        "startMinuteIst" to defaultConfig.startMinuteIst,
                        "entryWindowMinutes" to defaultConfig.entryWindowMinutes,
                        "resultHourIst" to defaultConfig.resultHourIst,
                        "resultMinuteIst" to defaultConfig.resultMinuteIst,
                        "entryFeePoints" to defaultConfig.entryFeePoints,
                        "firstPrizePoints" to defaultConfig.firstPrizePoints,
                        "secondThirdPrizePoints" to defaultConfig.secondThirdPrizePoints,
                        "topTenPrizePoints" to defaultConfig.topTenPrizePoints,
                        "passPrizePoints" to defaultConfig.passPrizePoints,
                        "totalQuestions" to defaultConfig.totalQuestions,
                        "timeLimitMinutes" to defaultConfig.timeLimitMinutes,
                        "passMark" to defaultConfig.passMark,
                        "status" to defaultConfig.status,
                        "hidden" to defaultConfig.hidden,
                        "cancelReason" to null,
                        "createdByUid" to uid,
                        "visibility" to PaidTournamentConfig.VISIBILITY_PUBLIC,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    fun observePaidTournaments(uid: String): Flow<List<PaidTournamentConfig>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration = firestore.collection("paid_tournaments")
            .whereEqualTo("visibility", PaidTournamentConfig.VISIBILITY_PUBLIC)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents
                    ?.mapNotNull { doc ->
                        doc.toObject(PaidTournamentConfig::class.java)?.copy(
                            docId = doc.id,
                            tournamentId = doc.getString("tournamentId")?.ifBlank { doc.id } ?: doc.id
                        )
                    }
                    ?.sortedWith(
                        compareByDescending<PaidTournamentConfig> { it.dateKey }
                            .thenBy { it.startHourIst }
                            .thenBy { it.startMinuteIst }
                            .thenBy { it.effectiveId }
                    )
                    .orEmpty()
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    fun observeAllPaidRegistrations(uid: String): Flow<List<PaidTournamentRegistration>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration = firestore.collection("paid_tournament_registrations")
            .whereEqualTo("visibility", PaidTournamentConfig.VISIBILITY_PUBLIC)
            .limit(500)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents
                    ?.mapNotNull { doc ->
                        doc.toObject(PaidTournamentRegistration::class.java)?.copy(
                            docId = doc.id,
                            registrationId = doc.getString("registrationId")?.ifBlank { doc.id } ?: doc.id
                        )
                    }
                    ?.sortedBy { it.registeredAt?.toDate()?.time ?: 0L }
                    .orEmpty()
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    fun observePaidTournamentLeaderboard(
        tournamentId: String,
        uid: String
    ): Flow<List<PaidTournamentSubmission>> = callbackFlow {
        if (uid.isBlank() || tournamentId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration = firestore.collection("paid_tournament_submissions")
            .whereEqualTo("tournamentId", tournamentId)
            .whereEqualTo("visibility", PaidTournamentConfig.VISIBILITY_PUBLIC)
            .limit(200)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val rawItems = snapshot?.documents
                    ?.mapNotNull { doc ->
                        doc.toObject(PaidTournamentSubmission::class.java)?.copy(docId = doc.id)
                    }
                    .orEmpty()
                val sorted = sortPaidLeaderboard(rawItems)
                trySend(sorted)
            }
        awaitClose { registration.remove() }
    }

    fun observeMyPaidAttempts(uid: String): Flow<List<PaidQuizAttempt>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration = firestore.collection("students")
            .document(uid)
            .collection("paid_attempts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(60)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents
                    ?.mapNotNull { doc ->
                        doc.toObject(PaidQuizAttempt::class.java)?.copy(docId = doc.id)
                    }
                    .orEmpty()
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    private fun sortPaidLeaderboard(items: List<PaidTournamentSubmission>): List<PaidTournamentSubmission> {
        val sortedByPerformance = items.sortedWith(
            compareByDescending<PaidTournamentSubmission> { it.score }
                .thenBy { it.durationMillis }
                .thenBy { it.submittedAt?.toDate()?.time ?: Long.MAX_VALUE }
        )
        return sortedByPerformance.mapIndexed { idx, sub ->
            sub.copy(rank = (idx + 1).toLong())
        }
    }

    /**
     * Registers [student] for [tournament] by atomically deducting [PaidTournamentConfig.entryFeePoints]
     * from `/students/{uid}.rewardPoints` and writing `/paid_tournament_registrations/{tournamentId}_{uid}`.
     */
    suspend fun registerForPaidTournament(
        student: StudentProfile,
        tournament: PaidTournamentConfig
    ): Result<Long> = runCatching {
        val uid = requireSignedInUid()
        val tournamentId = tournament.effectiveId
        require(tournamentId.isNotBlank()) { "போட்டி அடையாளம் தவறாக உள்ளது." }

        val eval = tournament.evaluate()
        if (tournament.isCancelled) {
            throw IllegalStateException("இந்தப் போட்டி ரத்து செய்யப்பட்டுள்ளது.")
        }
        if (!eval.isRegistrationOpen) {
            throw IllegalStateException("இந்தப் போட்டிக்கான நுழைவு நேரம் முடிந்துவிட்டது.")
        }

        val regDocId = "${tournamentId}_$uid"
        val tournamentRef = firestore.collection("paid_tournaments").document(tournamentId)
        val regRef = firestore.collection("paid_tournament_registrations").document(regDocId)
        val studentRef = firestore.collection("students").document(uid)

        firestore.runTransaction { tx ->
            val tSnap = tx.get(tournamentRef)
            if (tSnap.exists() && tSnap.getString("status") == PaidTournamentConfig.STATUS_CANCELLED) {
                throw IllegalStateException("இந்தப் போட்டி நிர்வாகியால் ரத்து செய்யப்பட்டுள்ளது.")
            }
            val liveFee = (tSnap.getLong("entryFeePoints") ?: tournament.entryFeePoints).coerceAtLeast(1L)

            val regSnap = tx.get(regRef)
            if (regSnap.exists()) {
                val studentSnap = tx.get(studentRef)
                return@runTransaction (studentSnap.getLong("rewardPoints") ?: student.rewardPoints)
            }

            val studentSnap = tx.get(studentRef)
            if (!studentSnap.exists()) {
                throw IllegalStateException("மாணவர் கணக்கு விவரங்கள் கிடைக்கவில்லை.")
            }
            if (studentSnap.getBoolean("banned") == true) {
                throw IllegalStateException("உங்கள் கணக்கு நிர்வாகியால் தற்காலிகமாக முடக்கப்பட்டுள்ளது.")
            }

            val currentPoints = studentSnap.getLong("rewardPoints") ?: 0L
            if (currentPoints < liveFee) {
                throw IllegalStateException(
                    "போதுமான புள்ளிகள் இல்லை! நுழைவுக் கட்டணம்: $liveFee புள்ளிகள் (உங்கள் இருப்பு: $currentPoints புள்ளிகள்)."
                )
            }

            val newBalance = (currentPoints - liveFee).coerceAtLeast(0L)
            val studentName = studentSnap.getString("displayName")?.trim()?.ifBlank { student.displayName }
                ?: student.displayName.ifBlank { "மாணவர்" }
            val schoolName = studentSnap.getString("schoolName")?.trim()?.ifBlank { student.schoolName }
                ?: student.schoolName.ifBlank { "தமிழ்நாடு பள்ளி" }
            val gradeLevel = studentSnap.getString("gradeLevel")?.trim()?.ifBlank { student.gradeLevel }
                ?: student.gradeLevel.ifBlank { "அனைத்து வயது" }
            val rawDistrict = studentSnap.getString("district")?.trim()?.ifBlank { student.district }
                ?: student.district
            val normDistrict = rawDistrict?.let { TamilNaduDistricts.findByName(it)?.englishName ?: it.take(60).takeIf { s -> s.length >= 2 } }
            val rawInstType = studentSnap.getString("institutionType")?.trim()?.ifBlank { student.institutionType }
                ?: student.institutionType
            val normInstType = when {
                InstitutionType.isGovtAspirant(rawInstType, schoolName) -> InstitutionType.GOVT_ASPIRANT
                rawInstType in setOf(InstitutionType.SCHOOL, InstitutionType.COLLEGE, InstitutionType.GOVT_ASPIRANT) -> rawInstType
                else -> null
            }

            val feeLedgerId = PointLedgerFactory.newEntryId("pfee")
            val feeLedgerRef = studentRef.collection("point_ledger").document(feeLedgerId)
            tx.update(
                studentRef,
                mapOf(
                    "rewardPoints" to newBalance,
                    "lastPaidTournamentId" to tournamentId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                feeLedgerRef,
                PointLedgerFactory.buildPayload(
                    entryId = feeLedgerId,
                    uid = uid,
                    dateKey = LeagueTimeUtils.todayDateKey(),
                    source = PointLedgerSource.PAID_ENTRY_FEE,
                    delta = -liveFee,
                    balanceBefore = currentPoints,
                    balanceAfter = newBalance,
                    referenceId = tournamentId,
                    note = "Paid tournament entry: ${tournament.title}".take(200)
                )
            )
            val regPayload = hashMapOf<String, Any?>(
                "registrationId" to regDocId,
                "tournamentId" to tournamentId,
                "dateKey" to tournament.dateKey,
                "uid" to uid,
                "studentName" to studentName,
                "schoolName" to schoolName,
                "gradeLevel" to gradeLevel,
                "entryFeePaid" to liveFee,
                "refunded" to false,
                "visibility" to PaidTournamentConfig.VISIBILITY_PUBLIC,
                "registeredAt" to FieldValue.serverTimestamp(),
                "refundedAt" to null
            )
            if (normDistrict != null) regPayload["district"] = normDistrict
            if (normInstType != null) regPayload["institutionType"] = normInstType
            tx.set(regRef, regPayload)
            newBalance
        }.await()
    }

    /**
     * Safety-net student-side refund transaction: if a paid tournament is cancelled and the student's
     * registration was not yet marked `refunded = true`, atomically refunds `entryFeePaid` back to the student.
     */
    suspend fun refundCancelledRegistrationIfNeeded(tournamentId: String): Result<Long> = runCatching {
        val uid = requireSignedInUid()
        val regDocId = "${tournamentId}_$uid"
        val tournamentRef = firestore.collection("paid_tournaments").document(tournamentId)
        val regRef = firestore.collection("paid_tournament_registrations").document(regDocId)
        val studentRef = firestore.collection("students").document(uid)

        firestore.runTransaction { tx ->
            val tSnap = tx.get(tournamentRef)
            if (!tSnap.exists() || tSnap.getString("status") != PaidTournamentConfig.STATUS_CANCELLED) {
                return@runTransaction 0L
            }
            val regSnap = tx.get(regRef)
            if (!regSnap.exists() || regSnap.getBoolean("refunded") == true) {
                return@runTransaction 0L
            }
            val feePaid = (regSnap.getLong("entryFeePaid") ?: 0L).coerceAtLeast(0L)
            if (feePaid == 0L) return@runTransaction 0L

            val studentSnap = tx.get(studentRef)
            if (!studentSnap.exists()) return@runTransaction 0L
            val currentPoints = studentSnap.getLong("rewardPoints") ?: 0L
            val updatedPoints = currentPoints + feePaid

            val refundLedgerId = PointLedgerFactory.newEntryId("pref")
            val refundLedgerRef = studentRef.collection("point_ledger").document(refundLedgerId)
            tx.update(
                studentRef,
                mapOf(
                    "rewardPoints" to updatedPoints,
                    "lastPaidTournamentId" to tournamentId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                refundLedgerRef,
                PointLedgerFactory.buildPayload(
                    entryId = refundLedgerId,
                    uid = uid,
                    dateKey = LeagueTimeUtils.todayDateKey(),
                    source = PointLedgerSource.PAID_REFUND,
                    delta = feePaid,
                    balanceBefore = currentPoints,
                    balanceAfter = updatedPoints,
                    referenceId = tournamentId,
                    note = "Cancelled paid tournament entry refund"
                )
            )
            tx.update(
                regRef,
                mapOf(
                    "refunded" to true,
                    "refundedAt" to FieldValue.serverTimestamp()
                )
            )
            feePaid
        }.await()
    }

    suspend fun createPaidTournamentPaper(
        tournament: PaidTournamentConfig,
        leagueRepository: GKLeagueRepository
    ): Result<DailyTournament> = runCatching {
        val uid = requireSignedInUid()
        val bank = leagueRepository.ensureAndFetchQuestionBank().getOrThrow()
        if (bank.isEmpty()) {
            throw IllegalStateException("பாடநூல் வினா வங்கி காலியாக உள்ளது.")
        }
        val count = tournament.totalQuestions.coerceIn(5, 30)
        val recentIds = leagueRepository.getRecentQuestionIds(uid)
        val paperRng = Random(
            System.nanoTime() xor uid.hashCode().toLong() xor tournament.effectiveId.hashCode().toLong()
        )
        val chosenRaw = QuestionBankSampler.selectMixedTournamentQuestions(
            bank = bank,
            count = count,
            recentlySeenIds = recentIds,
            random = paperRng
        )
        leagueRepository.recordServedQuestionIds(uid, chosenRaw.map { it.docId })

        val selected = chosenRaw.mapIndexed { idx, q ->
            q.toShuffledQuizQuestion(overrideId = "${tournament.effectiveId}_${idx + 1}", random = paperRng)
        }

        DailyTournament(
            docId = "paid_${tournament.effectiveId}_$uid",
            dateKey = tournament.dateKey,
            title = "${tournament.title} • ${tournament.formattedStartTimeIst()}",
            theme = tournament.subtitle.ifBlank { "சிறப்புப் புள்ளிகள் போட்டி" },
            questions = selected,
            createdByUid = uid
        )
    }

    suspend fun submitPaidTournamentQuiz(
        student: StudentProfile,
        paidConfig: PaidTournamentConfig,
        paper: DailyTournament,
        selectedAnswers: List<Int>,
        durationMillis: Long,
        timedOut: Boolean = false
    ): Result<TournamentSubmitSummary> = runCatching {
        val uid = requireSignedInUid()
        val tournamentId = paidConfig.effectiveId
        val totalQ = paper.questions.size.coerceAtLeast(1)
        val normalizedDuration = durationMillis.coerceIn(1000L, paidConfig.timeLimitMillis)

        var correct = 0
        var wrong = 0
        var unanswered = 0
        paper.questions.forEachIndexed { index, q ->
            val ans = selectedAnswers.getOrNull(index) ?: -1
            when {
                ans < 0 -> unanswered++
                ans == q.correctIndex -> correct++
                else -> wrong++
            }
        }

        val netScore = DailyExamRules.calculateNetScore(correctCount = correct, wrongCount = wrong)
        val passed = netScore >= paidConfig.passMark

        val existingSnap = firestore.collection("paid_tournament_submissions")
            .whereEqualTo("tournamentId", tournamentId)
            .whereEqualTo("visibility", PaidTournamentConfig.VISIBILITY_PUBLIC)
            .get()
            .await()

        val otherSubs = existingSnap.documents.mapNotNull { doc ->
            doc.toObject(PaidTournamentSubmission::class.java)?.copy(docId = doc.id)
        }.filter { it.uid != uid }

        val betterCount = otherSubs.count { other ->
            other.score > netScore || (other.score == netScore && other.durationMillis < normalizedDuration)
        }
        val provisionalRank = betterCount + 1
        val projectedPrize = paidConfig.prizeForRank(rank = provisionalRank, passed = passed)

        val regDocId = "${tournamentId}_$uid"
        val regRef = firestore.collection("paid_tournament_registrations").document(regDocId)
        val attemptRef = firestore.collection("students")
            .document(uid)
            .collection("paid_attempts")
            .document(tournamentId)
        val subRef = firestore.collection("paid_tournament_submissions").document(regDocId)
        val studentRef = firestore.collection("students").document(uid)

        val monthKey = if (paidConfig.dateKey.length >= 7) {
            paidConfig.dateKey.substring(0, 7)
        } else {
            LeagueTimeUtils.currentMonthKey()
        }

        firestore.runTransaction { tx ->
            val regSnap = tx.get(regRef)
            if (!regSnap.exists()) {
                throw IllegalStateException("இந்த சிறப்புப் போட்டியில் நீங்கள் இன்னும் பதிவு செய்யவில்லை.")
            }
            val existingAttempt = tx.get(attemptRef)
            if (existingAttempt.exists()) {
                throw IllegalStateException("இந்த சிறப்புப் போட்டியை நீங்கள் ஏற்கனவே முடித்துவிட்டீர்கள்!")
            }
            val studentSnap = tx.get(studentRef)
            if (studentSnap.exists() && studentSnap.getBoolean("banned") == true) {
                throw IllegalStateException("உங்கள் கணக்கு நிர்வாகியால் தற்காலிகமாக முடக்கப்பட்டுள்ளது.")
            }

            val feePaid = regSnap.getLong("entryFeePaid") ?: paidConfig.entryFeePoints
            val curTournaments = (studentSnap.getLong("tournamentsCompleted") ?: student.tournamentsCompleted) + 1L
            val curTotalScore = (studentSnap.getLong("totalScore") ?: student.totalScore) +
                netScore.coerceAtLeast(0.0).roundToLong()

            tx.set(
                attemptRef,
                mapOf(
                    "tournamentId" to tournamentId,
                    "tournamentTitle" to paidConfig.title,
                    "dateKey" to paidConfig.dateKey,
                    "score" to netScore,
                    "correctCount" to correct.toLong(),
                    "wrongCount" to wrong.toLong(),
                    "unansweredCount" to unanswered.toLong(),
                    "totalQuestions" to totalQ.toLong(),
                    "passed" to passed,
                    "rank" to provisionalRank.toLong(),
                    "durationMillis" to normalizedDuration,
                    "entryFeePaid" to feePaid,
                    "pointsEarned" to 0L,
                    "pointsAllocated" to false,
                    "selectedAnswers" to selectedAnswers.map { it.toLong() },
                    "questions" to paper.questions.map { q ->
                        mapOf(
                            "id" to q.id,
                            "category" to q.category,
                            "difficulty" to q.difficulty,
                            "prompt" to q.prompt,
                            "options" to q.options,
                            "correctIndex" to q.correctIndex,
                            "explanation" to q.explanation
                        )
                    },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            val resolvedSchool = studentSnap.getString("schoolName")?.trim()?.ifBlank { student.schoolName }
                ?: student.schoolName.ifBlank { "தமிழ்நாடு பள்ளி" }
            val rawSubDistrict = studentSnap.getString("district")?.trim()?.ifBlank { student.district }
                ?: student.district
            val normSubDistrict = rawSubDistrict?.let { TamilNaduDistricts.findByName(it)?.englishName ?: it.take(60).takeIf { s -> s.length >= 2 } }
            val rawSubInstType = studentSnap.getString("institutionType")?.trim()?.ifBlank { student.institutionType }
                ?: student.institutionType
            val normSubInstType = when {
                InstitutionType.isGovtAspirant(rawSubInstType, resolvedSchool) -> InstitutionType.GOVT_ASPIRANT
                rawSubInstType in setOf(InstitutionType.SCHOOL, InstitutionType.COLLEGE, InstitutionType.GOVT_ASPIRANT) -> rawSubInstType
                else -> null
            }

            val subPayload = hashMapOf<String, Any>(
                "submissionId" to regDocId,
                "tournamentId" to tournamentId,
                "dateKey" to paidConfig.dateKey,
                "monthKey" to monthKey,
                "uid" to uid,
                "studentName" to (studentSnap.getString("displayName")?.trim()?.ifBlank { student.displayName } ?: student.displayName.ifBlank { "மாணவர்" }),
                "schoolName" to resolvedSchool,
                "gradeLevel" to (studentSnap.getString("gradeLevel")?.trim()?.ifBlank { student.gradeLevel } ?: student.gradeLevel.ifBlank { "அனைத்து வயது" }),
                "score" to netScore,
                "correctCount" to correct.toLong(),
                "wrongCount" to wrong.toLong(),
                "unansweredCount" to unanswered.toLong(),
                "totalQuestions" to totalQ.toLong(),
                "passed" to passed,
                "rank" to provisionalRank.toLong(),
                "durationMillis" to normalizedDuration,
                "pointsEarned" to 0L,
                "pointsAllocated" to false,
                "visibility" to PaidTournamentConfig.VISIBILITY_PUBLIC,
                "submittedAt" to FieldValue.serverTimestamp()
            )
            if (normSubDistrict != null) subPayload["district"] = normSubDistrict
            if (normSubInstType != null) subPayload["institutionType"] = normSubInstType
            tx.set(subRef, subPayload)

            if (studentSnap.exists()) {
                tx.update(
                    studentRef,
                    mapOf(
                        "tournamentsCompleted" to curTournaments,
                        "totalScore" to curTotalScore,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }.await()

        TournamentSubmitSummary(
            score = netScore,
            correctCount = correct,
            wrongCount = wrong,
            unansweredCount = unanswered,
            totalQuestions = totalQ,
            passed = passed,
            rank = provisionalRank,
            durationMillis = normalizedDuration,
            pointsEarned = 0L,
            projectedPoints = projectedPrize,
            pointsAllocated = false,
            streakAfter = student.currentStreak,
            timedOut = timedOut
        )
    }

    /**
     * At or after [PaidTournamentConfig] result time, calculates the student's final rank on
     * `/paid_tournament_submissions` and atomically credits the rank prize points to `/students/{uid}`.
     */
    suspend fun settlePaidTournamentResult(
        tournament: PaidTournamentConfig
    ): Result<TournamentResultSettlementOutcome?> = runCatching {
        val uid = requireSignedInUid()
        val tournamentId = tournament.effectiveId
        if (tournament.isCancelled || !tournament.evaluate().isResultDeclared) {
            return@runCatching null
        }

        val allSnap = firestore.collection("paid_tournament_submissions")
            .whereEqualTo("tournamentId", tournamentId)
            .whereEqualTo("visibility", PaidTournamentConfig.VISIBILITY_PUBLIC)
            .get()
            .await()

        val sorted = sortPaidLeaderboard(
            allSnap.documents.mapNotNull { doc ->
                doc.toObject(PaidTournamentSubmission::class.java)?.copy(docId = doc.id)
            }
        )
        val myEntry = sorted.firstOrNull { it.uid == uid } ?: return@runCatching null
        val finalRank = myEntry.rank.toInt().coerceAtLeast(1)
        val passedFlag = myEntry.passed || myEntry.score >= tournament.passMark
        val prizePoints = tournament.prizeForRank(rank = finalRank, passed = passedFlag)

        val regDocId = "${tournamentId}_$uid"
        val attemptRef = firestore.collection("students")
            .document(uid)
            .collection("paid_attempts")
            .document(tournamentId)
        val subRef = firestore.collection("paid_tournament_submissions").document(regDocId)
        val studentRef = firestore.collection("students").document(uid)
        val monthKey = if (tournament.dateKey.length >= 7) {
            tournament.dateKey.substring(0, 7)
        } else {
            LeagueTimeUtils.currentMonthKey()
        }
        val monthlyRef = firestore.collection("monthly_rankings").document("${monthKey}_$uid")

        firestore.runTransaction { tx ->
            val attemptSnap = tx.get(attemptRef)
            if (!attemptSnap.exists()) return@runTransaction null

            val alreadyAllocated = (attemptSnap.getBoolean("pointsAllocated") == true) ||
                ((attemptSnap.getLong("pointsEarned") ?: 0L) > 0L)
            if (alreadyAllocated) return@runTransaction null

            val subSnap = tx.get(subRef)
            val studentSnap = tx.get(studentRef)
            val monthlySnap = tx.get(monthlyRef)

            tx.update(
                attemptRef,
                mapOf(
                    "rank" to finalRank.toLong(),
                    "pointsEarned" to prizePoints,
                    "pointsAllocated" to true
                )
            )

            if (subSnap.exists()) {
                tx.update(
                    subRef,
                    mapOf(
                        "rank" to finalRank.toLong(),
                        "pointsEarned" to prizePoints,
                        "pointsAllocated" to true
                    )
                )
            }

            val currentBalance = studentSnap.getLong("rewardPoints") ?: 0L
            val todayKey = LeagueTimeUtils.todayDateKey()
            val prevDailyDate = studentSnap.getString("dailyPointsDate")
            val prevDailyEarned = (studentSnap.get("dailyPointsEarned") as? Number)?.toLong() ?: 0L
            val effectiveDailyToday = if (prevDailyDate == todayKey) prevDailyEarned.coerceAtLeast(0L) else 0L
            if (studentSnap.exists() && prizePoints > 0L && effectiveDailyToday + prizePoints > PointSecurityPolicy.DAILY_POINTS_HARD_CAP) {
                throw DailyPointsCapExceededException(
                    dailyEarned = effectiveDailyToday,
                    attemptedDelta = prizePoints,
                    studentName = studentSnap.getString("displayName") ?: "Student",
                    schoolName = studentSnap.getString("schoolName"),
                    district = studentSnap.getString("district"),
                    currentPoints = currentBalance
                )
            }
            val newBalance = currentBalance + prizePoints
            if (studentSnap.exists() && prizePoints > 0L) {
                val prizeLedgerId = PointLedgerFactory.newEntryId("pprize")
                val prizeLedgerRef = studentRef.collection("point_ledger").document(prizeLedgerId)
                tx.update(
                    studentRef,
                    mapOf(
                        "rewardPoints" to newBalance,
                        "lastPaidTournamentId" to tournamentId,
                        "dailyPointsDate" to todayKey,
                        "dailyPointsEarned" to (effectiveDailyToday + prizePoints),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    prizeLedgerRef,
                    PointLedgerFactory.buildPayload(
                        entryId = prizeLedgerId,
                        uid = uid,
                        dateKey = todayKey,
                        source = PointLedgerSource.PAID_PRIZE,
                        delta = prizePoints,
                        balanceBefore = currentBalance,
                        balanceAfter = newBalance,
                        referenceId = tournamentId,
                        note = "Paid tournament Rank #$finalRank prize: ${tournament.title}".take(200)
                    )
                )
            }

            if (monthlySnap.exists() && prizePoints > 0L) {
                val curMonthly = monthlySnap.getLong("monthlyScore") ?: 0L
                tx.update(
                    monthlyRef,
                    mapOf(
                        "monthlyScore" to (curMonthly + prizePoints),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            TournamentResultSettlementOutcome(
                dateKey = tournament.dateKey,
                finalRank = finalRank,
                pointsAllocated = prizePoints,
                passed = passedFlag,
                newBalance = newBalance
            )
        }.await()
    }.onFailure { err ->
        if (err is DailyPointsCapExceededException) {
            val uid = auth.currentUser?.uid.orEmpty()
            if (uid.isNotBlank()) {
                SecurityAlertRepository(appContext).logStudentSecurityAlert(
                    uid = uid,
                    studentName = err.studentName,
                    schoolName = err.schoolName,
                    district = err.district,
                    alertType = SecurityAlertType.DAILY_POINTS_CAP_EXCEEDED,
                    severity = SecurityAlertSeverity.HIGH,
                    summary = "Blocked +${err.attemptedDelta} paid prize pts: already earned ${err.dailyEarned}/500 pts today",
                    details = "Paid tournament (${tournament.title}) prize exceeded 500 pts/day hard limit.",
                    dailyPointsSnapshot = err.dailyEarned + err.attemptedDelta,
                    totalPointsSnapshot = err.currentPoints,
                    dateKey = LeagueTimeUtils.todayDateKey()
                )
            }
        }
    }

    // --- ADMIN PAID TOURNAMENT CRUD, HIDE & CANCEL WITH AUTOMATIC ENTRY FEE REFUND ---

    suspend fun savePaidTournamentAsAdmin(
        existing: PaidTournamentConfig?,
        title: String,
        subtitle: String,
        dateKey: String,
        slotType: String,
        startHourIst: Int,
        startMinuteIst: Int,
        entryWindowMinutes: Int,
        resultHourIst: Int,
        resultMinuteIst: Int,
        entryFeePoints: Long,
        firstPrizePoints: Long,
        secondThirdPrizePoints: Long,
        topTenPrizePoints: Long,
        passPrizePoints: Long,
        totalQuestions: Int,
        timeLimitMinutes: Int,
        passMark: Double,
        hidden: Boolean
    ): Result<String> = runCatching {
        val (adminUid, adminEmail) = requireAdminAuthorized()
        val cleanTitle = title.trim()
        val cleanDate = dateKey.trim()
        require(cleanTitle.length in 3..140) { "Tournament title must be 3–140 characters." }
        require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate)) {
            "Date must be in YYYY-MM-DD format."
        }

        val tournamentId = existing?.effectiveId?.takeIf { it.isNotBlank() }
            ?: when (slotType) {
                PaidTournamentConfig.SLOT_MORNING_8AM -> PaidTournamentConfig.morning8AmTournamentId(cleanDate)
                PaidTournamentConfig.SLOT_AFTERNOON_3PM -> PaidTournamentConfig.afternoon3PmTournamentId(cleanDate)
                else -> "${cleanDate}_custom_${UUID.randomUUID().toString().replace("-", "").take(8)}"
            }

        val safeEntryFee = entryFeePoints.coerceIn(1L, 10_000L)
        val safeFirst = firstPrizePoints.coerceIn(1L, 100_000L)
        val safeSecondThird = secondThirdPrizePoints.coerceIn(0L, 100_000L)
        val safeTopTen = topTenPrizePoints.coerceIn(0L, 100_000L)
        val safePass = passPrizePoints.coerceIn(0L, 100_000L)
        val safeQuestions = totalQuestions.coerceIn(5, 30)
        val safeTimeLimit = timeLimitMinutes.coerceIn(5, 30)
        val safePassMark = passMark.coerceIn(1.0, safeQuestions.toDouble())

        val docRef = firestore.collection("paid_tournaments").document(tournamentId)
        val logId = "audit_${System.currentTimeMillis()}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
        val auditRef = firestore.collection("admin_audit_logs").document(logId)

        val payload = mutableMapOf<String, Any?>(
            "tournamentId" to tournamentId,
            "title" to cleanTitle,
            "subtitle" to subtitle.trim().ifBlank { "சிறப்புப் புள்ளிகள் போட்டி" }.take(200),
            "dateKey" to cleanDate,
            "slotType" to slotType,
            "startHourIst" to startHourIst.coerceIn(0, 23),
            "startMinuteIst" to startMinuteIst.coerceIn(0, 59),
            "entryWindowMinutes" to entryWindowMinutes.coerceIn(5, 120),
            "resultHourIst" to resultHourIst.coerceIn(0, 23),
            "resultMinuteIst" to resultMinuteIst.coerceIn(0, 59),
            "entryFeePoints" to safeEntryFee,
            "firstPrizePoints" to safeFirst,
            "secondThirdPrizePoints" to safeSecondThird,
            "topTenPrizePoints" to safeTopTen,
            "passPrizePoints" to safePass,
            "totalQuestions" to safeQuestions,
            "timeLimitMinutes" to safeTimeLimit,
            "passMark" to safePassMark,
            "status" to (existing?.status ?: PaidTournamentConfig.STATUS_ACTIVE),
            "hidden" to hidden,
            "cancelReason" to existing?.cancelReason,
            "createdByUid" to (existing?.createdByUid?.ifBlank { adminUid } ?: adminUid),
            "visibility" to PaidTournamentConfig.VISIBILITY_PUBLIC,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing == null) {
            payload["createdAt"] = FieldValue.serverTimestamp()
        }

        val batch = firestore.batch()
        batch.set(docRef, payload, SetOptions.merge())
        batch.set(
            auditRef,
            mapOf(
                "logId" to logId,
                "actionType" to "save_paid_tournament",
                "adminUid" to adminUid,
                "adminEmail" to adminEmail,
                "targetUid" to tournamentId,
                "targetName" to cleanTitle,
                "summary" to "Saved paid tournament $cleanTitle ($cleanDate) • Entry: $safeEntryFee pts • #1 Prize: $safeFirst pts",
                "reason" to null,
                "pointsDelta" to 0L,
                "previousPoints" to 0L,
                "newPoints" to safeFirst,
                "monthlySynced" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        tournamentId
    }

    suspend fun togglePaidTournamentHiddenAsAdmin(
        tournament: PaidTournamentConfig,
        hidden: Boolean
    ): Result<Unit> = runCatching {
        val (adminUid, adminEmail) = requireAdminAuthorized()
        val tournamentId = tournament.effectiveId
        require(tournamentId.isNotBlank()) { "Invalid tournament ID." }

        val docRef = firestore.collection("paid_tournaments").document(tournamentId)
        val logId = "audit_${System.currentTimeMillis()}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
        val auditRef = firestore.collection("admin_audit_logs").document(logId)

        val batch = firestore.batch()
        batch.update(
            docRef,
            mapOf(
                "hidden" to hidden,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            auditRef,
            mapOf(
                "logId" to logId,
                "actionType" to "save_paid_tournament",
                "adminUid" to adminUid,
                "adminEmail" to adminEmail,
                "targetUid" to tournamentId,
                "targetName" to tournament.title.ifBlank { tournamentId },
                "summary" to if (hidden) "Hidden paid tournament ${tournament.title} from student list" else "Unhidden paid tournament ${tournament.title}",
                "reason" to null,
                "pointsDelta" to 0L,
                "previousPoints" to 0L,
                "newPoints" to 0L,
                "monthlySynced" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    /**
     * Cancels [tournament] and automatically refunds `entryFeePaid` to every registered student
     * who has not yet been refunded.
     */
    suspend fun cancelPaidTournamentAndRefundAsAdmin(
        tournament: PaidTournamentConfig,
        reason: String?
    ): Result<PaidTournamentCancelOutcome> = runCatching {
        val (adminUid, adminEmail) = requireAdminAuthorized()
        val tournamentId = tournament.effectiveId
        require(tournamentId.isNotBlank()) { "Invalid tournament ID." }
        val cleanReason = reason?.trim()?.take(200)?.ifBlank { null }

        val tournamentRef = firestore.collection("paid_tournaments").document(tournamentId)
        tournamentRef.update(
            mapOf(
                "status" to PaidTournamentConfig.STATUS_CANCELLED,
                "cancelReason" to cleanReason,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val regsSnap = firestore.collection("paid_tournament_registrations")
            .whereEqualTo("tournamentId", tournamentId)
            .whereEqualTo("visibility", PaidTournamentConfig.VISIBILITY_PUBLIC)
            .get()
            .await()

        var refundedCount = 0
        var totalRefundedPts = 0L

        for (regDoc in regsSnap.documents) {
            val alreadyRefunded = regDoc.getBoolean("refunded") == true
            val studentUid = regDoc.getString("uid").orEmpty()
            val feePaid = (regDoc.getLong("entryFeePaid") ?: tournament.entryFeePoints).coerceAtLeast(0L)
            if (alreadyRefunded || studentUid.isBlank() || feePaid <= 0L) continue

            val regRef = regDoc.reference
            val studentRef = firestore.collection("students").document(studentUid)

            val refundedNow = firestore.runTransaction { tx ->
                val freshReg = tx.get(regRef)
                if (!freshReg.exists() || freshReg.getBoolean("refunded") == true) {
                    return@runTransaction 0L
                }
                val studentSnap = tx.get(studentRef)
                if (studentSnap.exists()) {
                    val curPoints = studentSnap.getLong("rewardPoints") ?: 0L
                    tx.update(
                        studentRef,
                        mapOf(
                            "rewardPoints" to (curPoints + feePaid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                tx.update(
                    regRef,
                    mapOf(
                        "refunded" to true,
                        "refundedAt" to FieldValue.serverTimestamp()
                    )
                )
                feePaid
            }.await()

            if (refundedNow > 0L) {
                refundedCount++
                totalRefundedPts += refundedNow
            }
        }

        val logId = "audit_${System.currentTimeMillis()}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
        val auditRef = firestore.collection("admin_audit_logs").document(logId)
        auditRef.set(
            mapOf(
                "logId" to logId,
                "actionType" to "cancel_paid_tournament",
                "adminUid" to adminUid,
                "adminEmail" to adminEmail,
                "targetUid" to tournamentId,
                "targetName" to tournament.title.ifBlank { tournamentId },
                "summary" to "Cancelled paid tournament ${tournament.title} (${tournament.dateKey}) • Refunded $refundedCount student(s) ($totalRefundedPts pts total)",
                "reason" to cleanReason,
                "pointsDelta" to totalRefundedPts,
                "previousPoints" to 0L,
                "newPoints" to totalRefundedPts,
                "monthlySynced" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        PaidTournamentCancelOutcome(
            tournamentId = tournamentId,
            refundedStudentsCount = refundedCount,
            totalPointsRefunded = totalRefundedPts
        )
    }
}
