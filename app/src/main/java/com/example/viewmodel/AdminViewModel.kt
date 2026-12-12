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
import com.example.data.InstitutionDirectoryEntry
import com.example.data.InstitutionDirectoryRepository
import com.example.data.PaidTournamentConfig
import com.example.data.PaidTournamentRegistration
import com.example.data.PaidTournamentRepository
import com.example.data.PointLedgerEntry
import com.example.data.RewardCatalogRecord
import com.example.data.RewardCategory
import com.example.data.RewardClaim
import com.example.data.SecurityAlert
import com.example.data.SecurityAlertRepository
import com.example.data.SecurityAlertStatus
import com.example.data.StreakSettings
import com.example.data.StudentProfile
import com.example.data.TamilNaduTextbookData
import com.example.data.TextbookQuestion
import com.example.data.TournamentLobbyEntry
import com.example.data.TournamentScheduleEngine
import com.example.data.TournamentSettings
import com.example.data.TournamentSubmission
import com.example.notifications.AdminSecurityNotifier
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AdminFeedback(
    val message: String,
    val isError: Boolean = false
)

class AdminViewModel(
    private val currentUid: String,
    private val appContext: Context,
    private val adminRepository: AdminRepository,
    private val duplicateUserRepository: AdminDuplicateUserRepository,
    private val leagueRepository: GKLeagueRepository,
    private val paidTournamentRepository: PaidTournamentRepository,
    private val institutionDirectoryRepository: InstitutionDirectoryRepository,
    private val securityAlertRepository: SecurityAlertRepository = SecurityAlertRepository(appContext)
) : ViewModel() {

    val currentAdminUid: String get() = currentUid

    private val _retryNonce = MutableStateFlow(0)

    val tournamentSettings: StateFlow<TournamentSettings> = adminRepository
        .observeTournamentSettings(currentUid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), TournamentSettings())

    val streakSettings: StateFlow<StreakSettings> = adminRepository
        .observeStreakSettings(currentUid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreakSettings())

    @OptIn(ExperimentalCoroutinesApi::class)
    val institutionsState: StateFlow<UiState<List<InstitutionDirectoryEntry>>> = _retryNonce
        .flatMapLatest {
            institutionDirectoryRepository.observeInstitutions()
                .map<List<InstitutionDirectoryEntry>, UiState<List<InstitutionDirectoryEntry>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreError(error, "Failed to load Tamil Nadu directory")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _builtInQuestions = MutableStateFlow<List<TextbookQuestion>>(emptyList())
    val builtInQuestions: StateFlow<List<TextbookQuestion>> = _builtInQuestions.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val securityAlertsState: StateFlow<UiState<List<SecurityAlert>>> = _retryNonce
        .flatMapLatest {
            securityAlertRepository.observeSecurityAlerts()
                .map<List<SecurityAlert>, UiState<List<SecurityAlert>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreError(error, "Failed to load security alerts")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _inspectedLedgerStudent = MutableStateFlow<Pair<String, String>?>(null)
    val inspectedLedgerStudent: StateFlow<Pair<String, String>?> = _inspectedLedgerStudent.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val inspectedStudentLedgerState: StateFlow<UiState<List<PointLedgerEntry>>> = _inspectedLedgerStudent
        .flatMapLatest { target ->
            if (target == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                securityAlertRepository.observeStudentPointLedger(target.first)
                    .map<List<PointLedgerEntry>, UiState<List<PointLedgerEntry>>> { UiState.Success(it) }
                    .onStart { emit(UiState.Loading) }
                    .catch { error -> emit(unwrapFirestoreError(error, "Failed to load student point ledger")) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    init {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                TamilNaduTextbookData.loadAllQuestions(appContext).map { it.toTextbookQuestion() }
            }.onSuccess { loaded ->
                _builtInQuestions.value = loaded
            }
        }
        viewModelScope.launch {
            securityAlertsState.collect { state ->
                val alerts = (state as? UiState.Success)?.data.orEmpty()
                if (alerts.isNotEmpty()) {
                    AdminSecurityNotifier.notifyNewOpenAlerts(appContext, alerts)
                }
            }
        }
    }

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

    val todayDateKeyFlow: StateFlow<String> = tournamentSettings
        .map { settings -> TournamentScheduleEngine.evaluate(settings = settings).todayDateKey }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            TournamentScheduleEngine.evaluate().todayDateKey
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
    val liveLeaderboardState: StateFlow<UiState<List<TournamentSubmission>>> = combine(
        todayDateKeyFlow,
        _retryNonce
    ) { dateKey, _ -> dateKey }
        .flatMapLatest { dateKey ->
            leagueRepository.observeDailyLeaderboard(dateKey, currentUid)
                .map<List<TournamentSubmission>, UiState<List<TournamentSubmission>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreError(error, "Failed to load live tournament leaderboard")) }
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

    @OptIn(ExperimentalCoroutinesApi::class)
    val paidTournamentsState: StateFlow<UiState<List<PaidTournamentConfig>>> = _retryNonce
        .flatMapLatest {
            paidTournamentRepository.observePaidTournaments(currentUid)
                .map<List<PaidTournamentConfig>, UiState<List<PaidTournamentConfig>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreError(error, "Failed to load paid tournaments")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val paidRegistrationsState: StateFlow<UiState<List<PaidTournamentRegistration>>> = _retryNonce
        .flatMapLatest {
            paidTournamentRepository.observeAllPaidRegistrations(currentUid)
                .map<List<PaidTournamentRegistration>, UiState<List<PaidTournamentRegistration>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreError(error, "Failed to load paid tournament registrations")) }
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
            paidTournamentRepository.ensureDefaultDailyPaidTournaments(todayDateKeyFlow.value)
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
        district: String? = null,
        institutionType: String? = null,
        phoneNumber: String? = null,
        address: String? = null,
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
                district = district,
                institutionType = institutionType,
                phoneNumber = phoneNumber,
                address = address,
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

    fun editStudentStreak(
        targetUid: String,
        currentStreak: Long,
        bestStreak: Long,
        resetStreak: Boolean = false,
        reason: String?,
        onSaved: () -> Unit
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.editStudentStreakAsAdmin(
                targetUid = targetUid,
                currentStreak = currentStreak,
                bestStreak = bestStreak,
                resetStreak = resetStreak,
                reason = reason
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    val msg = if (resetStreak) {
                        "Student streak reset to 0 • தொடர் நாட்கள் மீட்டமைக்கப்பட்டது"
                    } else {
                        "Student streak updated to $currentStreak days • தொடர் நாட்கள் புதுப்பிக்கப்பட்டது"
                    }
                    _feedback.value = AdminFeedback(msg)
                    onSaved()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to update student streak.", isError = true)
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
        resultHourIst: Int = TournamentScheduleEngine.RESULT_HOUR_IST,
        resultMinuteIst: Int = TournamentScheduleEngine.RESULT_MINUTE_IST,
        totalQuestions: Int,
        timeLimitMinutes: Int,
        passMark: Double,
        paused: Boolean,
        announcement: String?,
        announcementTitle: String? = tournamentSettings.value.announcementTitle,
        announcementPriority: String? = tournamentSettings.value.announcementPriority
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.saveTournamentSettings(
                startHourIst = startHourIst,
                startMinuteIst = startMinuteIst,
                entryWindowMinutes = entryWindowMinutes,
                resultHourIst = resultHourIst,
                resultMinuteIst = resultMinuteIst,
                totalQuestions = totalQuestions,
                timeLimitMinutes = timeLimitMinutes,
                passMark = passMark,
                paused = paused,
                announcement = announcement,
                announcementTitle = announcementTitle,
                announcementPriority = announcementPriority
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _feedback.value = AdminFeedback("Tournament schedule & result time saved live • போட்டி அமைப்புகள் சேமிக்கப்பட்டன")
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to save tournament settings.", isError = true)
                }
            )
        }
    }

    fun saveAnnouncement(
        title: String?,
        message: String?,
        priority: String?
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.saveAnnouncementAsAdmin(
                currentSettings = tournamentSettings.value,
                title = title,
                message = message,
                priority = priority
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    val cleared = title.isNullOrBlank() && message.isNullOrBlank()
                    _feedback.value = AdminFeedback(
                        if (cleared) "Announcement cleared • அறிவிப்பு நீக்கப்பட்டது"
                        else "Announcement published live to students • அறிவிப்பு வெளியிடப்பட்டது"
                    )
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to save announcement.", isError = true)
                }
            )
        }
    }

    fun saveStreakSettings(settings: StreakSettings) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.saveStreakSettingsAsAdmin(settings)
            _busy.value = false
            result.fold(
                onSuccess = {
                    _feedback.value = AdminFeedback("Daily Streak bonus rules updated live • தொடர் போனஸ் விதிகள் சேமிக்கப்பட்டன")
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to save streak bonus rules.", isError = true)
                }
            )
        }
    }

    // --- TAMIL NADU SCHOOLS & COLLEGES DIRECTORY ACTIONS ---

    fun saveInstitution(
        existing: InstitutionDirectoryEntry?,
        name: String,
        type: String,
        district: String,
        verified: Boolean,
        onSaved: () -> Unit
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val currentDir = (institutionsState.value as? UiState.Success)?.data.orEmpty()
            val result = adminRepository.saveInstitutionAsAdmin(
                existing = existing,
                name = name,
                type = type,
                district = district,
                verified = verified,
                currentDirectory = currentDir
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _feedback.value = AdminFeedback(
                        if (existing == null) "Institution added to Firebase directory • நிறுவனம் சேர்க்கப்பட்டது"
                        else "Institution updated in Firebase • நிறுவனம் புதுப்பிக்கப்பட்டது"
                    )
                    onSaved()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to save institution.", isError = true)
                }
            )
        }
    }

    fun setInstitutionVerified(entry: InstitutionDirectoryEntry, verified: Boolean) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.setInstitutionVerifiedAsAdmin(entry, verified)
            _busy.value = false
            result.fold(
                onSuccess = {
                    _feedback.value = AdminFeedback(
                        if (verified) "Verified ${entry.name} • சரிபார்க்கப்பட்டது"
                        else "Marked ${entry.name} as pending review"
                    )
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to update verification status.", isError = true)
                }
            )
        }
    }

    fun deleteInstitution(entry: InstitutionDirectoryEntry, onDeleted: () -> Unit) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = adminRepository.deleteInstitutionAsAdmin(entry)
            _busy.value = false
            result.fold(
                onSuccess = {
                    _feedback.value = AdminFeedback("Deleted ${entry.name} from Firebase • நீக்கப்பட்டது")
                    onDeleted()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to delete institution.", isError = true)
                }
            )
        }
    }

    fun seedInstitutionsToFirebase() {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = withContext(Dispatchers.IO) {
                institutionDirectoryRepository.seedDirectoryToFirestoreIfNeeded()
            }
            _busy.value = false
            result.fold(
                onSuccess = { count ->
                    _feedback.value = AdminFeedback(
                        if (count > 0) "Synced $count Tamil Nadu schools & colleges to Firebase • பட்டியல் ஒத்திசைக்கப்பட்டது"
                        else "All bundled Tamil Nadu schools & colleges are already synced in Firebase."
                    )
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to sync TN directory to Firebase.", isError = true)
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

    fun editTournamentSubmission(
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
        reason: String?,
        onSaved: () -> Unit
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val maxDur = tournamentSettings.value.timeLimitMillis
            val result = adminRepository.editTournamentSubmissionAsAdmin(
                existing = existing,
                rank = rank,
                adminRankOverride = adminRankOverride,
                totalQuestions = totalQuestions,
                correctCount = correctCount,
                wrongCount = wrongCount,
                score = score,
                passed = passed,
                durationSeconds = durationSeconds,
                pointsEarned = pointsEarned,
                pointsAllocated = pointsAllocated,
                maxDurationMillis = maxDur,
                reason = reason
            )
            _busy.value = false
            result.fold(
                onSuccess = { outcome ->
                    val deltaSign = if (outcome.pointsDelta >= 0) "+" else ""
                    val ptsLabel = if (outcome.pointsAllocated) {
                        "+${outcome.pointsEarned} pts allocated (Wallet Δ ${deltaSign}${outcome.pointsDelta})"
                    } else {
                        "Points deferred until Result Time"
                    }
                    _feedback.value = AdminFeedback(
                        "Leaderboard updated: ${outcome.studentName} -> #${outcome.rank} • $ptsLabel"
                    )
                    onSaved()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(
                        err.message ?: "Failed to update tournament leaderboard entry.",
                        isError = true
                    )
                }
            )
        }
    }

    // --- ADMIN PAID TOURNAMENT CRUD, HIDE & CANCEL WITH AUTO-REFUND ---

    fun seedTodayDefaultPaidTournaments(dateKey: String = todayDateKeyFlow.value) {
        if (_busy.value || dateKey.isBlank()) return
        viewModelScope.launch {
            _busy.value = true
            val result = paidTournamentRepository.ensureDefaultDailyPaidTournaments(dateKey)
            _busy.value = false
            result.fold(
                onSuccess = {
                    _feedback.value = AdminFeedback(
                        "Daily 8:00 AM & 3:00 PM paid tournaments ensured for $dateKey • காலை 8 AM & மதியம் 3 PM போட்டிகள் தயார்"
                    )
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(
                        err.message ?: "Failed to seed daily paid tournaments.",
                        isError = true
                    )
                }
            )
        }
    }

    fun savePaidTournament(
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
        hidden: Boolean,
        onSaved: () -> Unit = {}
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = paidTournamentRepository.savePaidTournamentAsAdmin(
                existing = existing,
                title = title,
                subtitle = subtitle,
                dateKey = dateKey,
                slotType = slotType,
                startHourIst = startHourIst,
                startMinuteIst = startMinuteIst,
                entryWindowMinutes = entryWindowMinutes,
                resultHourIst = resultHourIst,
                resultMinuteIst = resultMinuteIst,
                entryFeePoints = entryFeePoints,
                firstPrizePoints = firstPrizePoints,
                secondThirdPrizePoints = secondThirdPrizePoints,
                topTenPrizePoints = topTenPrizePoints,
                passPrizePoints = passPrizePoints,
                totalQuestions = totalQuestions,
                timeLimitMinutes = timeLimitMinutes,
                passMark = passMark,
                hidden = hidden
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    val label = if (existing == null) {
                        "Paid tournament created • புதிய சிறப்புப் புள்ளிகள் போட்டி உருவாக்கப்பட்டது"
                    } else {
                        "Paid tournament updated • சிறப்புப் போட்டி விவரங்கள் புதுப்பிக்கப்பட்டன"
                    }
                    _feedback.value = AdminFeedback(label)
                    onSaved()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(
                        err.message ?: "Failed to save paid tournament.",
                        isError = true
                    )
                }
            )
        }
    }

    fun togglePaidTournamentHidden(
        tournament: PaidTournamentConfig,
        hidden: Boolean
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = paidTournamentRepository.togglePaidTournamentHiddenAsAdmin(
                tournament = tournament,
                hidden = hidden
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    val msg = if (hidden) {
                        "Paid tournament hidden from students • போட்டி மறைக்கப்பட்டது"
                    } else {
                        "Paid tournament visible to students • போட்டி மாணவர்களுக்குக் காட்டப்படுகிறது"
                    }
                    _feedback.value = AdminFeedback(msg)
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(
                        err.message ?: "Failed to update tournament visibility.",
                        isError = true
                    )
                }
            )
        }
    }

    fun cancelPaidTournamentAndRefund(
        tournament: PaidTournamentConfig,
        reason: String?,
        onCancelled: () -> Unit = {}
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val result = paidTournamentRepository.cancelPaidTournamentAndRefundAsAdmin(
                tournament = tournament,
                reason = reason
            )
            _busy.value = false
            result.fold(
                onSuccess = { outcome ->
                    _feedback.value = AdminFeedback(
                        "Tournament cancelled & refunded ${outcome.refundedStudentsCount} student(s) (+${outcome.totalPointsRefunded} pts) • போட்டி ரத்து செய்யப்பட்டு புள்ளிகள் திருப்பியளிக்கப்பட்டன"
                    )
                    onCancelled()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(
                        err.message ?: "Failed to cancel paid tournament.",
                        isError = true
                    )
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

    // --- SECURITY ALERTS & POINT LEDGER INSPECTION ---

    fun inspectStudentLedger(uid: String, studentName: String) {
        if (uid.isBlank()) return
        _inspectedLedgerStudent.value = uid to studentName.ifBlank { uid }
    }

    fun clearInspectedStudentLedger() {
        _inspectedLedgerStudent.value = null
    }

    fun reviewSecurityAlert(alert: SecurityAlert, note: String? = null, onDone: () -> Unit = {}) {
        updateSecurityAlertStatus(alert, SecurityAlertStatus.REVIEWED, note, onDone)
    }

    fun dismissSecurityAlert(alert: SecurityAlert, note: String? = null, onDone: () -> Unit = {}) {
        updateSecurityAlertStatus(alert, SecurityAlertStatus.DISMISSED, note, onDone)
    }

    private fun updateSecurityAlertStatus(
        alert: SecurityAlert,
        newStatus: String,
        note: String?,
        onDone: () -> Unit
    ) {
        if (_busy.value || alert.alertId.isBlank()) return
        viewModelScope.launch {
            _busy.value = true
            val result = securityAlertRepository.updateSecurityAlertStatus(
                alert = alert,
                newStatus = newStatus,
                resolutionNote = note
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    val label = if (newStatus == SecurityAlertStatus.DISMISSED) {
                        "Security alert dismissed • எச்சரிக்கை தள்ளுபடி செய்யப்பட்டது"
                    } else {
                        "Security alert marked reviewed • எச்சரிக்கை சரிபார்க்கப்பட்டது"
                    }
                    _feedback.value = AdminFeedback(label)
                    onDone()
                },
                onFailure = { err ->
                    _feedback.value = AdminFeedback(err.message ?: "Failed to update security alert.", isError = true)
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
                appContext = appCtx,
                adminRepository = AdminRepository(appCtx),
                duplicateUserRepository = AdminDuplicateUserRepository(appCtx),
                leagueRepository = GKLeagueRepository(appCtx),
                paidTournamentRepository = PaidTournamentRepository(appCtx),
                institutionDirectoryRepository = InstitutionDirectoryRepository(appCtx),
                securityAlertRepository = SecurityAlertRepository(appCtx)
            ) as T
        }
    }
}
