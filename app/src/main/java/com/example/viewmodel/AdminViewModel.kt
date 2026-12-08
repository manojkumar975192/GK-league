package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AdminAuditLog
import com.example.data.AdminDuplicateUserRepository
import com.example.data.AdminRepository
import com.example.data.AdminUser
import com.example.data.GKLeagueRepository
import com.example.data.RewardCatalogRecord
import com.example.data.RewardCategory
import com.example.data.RewardClaim
import com.example.data.StudentProfile
import com.example.data.TextbookQuestion
import com.example.data.TournamentLobbyEntry
import com.example.data.TournamentScheduleEngine
import com.example.data.TournamentSettings
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AdminFeedback(
    val message: String,
    val isError: Boolean = false
)

class AdminViewModel(
    private val currentUid: String,
    private val adminRepository: AdminRepository,
    private val duplicateUserRepository: AdminDuplicateUserRepository,
    private val leagueRepository: GKLeagueRepository
) : ViewModel() {

    val currentAdminUid: String get() = currentUid

    private val _retryNonce = MutableStateFlow(0)

    val tournamentSettings: StateFlow<TournamentSettings> = adminRepository
        .observeTournamentSettings(currentUid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), TournamentSettings())

    @OptIn(ExperimentalCoroutinesApi::class)
    val studentsState: StateFlow<UiState<List<StudentProfile>>> = _retryNonce
        .flatMapLatest {
            adminRepository.observeAllStudents(currentUid)
                .map<List<StudentProfile>, UiState<List<StudentProfile>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreError(error, "Failed to load students list")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val questionsState: StateFlow<UiState<List<TextbookQuestion>>> = _retryNonce
        .flatMapLatest {
            adminRepository.observeQuestionBank(currentUid)
                .map<List<TextbookQuestion>, UiState<List<TextbookQuestion>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreError(error, "Failed to load question bank")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val upcomingDateKeyFlow: StateFlow<String> = tournamentSettings
        .map { settings -> TournamentScheduleEngine.evaluate(settings = settings).upcomingTournamentDateKey }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            TournamentScheduleEngine.evaluate().upcomingTournamentDateKey
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val lobbyEntriesState: StateFlow<UiState<List<TournamentLobbyEntry>>> = combine(
        upcomingDateKeyFlow,
        _retryNonce
    ) { dateKey, _ -> dateKey }
        .flatMapLatest { dateKey ->
            leagueRepository.observeTournamentLobby(dateKey, currentUid)
                .map<List<TournamentLobbyEntry>, UiState<List<TournamentLobbyEntry>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreError(error, "Failed to load lobby roster")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val rewardCatalogState: StateFlow<UiState<List<RewardCatalogRecord>>> = _retryNonce
        .flatMapLatest {
            adminRepository.observeRewardCatalog(currentUid)
                .map<List<RewardCatalogRecord>, UiState<List<RewardCatalogRecord>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreError(error, "Failed to load reward catalog")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val rewardClaimsState: StateFlow<UiState<List<RewardClaim>>> = _retryNonce
        .flatMapLatest {
            adminRepository.observeAllRewardClaims(currentUid)
                .map<List<RewardClaim>, UiState<List<RewardClaim>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreError(error, "Failed to load student claims")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val auditLogsState: StateFlow<UiState<List<AdminAuditLog>>> = _retryNonce
        .flatMapLatest {
            adminRepository.observeAdminAuditLogs(currentUid)
                .map<List<AdminAuditLog>, UiState<List<AdminAuditLog>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreError(error, "Failed to load admin audit logs")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val adminUsersState: StateFlow<UiState<List<AdminUser>>> = _retryNonce
        .flatMapLatest {
            adminRepository.observeAdminUsers(currentUid)
                .map<List<AdminUser>, UiState<List<AdminUser>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreError(error, "Failed to load co-admins list")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableStateFlow<AdminFeedback?>(null)
    val feedback: StateFlow<AdminFeedback?> = _feedback.asStateFlow()

    private var catalogSeedTriggered = false

    fun ensureRewardCatalogSeeded() {
        if (catalogSeedTriggered) return
        catalogSeedTriggered = true
        viewModelScope.launch {
            adminRepository.seedDefaultRewardCatalogIfEmpty().onFailure {
                catalogSeedTriggered = false
            }
        }
    }

    fun refreshAll() {
        _retryNonce.value = _retryNonce.value + 1
    }

    fun dismissFeedback() {
        _feedback.value = null
    }

    // --- DEDICATED USER MANAGEMENT CRUD ACTIONS ---

    fun editStudentProfile(
        targetUid: String,
        displayName: String,
        schoolName: String,
        gradeLevel: String,
        reason: String?,
        onSaved: () -> Unit
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.editStudentProfileAsAdmin(
                targetUid = targetUid,
                displayName = displayName,
                schoolName = schoolName,
                gradeLevel = gradeLevel,
                reason = reason
            )
            _busy.value = false
            result.fold(
                onSuccess = { synced ->
                    val syncSuffix = if (synced) " & Monthly Top 100 synced" else ""
                    _feedback.value = AdminFeedback("Profile updated$syncSuffix • மாணவர் சுயவிவரம் புதுப்பிக்கப்பட்டது")
                    onSaved()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to update student profile.", isError = true)
                }
            )
        }
    }

    fun adjustStudentPoints(
        targetUid: String,
        pointsDelta: Long,
        reason: String,
        onSaved: () -> Unit
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.adjustStudentPointsAsAdmin(
                targetUid = targetUid,
                pointsDelta = pointsDelta,
                reason = reason
            )
            _busy.value = false
            result.fold(
                onSuccess = { outcome ->
                    val sign = if (outcome.appliedDelta >= 0) "+" else ""
                    _feedback.value = AdminFeedback(
                        "Points ${sign}${outcome.appliedDelta} saved (Balance: ${outcome.newPoints} pts • Monthly: ${outcome.newMonthlyScore} pts)"
                    )
                    onSaved()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to adjust student points.", isError = true)
                }
            )
        }
    }

    fun toggleStudentBan(
        targetUid: String,
        banned: Boolean,
        reason: String?,
        onSaved: () -> Unit
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.toggleStudentBanAsAdmin(
                targetUid = targetUid,
                banned = banned,
                reason = reason
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _feedback.value = AdminFeedback(
                        if (banned) "Account banned & locked • மாணவர் கணக்கு தடைசெய்யப்பட்டது"
                        else "Ban lifted • மாணவர் கணக்கு மீண்டும் செயல்படுத்தப்பட்டது"
                    )
                    onSaved()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to update ban status.", isError = true)
                }
            )
        }
    }

    fun addCoAdmin(
        targetUid: String,
        email: String,
        displayName: String,
        onSaved: () -> Unit
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.addAdminUser(
                targetUid = targetUid,
                email = email,
                displayName = displayName
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _feedback.value = AdminFeedback("Co-admin added • துணை நிர்வாகி சேர்க்கப்பட்டார்")
                    onSaved()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to add co-admin.", isError = true)
                }
            )
        }
    }

    fun removeCoAdmin(targetUid: String, targetName: String) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.removeAdminUser(targetUid = targetUid, targetName = targetName)
            _busy.value = false
            result.fold(
                onSuccess = {
                    _feedback.value = AdminFeedback("Co-admin access revoked • துணை நிர்வாக அனுமதி நீக்கப்பட்டது")
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to remove co-admin.", isError = true)
                }
            )
        }
    }

    // --- TOURNAMENT & QUESTION ACTIONS ---

    fun saveTournamentSettings(
        startHourIst: Int,
        startMinuteIst: Int,
        entryWindowMinutes: Int,
        totalQuestions: Int,
        timeLimitMinutes: Int,
        passMark: Double,
        paused: Boolean,
        announcement: String?
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.saveTournamentSettings(
                startHourIst = startHourIst,
                startMinuteIst = startMinuteIst,
                entryWindowMinutes = entryWindowMinutes,
                totalQuestions = totalQuestions,
                timeLimitMinutes = timeLimitMinutes,
                passMark = passMark,
                paused = paused,
                announcement = announcement
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _feedback.value = AdminFeedback("Tournament settings saved live • போட்டி அமைப்புகள் சேமிக்கப்பட்டன")
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to save tournament settings.", isError = true)
                }
            )
        }
    }

    fun saveQuestion(
        existing: TextbookQuestion?,
        standard: Int,
        subject: String,
        difficulty: String,
        prompt: String,
        correctAnswer: String,
        wrongAnswers: List<String>,
        explanation: String,
        onSaved: () -> Unit
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.saveQuestionAsAdmin(
                existing = existing,
                standard = standard,
                subject = subject,
                difficulty = difficulty,
                prompt = prompt,
                correctAnswer = correctAnswer,
                wrongAnswers = wrongAnswers,
                explanation = explanation
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    val label = if (existing == null) "Question added • புதிய வினா சேர்க்கப்பட்டது" else "Question updated • வினா திருத்தப்பட்டது"
                    _feedback.value = AdminFeedback(label)
                    onSaved()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to save question.", isError = true)
                }
            )
        }
    }

    fun deleteQuestion(questionId: String) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.deleteQuestionAsAdmin(questionId)
            _busy.value = false
            result.fold(
                onSuccess = {
                    _feedback.value = AdminFeedback("Question deleted • வினா நீக்கப்பட்டது")
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to delete question.", isError = true)
                }
            )
        }
    }

    fun removeLobbyParticipant(registrationId: String) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.removeLobbyEntryAsAdmin(registrationId)
            _busy.value = false
            result.fold(
                onSuccess = {
                    _feedback.value = AdminFeedback("Participant removed from lobby • பங்கேற்பாளர் நீக்கப்பட்டார்")
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to remove participant.", isError = true)
                }
            )
        }
    }

    // --- REWARD CATALOG & CLAIMS ACTIONS ---

    fun saveRewardItem(
        existing: RewardCatalogRecord?,
        title: String,
        subtitle: String,
        category: RewardCategory,
        pointsCost: Long,
        badgeText: String,
        requiresMonthlyTopRank: Boolean,
        active: Boolean,
        sortOrder: Int,
        onSaved: () -> Unit
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.saveRewardCatalogItem(
                existing = existing,
                title = title,
                subtitle = subtitle,
                category = category,
                pointsCost = pointsCost,
                badgeText = badgeText,
                requiresMonthlyTopRank = requiresMonthlyTopRank,
                active = active,
                sortOrder = sortOrder
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    val label = if (existing == null) "Reward created • புதிய பரிசு சேர்க்கப்பட்டது" else "Reward updated • பரிசு திருத்தப்பட்டது"
                    _feedback.value = AdminFeedback(label)
                    onSaved()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to save reward item.", isError = true)
                }
            )
        }
    }

    fun toggleRewardActive(record: RewardCatalogRecord, active: Boolean) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.toggleRewardActive(record, active)
            _busy.value = false
            result.fold(
                onSuccess = {
                    val msg = if (active) "Reward enabled in store • பரிசு இயக்கப்பட்டது" else "Reward hidden from store • பரிசு மறைக்கப்பட்டது"
                    _feedback.value = AdminFeedback(msg)
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to toggle reward status.", isError = true)
                }
            )
        }
    }

    fun deleteRewardItem(rewardId: String) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.deleteRewardCatalogItem(rewardId)
            _busy.value = false
            result.fold(
                onSuccess = {
                    _feedback.value = AdminFeedback("Reward deleted • பரிசு நீக்கப்பட்டது")
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to delete reward.", isError = true)
                }
            )
        }
    }

    fun updateClaimStatus(studentUid: String, claimId: String, newStatus: String) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.updateRewardClaimStatus(studentUid, claimId, newStatus)
            _busy.value = false
            result.fold(
                onSuccess = {
                    val msg = if (newStatus == "issued") "Claim marked as Issued • பரிசு வழங்கப்பட்டது" else "Claim set to Confirmed"
                    _feedback.value = AdminFeedback(msg)
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to update claim status.", isError = true)
                }
            )
        }
    }

    // --- ADMIN-CONTROLLED DUPLICATE USERS & TOURNAMENT ENROLLMENT ---

    fun createDuplicateUser(
        displayName: String,
        schoolName: String,
        gradeLevel: String,
        startingPoints: Long,
        clonedFromUid: String?,
        enrollInUpcomingLobby: Boolean,
        onSaved: () -> Unit
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val dateKey = upcomingDateKeyFlow.value
            val result = duplicateUserRepository.createDuplicateStudent(
                displayName = displayName,
                schoolName = schoolName,
                gradeLevel = gradeLevel,
                startingPoints = startingPoints,
                clonedFromUid = clonedFromUid,
                enrollInUpcomingLobby = enrollInUpcomingLobby,
                upcomingDateKey = dateKey
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    val suffix = if (enrollInUpcomingLobby) " & enrolled in $dateKey Lobby" else ""
                    _feedback.value = AdminFeedback(
                        "Duplicate user created$suffix • நிர்வாக மாணவர் கணக்கு சேர்க்கப்பட்டது"
                    )
                    onSaved()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to create duplicate user.", isError = true)
                }
            )
        }
    }

    fun bulkGenerateDuplicateUsers(
        count: Int,
        gradeLevel: String,
        startingPoints: Long,
        enrollInUpcomingLobby: Boolean,
        onSaved: () -> Unit
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val dateKey = upcomingDateKeyFlow.value
            val result = duplicateUserRepository.bulkGenerateDuplicateStudents(
                count = count,
                gradeLevel = gradeLevel,
                startingPoints = startingPoints,
                enrollInUpcomingLobby = enrollInUpcomingLobby,
                upcomingDateKey = dateKey
            )
            _busy.value = false
            result.fold(
                onSuccess = { created ->
                    val suffix = if (enrollInUpcomingLobby) " & enrolled all in $dateKey Lobby" else ""
                    _feedback.value = AdminFeedback(
                        "Generated $created duplicate users$suffix • $created கணக்குகள் உருவாக்கப்பட்டன"
                    )
                    onSaved()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to bulk generate users.", isError = true)
                }
            )
        }
    }

    fun deleteDuplicateUser(student: StudentProfile, onDeleted: () -> Unit) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = duplicateUserRepository.deleteDuplicateStudent(
                student = student,
                upcomingDateKey = upcomingDateKeyFlow.value
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _feedback.value = AdminFeedback("Duplicate user deleted • நிர்வாக கணக்கு நீக்கப்பட்டது")
                    onDeleted()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to delete duplicate user.", isError = true)
                }
            )
        }
    }

    fun enrollDuplicateUsersInLobby(
        students: List<StudentProfile>,
        onDone: () -> Unit = {}
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val dateKey = upcomingDateKeyFlow.value
            val result = duplicateUserRepository.enrollDuplicateUsersInLobby(
                students = students,
                dateKey = dateKey
            )
            _busy.value = false
            result.fold(
                onSuccess = { added ->
                    _feedback.value = AdminFeedback(
                        "Added $added managed user(s) to $dateKey 8:00 PM Lobby • போட்டியில் சேர்க்கப்பட்டது"
                    )
                    onDone()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to enroll in tournament lobby.", isError = true)
                }
            )
        }
    }

    fun submitDuplicateTournamentScore(
        student: StudentProfile,
        correctCount: Int,
        wrongCount: Int,
        durationSeconds: Int,
        rank: Int,
        pointsEarned: Long,
        onDone: () -> Unit
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val settings = tournamentSettings.value
            val dateKey = upcomingDateKeyFlow.value
            val result = duplicateUserRepository.submitDuplicateTournamentScore(
                student = student,
                dateKey = dateKey,
                totalQuestions = settings.totalQuestions,
                passMark = settings.passMark,
                maxDurationMillis = settings.timeLimitMinutes * 60_000L,
                correctCount = correctCount,
                wrongCount = wrongCount,
                durationSeconds = durationSeconds,
                rank = rank,
                pointsEarned = pointsEarned
            )
            _busy.value = false
            result.fold(
                onSuccess = { netScore ->
                    _feedback.value = AdminFeedback(
                        "Score $netScore/${settings.totalQuestions} posted to Daily & Monthly Leaderboards • மதிப்பெண் சேமிக்கப்பட்டது"
                    )
                    onDone()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to post tournament score.", isError = true)
                }
            )
        }
    }

    private fun <T> unwrapFirestoreError(error: Throwable, fallback: String): UiState<T> {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return UiState.Error((firestoreError ?: error).message ?: fallback)
    }

    class Factory(
        private val context: Context,
        private val uid: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appCtx = context.applicationContext
            return AdminViewModel(
                currentUid = uid,
                adminRepository = AdminRepository(appCtx),
                duplicateUserRepository = AdminDuplicateUserRepository(appCtx),
                leagueRepository = GKLeagueRepository(appCtx)
            ) as T
        }
    }
}
