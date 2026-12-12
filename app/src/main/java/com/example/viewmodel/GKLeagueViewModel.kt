package com.example.viewmodel

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveTournamentDraft
import com.example.data.ActiveTournamentDraftStore
import com.example.data.AdminRepository
import com.example.data.DailyExamRules
import com.example.data.DailyTournament
import com.example.data.GKLeagueRepository
import com.example.data.InstitutionDirectoryEntry
import com.example.data.InstitutionDirectoryRepository
import com.example.data.LeagueTimeUtils
import com.example.data.MonthlyRanking
import com.example.data.PaidQuizAttempt
import com.example.data.PaidTournamentConfig
import com.example.data.PaidTournamentRegistration
import com.example.data.PaidTournamentRepository
import com.example.data.PaidTournamentSubmission
import com.example.data.PendingReferralStore
import com.example.data.PracticeAttempt
import com.example.data.PracticeTournamentRules
import com.example.data.QuestionBankSummary
import com.example.data.QuizAttempt
import com.example.data.PrizeValuePolicy
import com.example.data.ReferralPolicy
import com.example.data.ReferralRecord
import com.example.data.RewardCatalog
import com.example.data.RewardCatalogItem
import com.example.data.RewardClaim
import com.example.data.SecurityAlertRepository
import com.example.data.SecurityAlertSeverity
import com.example.data.SecurityAlertType
import com.example.data.StreakBonusClaimResult
import com.example.data.StreakCheckIn
import com.example.data.StreakSourceType
import com.example.data.StudentContactPolicy
import com.example.data.StudentProfile
import com.example.data.SupportMessage
import com.example.data.TamilNaduTextbookData
import com.example.data.TournamentLobbyEntry
import com.example.data.TournamentScheduleEngine
import com.example.data.TournamentScheduleState
import com.example.data.TournamentSettings
import com.example.data.TournamentSubmission
import com.example.data.TournamentSubmitSummary
import com.example.security.DeviceIntegrityGuard
import com.example.security.DeviceIntegrityReport
import com.example.security.PhoneOtpFailureException
import com.example.security.PhoneOtpVerificationManager
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface ProfileSaveUiState {
    data object Idle : ProfileSaveUiState
    data object Saving : ProfileSaveUiState
    data class Error(val message: String) : ProfileSaveUiState
}

sealed interface PhoneOtpUiState {
    data object Idle : PhoneOtpUiState
    data class CheckingAvailability(val phoneNumber: String) : PhoneOtpUiState
    data class SendingOtp(val phoneNumber: String) : PhoneOtpUiState
    data class CodeSent(
        val phoneNumber: String,
        val verificationId: String,
        val resendCooldownSec: Int
    ) : PhoneOtpUiState
    data class Verifying(val phoneNumber: String) : PhoneOtpUiState
    data class Verified(val phoneNumber: String) : PhoneOtpUiState
    data class Error(
        val message: String,
        val phoneNumber: String? = null,
        val verificationId: String? = null,
        val technicalDetail: String? = null
    ) : PhoneOtpUiState
}

sealed interface CoachUiState {
    data object Idle : CoachUiState
    data object Loading : CoachUiState
    data class Streaming(val text: String) : CoachUiState
    data class Success(val text: String) : CoachUiState
    data class Error(val message: String) : CoachUiState
}

data class PendingPracticeCredit(
    val attemptId: String,
    val dateKey: String,
    val modeLabel: String,
    val correctCount: Int,
    val wrongCount: Int,
    val unansweredCount: Int,
    val totalQuestions: Int,
    val durationMillis: Long
)

data class QuizSessionState(
    val active: Boolean = false,
    val reviewOnly: Boolean = false,
    val practiceMode: Boolean = false,
    val paidTournamentConfig: PaidTournamentConfig? = null,
    val loading: Boolean = false,
    val errorMessage: String? = null,
    val tournament: DailyTournament? = null,
    val currentIndex: Int = 0,
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    val elapsedMillis: Long = 0L,
    val timeLimitMillis: Long = DailyExamRules.TIME_LIMIT_MILLIS,
    val remainingMillis: Long = DailyExamRules.TIME_LIMIT_MILLIS,
    val practiceSessionId: String? = null,
    val submitting: Boolean = false,
    val submittedSummary: TournamentSubmitSummary? = null,
    val pendingPracticeCredit: PendingPracticeCredit? = null
)

data class RewardFeedback(
    val message: String,
    val isError: Boolean = false,
    val recentClaim: RewardClaim? = null
)

class GKLeagueViewModel(
    val currentUid: String,
    private val appContext: Context,
    private val repository: GKLeagueRepository,
    private val adminRepository: AdminRepository,
    private val paidTournamentRepository: PaidTournamentRepository = PaidTournamentRepository(appContext),
    private val institutionDirectoryRepository: InstitutionDirectoryRepository = InstitutionDirectoryRepository(appContext),
    private val securityAlertRepository: SecurityAlertRepository = SecurityAlertRepository(appContext),
    private val draftStore: ActiveTournamentDraftStore
) : ViewModel() {

    private val _deviceIntegrityReport = MutableStateFlow(DeviceIntegrityReport())
    val deviceIntegrityReport: StateFlow<DeviceIntegrityReport> = _deviceIntegrityReport.asStateFlow()

    val institutionDirectory: StateFlow<List<InstitutionDirectoryEntry>> = institutionDirectoryRepository
        .observeInstitutions()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val tournamentSettings: StateFlow<TournamentSettings> = adminRepository
        .observeTournamentSettings(currentUid)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = TournamentSettings()
        )

    val streakSettings: StateFlow<com.example.data.StreakSettings> = adminRepository
        .observeStreakSettings(currentUid)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = com.example.data.StreakSettings()
        )

    val liveRewardCatalog: StateFlow<List<RewardCatalogItem>> = adminRepository
        .observeRewardCatalog(currentUid)
        .map { records ->
            val activeItems = records
                .filter { it.active }
                .map { it.toRewardCatalogItem() }
            if (activeItems.isNotEmpty()) activeItems else RewardCatalog.items
        }
        .catch { emit(RewardCatalog.items) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = RewardCatalog.items
        )

    private val clockTickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000L)
        }
    }

    val scheduleState: StateFlow<TournamentScheduleState> = combine(
        clockTickerFlow,
        tournamentSettings
    ) { nowMillis, settings ->
        TournamentScheduleEngine.evaluate(nowMillis = nowMillis, settings = settings)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = TournamentScheduleEngine.evaluate()
    )

    val todayDateKey: String
        get() = scheduleState.value.todayDateKey

    val currentMonthKey: String
        get() = scheduleState.value.currentMonthKey

    private val activeDateKeyFlow: StateFlow<String> = scheduleState
        .map { it.todayDateKey }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), TournamentScheduleEngine.evaluate().todayDateKey)

    private val activeMonthKeyFlow: StateFlow<String> = scheduleState
        .map { it.currentMonthKey }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), TournamentScheduleEngine.evaluate().currentMonthKey)

    private val upcomingLobbyDateKeyFlow: StateFlow<String> = scheduleState
        .map { it.upcomingTournamentDateKey }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            TournamentScheduleEngine.evaluate().upcomingTournamentDateKey
        )

    private val _lobbyRetryNonce = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val lobbyParticipantsState: StateFlow<UiState<List<TournamentLobbyEntry>>> = combine(
        upcomingLobbyDateKeyFlow,
        _lobbyRetryNonce
    ) { dateKey, _ -> dateKey }
        .flatMapLatest { dateKey ->
            repository
                .observeTournamentLobby(dateKey, currentUid)
                .map<List<TournamentLobbyEntry>, UiState<List<TournamentLobbyEntry>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreFlowError(error, "போட்டி லாபி பங்கேற்பாளர்களை ஏற்ற முடியவில்லை")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _joiningLobby = MutableStateFlow(false)
    val joiningLobby: StateFlow<Boolean> = _joiningLobby.asStateFlow()

    private val _lobbyError = MutableStateFlow<String?>(null)
    val lobbyError: StateFlow<String?> = _lobbyError.asStateFlow()

    private val _questionBankSummary = MutableStateFlow(QuestionBankSummary())
    val questionBankSummary: StateFlow<QuestionBankSummary> = _questionBankSummary.asStateFlow()

    val studentProfileState: StateFlow<UiState<StudentProfile?>> = repository
        .observeStudentProfile(currentUid)
        .map<StudentProfile?, UiState<StudentProfile?>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreFlowError(error, "மாணவர் சுயவிவரத்தை ஏற்ற முடியவில்லை")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val dailyLeaderboardState: StateFlow<UiState<List<TournamentSubmission>>> = activeDateKeyFlow
        .flatMapLatest { dateKey ->
            repository
                .observeDailyLeaderboard(dateKey, currentUid)
                .map<List<TournamentSubmission>, UiState<List<TournamentSubmission>>> { UiState.Success(it) }
                .catch { error -> emit(unwrapFirestoreFlowError(error, "இன்றைய தரவரிசைப் பட்டியலை ஏற்ற முடியவில்லை")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val monthlyLeaderboardState: StateFlow<UiState<List<MonthlyRanking>>> = activeMonthKeyFlow
        .flatMapLatest { monthKey ->
            repository
                .observeMonthlyLeaderboard(monthKey, currentUid)
                .map<List<MonthlyRanking>, UiState<List<MonthlyRanking>>> { UiState.Success(it) }
                .catch { error -> emit(unwrapFirestoreFlowError(error, "மாதாந்திர தரவரிசையை ஏற்ற முடியவில்லை")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _selectedMonthOffset = MutableStateFlow(0)
    val selectedMonthOffset: StateFlow<Int> = _selectedMonthOffset.asStateFlow()

    private val _leaderboardRetryNonce = MutableStateFlow(0)
    private val _top100RetryNonce = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val top100CurrentMonthState: StateFlow<UiState<List<MonthlyRanking>>> = combine(
        activeMonthKeyFlow,
        _top100RetryNonce
    ) { monthKey, _ -> monthKey }
        .flatMapLatest { monthKey ->
            repository
                .observeTop100MonthlyStudents(monthKey, currentUid)
                .map<List<MonthlyRanking>, UiState<List<MonthlyRanking>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreFlowError(error, "நடப்பு மாத முதல் 100 மாணவர் பட்டியலை ஏற்ற முடியவில்லை")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val selectedLeaderboardMonthKey: StateFlow<String> = _selectedMonthOffset
        .map { offset -> LeagueTimeUtils.monthKeyWithOffset(offset) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), currentMonthKey)

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedMonthlyLeaderboardState: StateFlow<UiState<List<MonthlyRanking>>> = combine(
        selectedLeaderboardMonthKey,
        _leaderboardRetryNonce
    ) { monthKey, _ -> monthKey }
        .flatMapLatest { monthKey ->
            repository
                .observeMonthlyLeaderboard(monthKey, currentUid)
                .map<List<MonthlyRanking>, UiState<List<MonthlyRanking>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreFlowError(error, "மாதாந்திர தரவரிசையை ஏற்ற முடியவில்லை")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun stepLeaderboardMonth(deltaMonthsBack: Int) {
        val next = (_selectedMonthOffset.value + deltaMonthsBack).coerceIn(0, MAX_MONTH_HISTORY_OFFSET)
        _selectedMonthOffset.value = next
    }

    fun retryLeaderboardMonth() {
        _leaderboardRetryNonce.value = _leaderboardRetryNonce.value + 1
    }

    fun retryTop100CurrentMonth() {
        _top100RetryNonce.value = _top100RetryNonce.value + 1
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val todayAttemptState: StateFlow<UiState<QuizAttempt?>> = activeDateKeyFlow
        .flatMapLatest { dateKey ->
            repository
                .observeTodayAttempt(currentUid, dateKey)
                .map<QuizAttempt?, UiState<QuizAttempt?>> { UiState.Success(it) }
                .catch { error -> emit(unwrapFirestoreFlowError(error, "இன்றைய போட்டி முயற்சியை ஏற்ற முடியவில்லை")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val rewardClaimsState: StateFlow<UiState<List<RewardClaim>>> = repository
        .observeRewardClaims(currentUid)
        .map<List<RewardClaim>, UiState<List<RewardClaim>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreFlowError(error, "பரிசு விவரங்களை ஏற்ற முடியவில்லை")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val dailyAttemptsHistoryState: StateFlow<UiState<List<QuizAttempt>>> = repository
        .observeAllDailyAttempts(currentUid)
        .map<List<QuizAttempt>, UiState<List<QuizAttempt>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreFlowError(error, "தினசரி தேர்வு வரலாற்றை ஏற்ற முடியவில்லை")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val practiceAttemptsHistoryState: StateFlow<UiState<List<PracticeAttempt>>> = repository
        .observePracticeAttempts(currentUid)
        .map<List<PracticeAttempt>, UiState<List<PracticeAttempt>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreFlowError(error, "பயிற்சிப் போட்டி வரலாற்றை ஏற்ற முடியவில்லை")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val streakCheckInsState: StateFlow<UiState<List<StreakCheckIn>>> = repository
        .observeRecentStreakCheckIns(currentUid)
        .map<List<StreakCheckIn>, UiState<List<StreakCheckIn>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreFlowError(error, "தொடர் போனஸ் வரலாற்றை ஏற்ற முடியவில்லை")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val supportMessagesState: StateFlow<UiState<List<SupportMessage>>> = repository
        .observeSupportMessages(currentUid)
        .map<List<SupportMessage>, UiState<List<SupportMessage>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreFlowError(error, "உதவி அரட்டை செய்திகளை ஏற்ற முடியவில்லை")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myReferralsState: StateFlow<UiState<List<ReferralRecord>>> = repository
        .observeMyReferrals(currentUid)
        .map<List<ReferralRecord>, UiState<List<ReferralRecord>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreFlowError(error, "பரிந்துரை பட்டியலை ஏற்ற முடியவில்லை")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val incomingReferralState: StateFlow<UiState<ReferralRecord?>> = repository
        .observeIncomingReferral(currentUid)
        .map<ReferralRecord?, UiState<ReferralRecord?>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreFlowError(error, "பரிந்துரை நிலையை ஏற்ற முடியவில்லை")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _paidTournamentsRetryNonce = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val paidTournamentsState: StateFlow<UiState<List<PaidTournamentConfig>>> = _paidTournamentsRetryNonce
        .flatMapLatest {
            paidTournamentRepository
                .observePaidTournaments(currentUid)
                .map<List<PaidTournamentConfig>, UiState<List<PaidTournamentConfig>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreFlowError(error, "சிறப்புப் புள்ளிகள் போட்டிகளை ஏற்ற முடியவில்லை")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val paidRegistrationsState: StateFlow<UiState<List<PaidTournamentRegistration>>> = _paidTournamentsRetryNonce
        .flatMapLatest {
            paidTournamentRepository
                .observeAllPaidRegistrations(currentUid)
                .map<List<PaidTournamentRegistration>, UiState<List<PaidTournamentRegistration>>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> emit(unwrapFirestoreFlowError(error, "போட்டி பதிவு விவரங்களை ஏற்ற முடியவில்லை")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myPaidAttemptsState: StateFlow<UiState<List<PaidQuizAttempt>>> = paidTournamentRepository
        .observeMyPaidAttempts(currentUid)
        .map<List<PaidQuizAttempt>, UiState<List<PaidQuizAttempt>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreFlowError(error, "சிறப்புப் போட்டி வரலாற்றை ஏற்ற முடியவில்லை")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _selectedPaidLeaderboardTournamentId = MutableStateFlow<String?>(null)
    val selectedPaidLeaderboardTournamentId: StateFlow<String?> = _selectedPaidLeaderboardTournamentId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedPaidTournamentLeaderboardState: StateFlow<UiState<List<PaidTournamentSubmission>>> = combine(
        _selectedPaidLeaderboardTournamentId,
        _paidTournamentsRetryNonce
    ) { tournamentId, _ -> tournamentId }
        .flatMapLatest { tournamentId ->
            if (tournamentId.isNullOrBlank()) {
                flow { emit(UiState.Success(emptyList())) }
            } else {
                paidTournamentRepository
                    .observePaidTournamentLeaderboard(tournamentId, currentUid)
                    .map<List<PaidTournamentSubmission>, UiState<List<PaidTournamentSubmission>>> { UiState.Success(it) }
                    .onStart { emit(UiState.Loading) }
                    .catch { error -> emit(unwrapFirestoreFlowError(error, "போட்டி தரவரிசையை ஏற்ற முடியவில்லை")) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    private val _registeringPaidTournamentId = MutableStateFlow<String?>(null)
    val registeringPaidTournamentId: StateFlow<String?> = _registeringPaidTournamentId.asStateFlow()

    private val _paidTournamentFeedback = MutableStateFlow<RewardFeedback?>(null)
    val paidTournamentFeedback: StateFlow<RewardFeedback?> = _paidTournamentFeedback.asStateFlow()

    private val _referralActionBusy = MutableStateFlow(false)
    val referralActionBusy: StateFlow<Boolean> = _referralActionBusy.asStateFlow()

    private val _referralFeedback = MutableStateFlow<RewardFeedback?>(null)
    val referralFeedback: StateFlow<RewardFeedback?> = _referralFeedback.asStateFlow()

    private val _sendingSupportMessage = MutableStateFlow(false)
    val sendingSupportMessage: StateFlow<Boolean> = _sendingSupportMessage.asStateFlow()

    private val _supportChatError = MutableStateFlow<String?>(null)
    val supportChatError: StateFlow<String?> = _supportChatError.asStateFlow()

    private val _profileSaveState = MutableStateFlow<ProfileSaveUiState>(ProfileSaveUiState.Idle)
    val profileSaveState: StateFlow<ProfileSaveUiState> = _profileSaveState.asStateFlow()

    private val _phoneOtpState = MutableStateFlow<PhoneOtpUiState>(PhoneOtpUiState.Idle)
    val phoneOtpState: StateFlow<PhoneOtpUiState> = _phoneOtpState.asStateFlow()

    private var activeOtpPhone: String? = null
    private var activeOtpVerificationId: String? = null
    private var activeOtpResendToken: PhoneAuthProvider.ForceResendingToken? = null
    private var otpResendTimerJob: Job? = null

    private val _quizSession = MutableStateFlow(QuizSessionState())
    val quizSession: StateFlow<QuizSessionState> = _quizSession.asStateFlow()

    private val _coachState = MutableStateFlow<CoachUiState>(CoachUiState.Idle)
    val coachState: StateFlow<CoachUiState> = _coachState.asStateFlow()

    private val _rewardFeedback = MutableStateFlow<RewardFeedback?>(null)
    val rewardFeedback: StateFlow<RewardFeedback?> = _rewardFeedback.asStateFlow()

    private val _claimingRewardId = MutableStateFlow<String?>(null)
    val claimingRewardId: StateFlow<String?> = _claimingRewardId.asStateFlow()

    private val _claimingStreakBonus = MutableStateFlow(false)
    val claimingStreakBonus: StateFlow<Boolean> = _claimingStreakBonus.asStateFlow()

    private val _streakFeedback = MutableStateFlow<RewardFeedback?>(null)
    val streakFeedback: StateFlow<RewardFeedback?> = _streakFeedback.asStateFlow()

    private val _starterProfileError = MutableStateFlow<String?>(null)
    val starterProfileError: StateFlow<String?> = _starterProfileError.asStateFlow()

    private val _abandonedExamNotice = MutableStateFlow<String?>(null)
    val abandonedExamNotice: StateFlow<String?> = _abandonedExamNotice.asStateFlow()

    private val _scheduleNotice = MutableStateFlow<String?>(null)
    val scheduleNotice: StateFlow<String?> = _scheduleNotice.asStateFlow()

    private val _recoveringAbandonedExam = MutableStateFlow(false)
    val recoveringAbandonedExam: StateFlow<Boolean> = _recoveringAbandonedExam.asStateFlow()

    private var starterProfileRequested = false
    private var questionBankSeedTriggered = false
    private var institutionDirectorySeedTriggered = false
    private var abandonedRecoveryAttempted = false
    private var referralStartupSynced = false
    private val inFlightReferralCredits = mutableSetOf<String>()
    private val inFlightResultSettlements = mutableSetOf<String>()
    private val settledResultDatesThisSession = mutableSetOf<String>()
    private val inFlightPaidSettlements = mutableSetOf<String>()
    private val settledPaidTournamentsThisSession = mutableSetOf<String>()
    private val inFlightPaidRefunds = mutableSetOf<String>()
    private val seededPaidTournamentDates = mutableSetOf<String>()
    private var lastPracticeStandard: Int? = null
    private var lastPracticeSubject: String? = null

    private var integrityRiskReported = false
    private var timerJob: Job? = null
    private var sprintStartMarkMillis: Long = 0L
    private var sprintStartMonotonicMillis: Long = 0L

    init {
        viewModelScope.launch(Dispatchers.Default) {
            _deviceIntegrityReport.value = DeviceIntegrityGuard.evaluate(appContext)
        }
        // Seed the two default daily paid tournaments (Morning 8:00 AM IST & Afternoon 3:00 PM IST)
        viewModelScope.launch {
            activeDateKeyFlow.collect { dateKey ->
                if (dateKey.isNotBlank() && seededPaidTournamentDates.add(dateKey)) {
                    paidTournamentRepository.ensureDefaultDailyPaidTournaments(dateKey).onFailure {
                        seededPaidTournamentDates.remove(dateKey)
                    }
                }
            }
        }

        // Automatically settle paid tournament prize points at result time & auto-refund cancelled registrations
        viewModelScope.launch {
            combine(
                clockTickerFlow.map { it / 15_000L }.distinctUntilChanged(),
                paidTournamentsState,
                paidRegistrationsState,
                myPaidAttemptsState
            ) { _, tournamentsState, regsState, attemptsState ->
                Triple(
                    (tournamentsState as? UiState.Success)?.data.orEmpty(),
                    (regsState as? UiState.Success)?.data.orEmpty().filter { it.uid == currentUid },
                    (attemptsState as? UiState.Success)?.data.orEmpty()
                )
            }.collect { (tournaments, myRegs, myAttempts) ->
                val byId = tournaments.associateBy { it.effectiveId }
                // 1. Safety-net auto-refund if a tournament was cancelled
                for (reg in myRegs) {
                    val tConfig = byId[reg.tournamentId]
                    if (tConfig != null && tConfig.isCancelled && !reg.refunded && reg.entryFeePaid > 0L) {
                        triggerCancelledPaidTournamentRefund(tConfig)
                    }
                }
                // 2. Result-time prize settlement for completed paid attempts
                for (attempt in myAttempts) {
                    val tConfig = byId[attempt.tournamentId] ?: continue
                    val isUnallocated = !attempt.pointsAllocated && attempt.pointsEarned == 0L
                    if (isUnallocated &&
                        !tConfig.isCancelled &&
                        tConfig.effectiveId !in settledPaidTournamentsThisSession &&
                        tConfig.evaluate().isResultDeclared
                    ) {
                        triggerPaidTournamentResultSettlement(tConfig)
                    }
                }
            }
        }
        // Automatically settle any qualified friend referrals (+100 pts each) when observed live
        viewModelScope.launch {
            myReferralsState.collect { state ->
                val list = (state as? UiState.Success)?.data.orEmpty()
                val qualified = list.filter { it.isQualified && it.referredUid.isNotBlank() }
                for (item in qualified) {
                    if (inFlightReferralCredits.add(item.referredUid)) {
                        launch {
                            try {
                                val res = repository.creditQualifiedReferral(item.referredUid)
                                res.onSuccess { newBalance ->
                                    val worth = PrizeValuePolicy.formatRupeeWorth(ReferralPolicy.BONUS_POINTS)
                                    val msg = "${item.referredName} முதல் வினாடி வினாவை முடித்துவிட்டார்! +${ReferralPolicy.BONUS_POINTS} பரிசுப் புள்ளிகள் ($worth) உங்கள் கணக்கில் சேர்க்கப்பட்டது (இருப்பு: $newBalance)."
                                    _referralFeedback.value = RewardFeedback(message = msg)
                                    _rewardFeedback.value = RewardFeedback(message = msg)
                                }
                            } finally {
                                inFlightReferralCredits.remove(item.referredUid)
                            }
                        }
                    }
                }
            }
        }

        // Automatically allocate tournament reward points once Result Time (9:30 PM IST default / Admin custom) arrives
        viewModelScope.launch {
            combine(
                scheduleState.map {
                    Triple(it.todayDateKey, it.isResultDeclaredToday, it.settings)
                }.distinctUntilChanged(),
                dailyAttemptsHistoryState
            ) { (todayKey, isDeclaredToday, settings), attemptsState ->
                val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()
                attempts.filter { attempt ->
                    val isUnallocated = !attempt.pointsAllocated && attempt.pointsEarned == 0L
                    val readyForResult = attempt.dateKey < todayKey ||
                        (attempt.dateKey == todayKey && isDeclaredToday)
                    isUnallocated &&
                        readyForResult &&
                        attempt.dateKey.isNotBlank() &&
                        attempt.dateKey !in settledResultDatesThisSession &&
                        TournamentScheduleEngine.isResultDeclaredForDate(
                            dateKey = attempt.dateKey,
                            settings = settings
                        )
                }
            }.collect { readyAttempts ->
                for (attempt in readyAttempts) {
                    triggerResultSettlementForDate(attempt.dateKey)
                }
            }
        }

        // Keep any open post-exam summary screen in sync with live leaderboard rank & result-time settlement
        viewModelScope.launch {
            combine(
                dailyLeaderboardState,
                todayAttemptState,
                scheduleState.map { it.isResultDeclaredToday }.distinctUntilChanged()
            ) { lbState, attemptState, isResultDeclared ->
                Triple(
                    (lbState as? UiState.Success)?.data.orEmpty(),
                    (attemptState as? UiState.Success)?.data,
                    isResultDeclared
                )
            }.collect { (dailyList, attempt, isResultDeclared) ->
                val currentSession = _quizSession.value
                val summary = currentSession.submittedSummary
                if (!currentSession.active || currentSession.practiceMode || summary == null) return@collect

                val liveRank = dailyList.indexOfFirst { it.uid == currentUid }
                    .takeIf { it >= 0 }
                    ?.plus(1)
                    ?: attempt?.rank?.toInt()
                    ?: summary.rank
                val projectedPts = DailyExamRules.rewardPointsForRank(liveRank, summary.passed)
                val allocated = (attempt?.pointsAllocated == true) ||
                    (attempt != null && attempt.pointsEarned > 0L) ||
                    isResultDeclared
                val finalEarned = when {
                    attempt != null && (attempt.pointsAllocated || attempt.pointsEarned > 0L) -> attempt.pointsEarned
                    isResultDeclared -> projectedPts
                    else -> 0L
                }

                if (summary.rank != liveRank ||
                    summary.projectedPoints != projectedPts ||
                    summary.pointsAllocated != allocated ||
                    summary.pointsEarned != finalEarned
                ) {
                    _quizSession.value = currentSession.copy(
                        submittedSummary = summary.copy(
                            rank = liveRank,
                            pointsEarned = finalEarned,
                            projectedPoints = projectedPts,
                            pointsAllocated = allocated
                        )
                    )
                }
            }
        }
        prewarmFirebaseQuestionBank()
        prewarmInstitutionDirectory()
    }

    private fun triggerResultSettlementForDate(dateKey: String) {
        if (dateKey.isBlank() || dateKey in settledResultDatesThisSession) return
        if (!inFlightResultSettlements.add(dateKey)) return
        viewModelScope.launch {
            try {
                val res = repository.settleTournamentResultForDate(dateKey)
                res.onSuccess { outcome ->
                    settledResultDatesThisSession.add(dateKey)
                    if (outcome != null && outcome.pointsAllocated > 0L) {
                        val worth = PrizeValuePolicy.formatRupeeWorth(outcome.pointsAllocated)
                        _rewardFeedback.value = RewardFeedback(
                            message = "🏆 போட்டி முடிவு வெளியானது ($dateKey)! தரம் #${outcome.finalRank} • +${outcome.pointsAllocated} புள்ளிகள் ($worth) உங்கள் கணக்கில் சேர்க்கப்பட்டது!"
                        )
                    }
                }
            } finally {
                inFlightResultSettlements.remove(dateKey)
            }
        }
    }

    fun dismissAbandonedExamNotice() {
        _abandonedExamNotice.value = null
    }

    fun dismissScheduleNotice() {
        _scheduleNotice.value = null
    }

    /**
     * If the student previously force-closed or swiped away the app mid-exam without submitting,
     * automatically submits their marked answers so far and locks that day's tournament permanently.
     */
    fun recoverAbandonedDailyExamIfNeeded(student: StudentProfile) {
        if (abandonedRecoveryAttempted || _recoveringAbandonedExam.value) return
        val activeSession = _quizSession.value
        if (activeSession.active && !activeSession.practiceMode) return

        val draft = draftStore.loadDraft(currentUid) ?: return
        abandonedRecoveryAttempted = true

        viewModelScope.launch {
            _recoveringAbandonedExam.value = true
            try {
                if (repository.hasAttemptForDate(draft.dateKey)) {
                    draftStore.clearDraft(currentUid)
                    return@launch
                }

                val result = repository.submitOfficialTournament(
                    student = student,
                    tournament = draft.toDailyTournament(),
                    selectedAnswers = draft.selectedAnswers,
                    durationMillis = draft.computeAbandonedDurationMillis(),
                    timedOut = false,
                    endedEarlyByQuit = true
                )
                result.fold(
                    onSuccess = { summary ->
                        draftStore.clearDraft(currentUid)
                        _abandonedExamNotice.value =
                            "முந்தைய தேர்வு சமர்ப்பிக்காமல் மூடப்பட்டதால், நீங்கள் குறித்த விடைகள் தானாகப் பதிவாகி இன்றைய தேர்வு முடிவடைந்தது (${DailyExamRules.formatScore(summary.score)}/${summary.totalQuestions})."
                    },
                    onFailure = {
                        abandonedRecoveryAttempted = false
                        _abandonedExamNotice.value =
                            "முந்தைய தேர்வு சமர்ப்பிக்காமல் மூடப்பட்டது — இணைய இணைப்பு கிடைத்தவுடன் அது தானாகப் பதிவாகும்."
                    }
                )
            } finally {
                _recoveringAbandonedExam.value = false
            }
        }
    }

    fun ensureStarterProfileIfNeeded(displayNameHint: String?, emailHint: String?) {
        if (starterProfileRequested) return
        starterProfileRequested = true
        _starterProfileError.value = null
        viewModelScope.launch {
            val result = repository.ensureStarterStudentProfile(displayNameHint, emailHint)
            result.onSuccess {
                prewarmFirebaseQuestionBank()
                prewarmInstitutionDirectory()
            }.onFailure { err ->
                starterProfileRequested = false
                _starterProfileError.value = err.message ?: "மாணவர் கணக்கைத் தயாரிக்க முடியவில்லை."
            }
        }
    }

    fun prewarmFirebaseQuestionBank() {
        if (questionBankSeedTriggered) return
        questionBankSeedTriggered = true
        viewModelScope.launch {
            repository.ensureAndFetchQuestionBank().fold(
                onSuccess = { bank ->
                    val summary = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                        QuestionBankSummary.fromQuestions(bank)
                    }
                    _questionBankSummary.value = summary
                },
                onFailure = {
                    questionBankSeedTriggered = false
                }
            )
        }
    }

    fun prewarmInstitutionDirectory() {
        if (institutionDirectorySeedTriggered) return
        institutionDirectorySeedTriggered = true
        viewModelScope.launch {
            institutionDirectoryRepository.seedDirectoryToFirestoreIfNeeded().onFailure {
                institutionDirectorySeedTriggered = false
            }
        }
    }

    fun addUnlistedInstitution(
        name: String,
        type: String,
        district: String,
        onSuccess: (InstitutionDirectoryEntry) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = institutionDirectoryRepository.addUnlistedInstitution(
                name = name,
                type = type,
                district = district,
                currentDirectory = institutionDirectory.value
            )
            result.fold(
                onSuccess = { entry -> onSuccess(entry) },
                onFailure = { err ->
                    onError(err.message ?: "பள்ளி/கல்லூரியைச் சேர்க்க முடியவில்லை. மீண்டும் முயற்சிக்கவும்.")
                }
            )
        }
    }

    // --- STUDENT PROFILE EDITING ---

    fun saveStudentProfile(
        displayName: String,
        schoolName: String,
        gradeLevel: String,
        district: String? = null,
        institutionType: String? = null,
        phoneNumber: String? = null,
        address: String? = null,
        profilePictureUrl: String? = null,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _profileSaveState.value = ProfileSaveUiState.Saving
            val result = repository.updateStudentProfile(
                displayName = displayName,
                schoolName = schoolName,
                gradeLevel = gradeLevel,
                district = district,
                institutionType = institutionType,
                phoneNumber = phoneNumber,
                address = address,
                profilePictureUrl = profilePictureUrl
            )
            result.fold(
                onSuccess = {
                    _profileSaveState.value = ProfileSaveUiState.Idle
                    onSaved()
                },
                onFailure = { error ->
                    _profileSaveState.value = ProfileSaveUiState.Error(
                        error.message ?: "மாணவர் சுயவிவரத்தைச் சேமிக்க முடியவில்லை."
                    )
                }
            )
        }
    }

    fun resetProfileSaveState() {
        _profileSaveState.value = ProfileSaveUiState.Idle
    }

    // --- FIREBASE SMS OTP MOBILE VERIFICATION (ONE PHONE PER ACCOUNT) ---

    fun resetPhoneOtpState() {
        otpResendTimerJob?.cancel()
        otpResendTimerJob = null
        activeOtpPhone = null
        activeOtpVerificationId = null
        activeOtpResendToken = null
        _phoneOtpState.value = PhoneOtpUiState.Idle
    }

    fun startPhoneOtpVerification(
        activity: Activity,
        rawPhone: String,
        isResend: Boolean = false
    ) {
        val normalized = StudentContactPolicy.normalizePhoneNumber(rawPhone)
        if (normalized == null || !StudentContactPolicy.isValidPhoneNumber(normalized)) {
            _phoneOtpState.value = PhoneOtpUiState.Error(
                message = "சரியான 10 இலக்க இந்திய கைபேசி எண்ணை உள்ளிடவும் (6–9 இல் தொடங்க வேண்டும்).",
                phoneNumber = rawPhone
            )
            return
        }

        viewModelScope.launch {
            _phoneOtpState.value = PhoneOtpUiState.CheckingAvailability(normalized)
            val availability = repository.checkPhoneNumberAvailability(normalized)
            val isAvailable = availability.getOrElse { err ->
                _phoneOtpState.value = PhoneOtpUiState.Error(
                    message = err.message ?: "கைபேசி எண்ணைச் சரிபார்க்க முடியவில்லை. மீண்டும் முயற்சிக்கவும்.",
                    phoneNumber = normalized
                )
                return@launch
            }
            if (!isAvailable) {
                _phoneOtpState.value = PhoneOtpUiState.Error(
                    message = "இந்த கைபேசி எண் ஏற்கனவே வேறொரு மாணவர் கணக்கில் பயன்படுத்தப்படுகிறது. ஒரு கைபேசி எண்ணை ஒரு கணக்கில் மட்டுமே இணைக்க முடியும்.",
                    phoneNumber = normalized
                )
                return@launch
            }

            activeOtpPhone = normalized
            _phoneOtpState.value = PhoneOtpUiState.SendingOtp(normalized)
            PhoneOtpVerificationManager.startSmsOtpVerification(
                activity = activity,
                rawPhoneNumber = normalized,
                forceResendingToken = if (isResend) activeOtpResendToken else null,
                onCodeSent = { verificationId, token ->
                    activeOtpVerificationId = verificationId
                    activeOtpResendToken = token
                    startOtpResendCountdown(normalized, verificationId)
                },
                onAutoVerified = { credential, verifiedPhone ->
                    viewModelScope.launch {
                        _phoneOtpState.value = PhoneOtpUiState.Verifying(verifiedPhone)
                        val linkRes = PhoneOtpVerificationManager.linkCredentialToCurrentUser(
                            credential = credential,
                            expectedTenDigitPhone = verifiedPhone
                        )
                        linkRes.fold(
                            onSuccess = { confirmedPhone ->
                                commitVerifiedPhoneToFirestore(confirmedPhone)
                            },
                            onFailure = { err ->
                                val detail = (err as? PhoneOtpFailureException)?.detail
                                    ?: PhoneOtpVerificationManager.mapPhoneAuthErrorDetail(
                                        (err as? Exception) ?: Exception(err.message ?: "OTP error")
                                    )
                                _phoneOtpState.value = PhoneOtpUiState.Error(
                                    message = detail.userMessage,
                                    phoneNumber = verifiedPhone,
                                    verificationId = activeOtpVerificationId,
                                    technicalDetail = detail.technicalDetail
                                )
                            }
                        )
                    }
                },
                onError = { detail ->
                    _phoneOtpState.value = PhoneOtpUiState.Error(
                        message = detail.userMessage,
                        phoneNumber = normalized,
                        verificationId = activeOtpVerificationId,
                        technicalDetail = detail.technicalDetail
                    )
                }
            )
        }
    }

    fun resendPhoneOtp(activity: Activity) {
        val targetPhone = activeOtpPhone ?: return
        startPhoneOtpVerification(activity = activity, rawPhone = targetPhone, isResend = true)
    }

    fun submitPhoneOtpCode(smsCode: String) {
        val phone = activeOtpPhone
        val verificationId = activeOtpVerificationId
        if (phone.isNullOrBlank() || verificationId.isNullOrBlank()) {
            _phoneOtpState.value = PhoneOtpUiState.Error(
                message = "முதலில் உங்கள் கைபேசி எண்ணுக்கு OTP அனுப்பவும்."
            )
            return
        }
        val cleanCode = smsCode.trim().filter { it.isDigit() }
        if (cleanCode.length != 6) {
            _phoneOtpState.value = PhoneOtpUiState.Error(
                message = "SMS இல் வந்த 6 இலக்க OTP குறியீட்டை உள்ளிடவும்.",
                phoneNumber = phone,
                verificationId = verificationId
            )
            return
        }

        viewModelScope.launch {
            _phoneOtpState.value = PhoneOtpUiState.Verifying(phone)
            val linkRes = PhoneOtpVerificationManager.verifySmsCodeAndLinkToCurrentUser(
                verificationId = verificationId,
                smsCode = cleanCode,
                expectedTenDigitPhone = phone
            )
            linkRes.fold(
                onSuccess = { confirmedPhone ->
                    commitVerifiedPhoneToFirestore(confirmedPhone)
                },
                onFailure = { err ->
                    val detail = (err as? PhoneOtpFailureException)?.detail
                        ?: PhoneOtpVerificationManager.mapPhoneAuthErrorDetail(
                            (err as? Exception) ?: Exception(err.message ?: "OTP error")
                        )
                    _phoneOtpState.value = PhoneOtpUiState.Error(
                        message = detail.userMessage,
                        phoneNumber = phone,
                        verificationId = verificationId,
                        technicalDetail = detail.technicalDetail
                    )
                }
            )
        }
    }

    private suspend fun commitVerifiedPhoneToFirestore(confirmedPhone: String) {
        val commitRes = repository.commitVerifiedPhoneNumber(confirmedPhone)
        commitRes.fold(
            onSuccess = { savedPhone ->
                otpResendTimerJob?.cancel()
                otpResendTimerJob = null
                _phoneOtpState.value = PhoneOtpUiState.Verified(savedPhone)
            },
            onFailure = { err ->
                _phoneOtpState.value = PhoneOtpUiState.Error(
                    message = err.message ?: "கைபேசி எண் சரிபார்ப்பைச் சேமிக்க முடியவில்லை. மீண்டும் முயற்சிக்கவும்.",
                    phoneNumber = confirmedPhone,
                    verificationId = activeOtpVerificationId,
                    technicalDetail = (err as? FirebaseFirestoreException)?.let {
                        "FIRESTORE_${it.code.name}: ${it.message.orEmpty()}"
                    }
                )
            }
        )
    }

    private fun startOtpResendCountdown(phone: String, verificationId: String) {
        otpResendTimerJob?.cancel()
        otpResendTimerJob = viewModelScope.launch {
            for (sec in 60 downTo 0) {
                val cur = _phoneOtpState.value
                if (cur is PhoneOtpUiState.Verifying || cur is PhoneOtpUiState.Verified) break
                _phoneOtpState.value = PhoneOtpUiState.CodeSent(
                    phoneNumber = phone,
                    verificationId = verificationId,
                    resendCooldownSec = sec
                )
                if (sec > 0) delay(1000L)
            }
        }
    }

    // --- OFFICIAL 8:00–8:15 PM IST DAILY EXAM & AD-GATED 5-MINUTE PRACTICE TOURNAMENTS ---

    fun launchDailyTournament(reviewOnly: Boolean = false) {
        if (!reviewOnly && _recoveringAbandonedExam.value) return

        val cachedTodayAttempt = (todayAttemptState.value as? UiState.Success)?.data
        if (!reviewOnly && cachedTodayAttempt != null) {
            launchDailyTournament(reviewOnly = true)
            return
        }

        // Enforce live Admin-controlled tournament schedule and pause switch
        val currentSettings = tournamentSettings.value
        val currentSchedule = TournamentScheduleEngine.evaluate(settings = currentSettings)
        if (!reviewOnly && currentSettings.paused) {
            _scheduleNotice.value =
                "தினசரி போட்டி தற்போது நிர்வாகியால் தற்காலிகமாக நிறுத்தப்பட்டுள்ளது. மீண்டும் தொடங்கியதும் பங்கேற்கலாம்!"
            return
        }
        if (!reviewOnly && !currentSchedule.isOfficialEntryOpen) {
            _scheduleNotice.value =
                "தினசரி ${currentSettings.totalQuestions} வினா தேர்வு தினமும் ${currentSettings.formattedWindowRangeIst()} மட்டுமே திறக்கும். மற்ற நேரங்களில் விளம்பரம் பார்த்து 10 வினா (5 நிமிடம்) சிறிய பயிற்சிப் போட்டியில் +1 புள்ளி வெல்லலாம்!"
            return
        }

        val activeDateKey = currentSchedule.todayDateKey
        timerJob?.cancel()
        viewModelScope.launch {
            _quizSession.value = QuizSessionState(
                active = true,
                reviewOnly = reviewOnly,
                practiceMode = false,
                loading = true,
                timeLimitMillis = DailyExamRules.TIME_LIMIT_MILLIS,
                remainingMillis = DailyExamRules.TIME_LIMIT_MILLIS
            )

            if (reviewOnly) {
                val existingAttempt = (todayAttemptState.value as? UiState.Success)?.data
                val reviewTournament: DailyTournament? = when {
                    existingAttempt != null && existingAttempt.questions.isNotEmpty() -> {
                        DailyTournament(
                            docId = "${todayDateKey}_$currentUid",
                            dateKey = todayDateKey,
                            title = "தமிழ்நாடு சமச்சீர் கல்வி GK தேர்வு • $todayDateKey",
                            theme = TamilNaduTextbookData.DAILY_TOURNAMENT_THEME,
                            questions = existingAttempt.questions,
                            createdByUid = currentUid
                        )
                    }
                    else -> repository.fetchLegacyDailyTournament(todayDateKey)
                }

                if (existingAttempt == null || reviewTournament == null || reviewTournament.questions.isEmpty()) {
                    _quizSession.value = QuizSessionState(
                        active = true,
                        reviewOnly = true,
                        practiceMode = false,
                        loading = false,
                        errorMessage = "இன்றைய தேர்வு விடைத்தாள் விவரங்கள் கிடைக்கவில்லை."
                    )
                    return@launch
                }

                val answersMap = existingAttempt.selectedAnswers
                    .mapIndexedNotNull { idx, ans ->
                        val intAns = ans.toInt()
                        if (intAns >= 0) idx to intAns else null
                    }
                    .toMap()
                val liveRank = (dailyLeaderboardState.value as? UiState.Success)?.data
                    ?.indexOfFirst { it.uid == currentUid }
                    ?.takeIf { it >= 0 }
                    ?.plus(1)
                    ?: existingAttempt.rank.toInt()
                val passedFlag = existingAttempt.passed || DailyExamRules.isPassed(existingAttempt.score)
                val projectedPts = DailyExamRules.rewardPointsForRank(liveRank, passedFlag)
                val isDeclaredNow = scheduleState.value.isResultDeclaredToday
                val isAllocated = existingAttempt.pointsAllocated || existingAttempt.pointsEarned > 0L || isDeclaredNow
                val effectiveEarned = when {
                    existingAttempt.pointsAllocated || existingAttempt.pointsEarned > 0L -> existingAttempt.pointsEarned
                    isDeclaredNow -> projectedPts
                    else -> 0L
                }

                _quizSession.value = QuizSessionState(
                    active = true,
                    reviewOnly = true,
                    practiceMode = false,
                    loading = false,
                    tournament = reviewTournament,
                    selectedAnswers = answersMap,
                    elapsedMillis = existingAttempt.durationMillis,
                    remainingMillis = (DailyExamRules.TIME_LIMIT_MILLIS - existingAttempt.durationMillis).coerceAtLeast(0L),
                    submittedSummary = TournamentSubmitSummary(
                        score = existingAttempt.score,
                        correctCount = existingAttempt.correctCount.toInt(),
                        wrongCount = existingAttempt.wrongCount.toInt(),
                        unansweredCount = existingAttempt.unansweredCount.toInt(),
                        totalQuestions = existingAttempt.totalQuestions.toInt(),
                        passed = passedFlag,
                        rank = liveRank,
                        durationMillis = existingAttempt.durationMillis,
                        pointsEarned = effectiveEarned,
                        projectedPoints = projectedPts,
                        pointsAllocated = isAllocated,
                        streakAfter = (studentProfileState.value as? UiState.Success)?.data?.currentStreak ?: 1L
                    )
                )
                return@launch
            }

            // Strict one-tournament-per-day guard: block starting if a force-closed draft or Firestore attempt exists
            val pendingDraft = draftStore.loadDraft(currentUid)
            if (pendingDraft != null && pendingDraft.dateKey == todayDateKey) {
                val student = (studentProfileState.value as? UiState.Success)?.data
                _quizSession.value = QuizSessionState()
                if (student != null) {
                    abandonedRecoveryAttempted = false
                    recoverAbandonedDailyExamIfNeeded(student)
                }
                return@launch
            }

            if (repository.hasAttemptForDate(todayDateKey)) {
                _quizSession.value = QuizSessionState(
                    active = true,
                    practiceMode = false,
                    loading = false,
                    errorMessage = "இன்றைய தினசரி தேர்வு ஏற்கனவே முடிந்துவிட்டது. ஒரு நாளைக்கு ஒரு தேர்வு மட்டுமே எழுத முடியும்!"
                )
                return@launch
            }

            val result = repository.createDailyTournamentFromQuestionBank(activeDateKey)
            result.fold(
                onSuccess = { tournament ->
                    val startedNow = System.currentTimeMillis()
                    sprintStartMarkMillis = startedNow
                    draftStore.saveDraft(
                        ActiveTournamentDraft(
                            uid = currentUid,
                            dateKey = tournament.dateKey,
                            title = tournament.title,
                            theme = tournament.theme,
                            startedAtMillis = startedNow,
                            lastUpdatedAtMillis = startedNow,
                            questions = tournament.questions,
                            selectedAnswers = List(tournament.questions.size) { -1 }
                        )
                    )
                    _quizSession.value = QuizSessionState(
                        active = true,
                        practiceMode = false,
                        loading = false,
                        tournament = tournament,
                        timeLimitMillis = DailyExamRules.TIME_LIMIT_MILLIS,
                        remainingMillis = DailyExamRules.TIME_LIMIT_MILLIS
                    )
                    startExamTimer(
                        isOfficialCountdown = true,
                        timeLimitMillis = DailyExamRules.TIME_LIMIT_MILLIS,
                        startMarkMillis = startedNow
                    )
                },
                onFailure = { error ->
                    _quizSession.value = QuizSessionState(
                        active = true,
                        practiceMode = false,
                        loading = false,
                        errorMessage = error.message ?: "Firebase வினா வங்கியிலிருந்து இன்றைய 20 வினா தேர்வை ஏற்ற முடியவில்லை."
                    )
                }
            )
        }
    }

    fun launchPracticeTournamentMixed() {
        lastPracticeStandard = null
        lastPracticeSubject = null
        launchFirebasePractice(standard = null, subject = null)
    }

    fun launchPracticeByStandard(standard: Int) {
        lastPracticeStandard = standard
        lastPracticeSubject = null
        launchFirebasePractice(standard = standard, subject = null)
    }

    fun launchPracticeBySubject(subject: String) {
        lastPracticeStandard = null
        lastPracticeSubject = subject
        launchFirebasePractice(standard = null, subject = subject)
    }

    fun retryLastPractice() {
        launchFirebasePractice(standard = lastPracticeStandard, subject = lastPracticeSubject)
    }

    private fun launchFirebasePractice(standard: Int?, subject: String?) {
        timerJob?.cancel()
        val sessionId = "prac_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        viewModelScope.launch {
            _quizSession.value = QuizSessionState(
                active = true,
                practiceMode = true,
                loading = true,
                timeLimitMillis = PracticeTournamentRules.TIME_LIMIT_MILLIS,
                remainingMillis = PracticeTournamentRules.TIME_LIMIT_MILLIS,
                practiceSessionId = sessionId
            )
            val result = repository.fetchPracticeQuizFromFirebase(standard = standard, subject = subject)
            result.fold(
                onSuccess = { quiz ->
                    val startedNow = System.currentTimeMillis()
                    _quizSession.value = QuizSessionState(
                        active = true,
                        practiceMode = true,
                        loading = false,
                        tournament = quiz,
                        timeLimitMillis = PracticeTournamentRules.TIME_LIMIT_MILLIS,
                        remainingMillis = PracticeTournamentRules.TIME_LIMIT_MILLIS,
                        practiceSessionId = sessionId
                    )
                    startExamTimer(
                        isOfficialCountdown = false,
                        timeLimitMillis = PracticeTournamentRules.TIME_LIMIT_MILLIS,
                        startMarkMillis = startedNow
                    )
                },
                onFailure = { error ->
                    _quizSession.value = QuizSessionState(
                        active = true,
                        practiceMode = true,
                        loading = false,
                        errorMessage = error.message ?: "Firebase பாடநூல் பயிற்சிப் போட்டி வினாக்களை ஏற்ற முடியவில்லை."
                    )
                }
            )
        }
    }

    private fun startExamTimer(
        isOfficialCountdown: Boolean,
        timeLimitMillis: Long,
        startMarkMillis: Long = System.currentTimeMillis()
    ) {
        timerJob?.cancel()
        sprintStartMarkMillis = startMarkMillis
        sprintStartMonotonicMillis = SystemClock.elapsedRealtime()
        timerJob = viewModelScope.launch {
            var lastDraftHeartbeatMillis = startMarkMillis
            while (isActive) {
                val nowWall = System.currentTimeMillis()
                val elapsed = (SystemClock.elapsedRealtime() - sprintStartMonotonicMillis).coerceAtLeast(0L)
                val remaining = (timeLimitMillis - elapsed).coerceAtLeast(0L)
                _quizSession.value = _quizSession.value.copy(
                    elapsedMillis = elapsed.coerceAtMost(timeLimitMillis),
                    remainingMillis = remaining
                )
                if (isOfficialCountdown && nowWall - lastDraftHeartbeatMillis >= 5_000L) {
                    persistActiveOfficialDraft(nowWall)
                    lastDraftHeartbeatMillis = nowWall
                }
                if (remaining == 0L) {
                    submitCurrentQuiz(timedOut = true)
                    break
                }
                delay(200L)
            }
        }
    }

    private fun persistActiveOfficialDraft(nowMillis: Long = System.currentTimeMillis()) {
        val session = _quizSession.value
        val tournament = session.tournament ?: return
        if (session.practiceMode || session.submittedSummary != null) return
        val answersList = tournament.questions.indices.map { idx ->
            session.selectedAnswers[idx] ?: -1
        }
        draftStore.saveDraft(
            ActiveTournamentDraft(
                uid = currentUid,
                dateKey = tournament.dateKey,
                title = tournament.title,
                theme = tournament.theme,
                startedAtMillis = sprintStartMarkMillis.takeIf { it > 0L } ?: nowMillis,
                lastUpdatedAtMillis = nowMillis,
                questions = tournament.questions,
                selectedAnswers = answersList
            )
        )
    }

    fun selectAnswer(questionIndex: Int, optionIndex: Int) {
        val current = _quizSession.value
        if (current.submittedSummary != null || current.submitting) return
        val updated = current.selectedAnswers.toMutableMap()
        if (updated[questionIndex] == optionIndex) {
            updated.remove(questionIndex)
        } else {
            updated[questionIndex] = optionIndex
        }
        _quizSession.value = current.copy(selectedAnswers = updated)
        persistActiveOfficialDraft()
    }

    fun clearAnswer(questionIndex: Int) {
        val current = _quizSession.value
        if (current.submittedSummary != null || current.submitting) return
        if (!current.selectedAnswers.containsKey(questionIndex)) return
        val updated = current.selectedAnswers.toMutableMap()
        updated.remove(questionIndex)
        _quizSession.value = current.copy(selectedAnswers = updated)
        persistActiveOfficialDraft()
    }

    fun navigateQuestion(index: Int) {
        val current = _quizSession.value
        val maxIdx = (current.tournament?.questions?.size ?: 1) - 1
        _quizSession.value = current.copy(currentIndex = index.coerceIn(0, maxIdx.coerceAtLeast(0)))
    }

    /**
     * Called when the student confirms exiting via Back or Close during an active official exam.
     * Immediately auto-submits all marked answers so far and ends today's tournament permanently.
     */
    fun quitAndSubmitOfficialQuiz() {
        val current = _quizSession.value
        if (current.practiceMode || current.tournament == null || current.submittedSummary != null) {
            closeQuizSession()
            return
        }
        submitCurrentQuiz(timedOut = false, endedEarlyByQuit = true)
    }

    /**
     * Called when the live exam anti-cheat monitor reaches the 3rd app-switch strike.
     * Logs a security alert for Admin review and immediately auto-submits the active exam.
     */
    fun autoSubmitQuizForAppSwitchViolation(warningsCount: Int) {
        val current = _quizSession.value
        if (current.practiceMode || current.tournament == null || current.submittedSummary != null || current.submitting) {
            return
        }
        val student = (studentProfileState.value as? UiState.Success)?.data
        val examLabel = current.paidTournamentConfig?.title ?: "Daily 8 PM Exam (${current.tournament.dateKey})"
        if (student != null) {
            viewModelScope.launch {
                securityAlertRepository.logStudentSecurityAlert(
                    uid = currentUid,
                    studentName = student.displayName.ifBlank { "Student" },
                    schoolName = student.schoolName,
                    district = student.district,
                    alertType = SecurityAlertType.EXAM_TAB_SWITCH_AUTOSUBMIT,
                    severity = SecurityAlertSeverity.MEDIUM,
                    summary = "Auto-submitted exam after $warningsCount app-switch strikes ($examLabel)",
                    details = "Student left the live exam screen $warningsCount times during $examLabel.",
                    dailyPointsSnapshot = if (student.dailyPointsDate == todayDateKey) student.dailyPointsEarned else 0L,
                    totalPointsSnapshot = student.rewardPoints,
                    dateKey = todayDateKey
                )
            }
        }
        submitCurrentQuiz(timedOut = false, endedEarlyByQuit = true)
    }

    /**
     * Reports a compromised device (rooted, debugger, hooking tool, or tampered APK) once per day
     * so Admins can review the account while Paid Exams & Cash/Reward redemptions stay locked.
     */
    fun reportDeviceIntegrityIfCompromised(student: StudentProfile) {
        val report = _deviceIntegrityReport.value
        if (!report.shouldLockSensitiveFeatures || integrityRiskReported) return
        integrityRiskReported = true
        viewModelScope.launch {
            securityAlertRepository.logStudentSecurityAlert(
                uid = currentUid,
                studentName = student.displayName.ifBlank { "Student" },
                schoolName = student.schoolName,
                district = student.district,
                alertType = SecurityAlertType.DEVICE_INTEGRITY_RISK,
                severity = SecurityAlertSeverity.HIGH,
                summary = "Compromised device blocked from Paid Exams & Payouts",
                details = report.summary,
                dailyPointsSnapshot = if (student.dailyPointsDate == todayDateKey) student.dailyPointsEarned else 0L,
                totalPointsSnapshot = student.rewardPoints,
                dateKey = todayDateKey,
                dedupeKey = "integrity_${currentUid}_${todayDateKey}"
            )
        }
    }

    fun submitCurrentQuiz(timedOut: Boolean = false, endedEarlyByQuit: Boolean = false) {
        val current = _quizSession.value
        val tournament = current.tournament ?: return
        if (current.submitting || current.submittedSummary != null) return

        timerJob?.cancel()
        val rawElapsed = if (sprintStartMonotonicMillis > 0L) {
            (SystemClock.elapsedRealtime() - sprintStartMonotonicMillis).coerceAtLeast(1000L)
        } else {
            (System.currentTimeMillis() - sprintStartMarkMillis).coerceAtLeast(1000L)
        }
        val finalDuration = if (current.practiceMode) {
            rawElapsed.coerceAtMost(PracticeTournamentRules.TIME_LIMIT_MILLIS)
        } else {
            rawElapsed.coerceAtMost(DailyExamRules.TIME_LIMIT_MILLIS)
        }

        val answersList = tournament.questions.indices.map { idx ->
            current.selectedAnswers[idx] ?: -1
        }

        if (current.practiceMode) {
            var correct = 0
            var wrong = 0
            var unanswered = 0
            tournament.questions.forEachIndexed { idx, q ->
                val chosen = answersList[idx]
                when {
                    chosen < 0 -> unanswered++
                    chosen == q.correctIndex -> correct++
                    else -> wrong++
                }
            }
            val attemptId = current.practiceSessionId
                ?: "prac_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val payload = PendingPracticeCredit(
                attemptId = attemptId,
                dateKey = todayDateKey,
                modeLabel = tournament.title.ifBlank { "சிறிய பயிற்சிப் போட்டி" },
                correctCount = correct,
                wrongCount = wrong,
                unansweredCount = unanswered,
                totalQuestions = tournament.questions.size,
                durationMillis = finalDuration
            )

            val netScore = PracticeTournamentRules.calculateNetScore(correctCount = correct, wrongCount = wrong)
            val passed = PracticeTournamentRules.isPassed(netScore)
            val earnedPoints = PracticeTournamentRules.rewardPointsForScore(netScore)

            viewModelScope.launch {
                _quizSession.value = current.copy(
                    submitting = true,
                    elapsedMillis = finalDuration,
                    remainingMillis = (PracticeTournamentRules.TIME_LIMIT_MILLIS - finalDuration).coerceAtLeast(0L),
                    errorMessage = null
                )
                val creditResult = repository.recordPracticeTournamentParticipation(
                    attemptId = payload.attemptId,
                    dateKey = payload.dateKey,
                    modeLabel = payload.modeLabel,
                    correctCount = payload.correctCount,
                    wrongCount = payload.wrongCount,
                    unansweredCount = payload.unansweredCount,
                    totalQuestions = payload.totalQuestions,
                    durationMillis = payload.durationMillis
                )
                creditResult.fold(
                    onSuccess = {
                        _quizSession.value = _quizSession.value.copy(
                            submitting = false,
                            pendingPracticeCredit = null,
                            submittedSummary = TournamentSubmitSummary(
                                score = netScore,
                                correctCount = correct,
                                wrongCount = wrong,
                                unansweredCount = unanswered,
                                totalQuestions = tournament.questions.size,
                                passed = passed,
                                rank = 1,
                                durationMillis = finalDuration,
                                pointsEarned = earnedPoints,
                                streakAfter = 0L,
                                timedOut = timedOut
                            )
                        )
                        awardDailyStreakBonusAutomatically(StreakSourceType.PRACTICE_TEST)
                    },
                    onFailure = { error ->
                        _quizSession.value = _quizSession.value.copy(
                            submitting = false,
                            pendingPracticeCredit = payload,
                            submittedSummary = TournamentSubmitSummary(
                                score = netScore,
                                correctCount = correct,
                                wrongCount = wrong,
                                unansweredCount = unanswered,
                                totalQuestions = tournament.questions.size,
                                passed = passed,
                                rank = 1,
                                durationMillis = finalDuration,
                                pointsEarned = 0L,
                                streakAfter = 0L,
                                timedOut = timedOut,
                                rewardCreditError = error.message
                                    ?: if (passed) {
                                        "+${PracticeTournamentRules.PASS_REWARD_POINTS} தேர்ச்சிப் புள்ளிகளைப் பதிவு செய்ய முடியவில்லை. மீண்டும் முயற்சிக்கவும்."
                                    } else {
                                        "பயிற்சித் தேர்வு முடிவைப் பதிவு செய்ய முடியவில்லை. மீண்டும் முயற்சிக்கவும்."
                                    }
                            )
                        )
                    }
                )
            }
            return
        }

        val profile = (studentProfileState.value as? UiState.Success)?.data
        if (profile == null) {
            _quizSession.value = current.copy(
                errorMessage = "மாணவர் சுயவிவரம் ஏற்றப்படவில்லை. மீண்டும் முயற்சிக்கவும்."
            )
            return
        }

        val paidConfig = current.paidTournamentConfig
        if (paidConfig != null) {
            val paidDuration = rawElapsed.coerceAtMost(paidConfig.timeLimitMillis)
            viewModelScope.launch {
                _quizSession.value = current.copy(
                    submitting = true,
                    elapsedMillis = paidDuration,
                    remainingMillis = (paidConfig.timeLimitMillis - paidDuration).coerceAtLeast(0L),
                    errorMessage = null
                )
                val result = paidTournamentRepository.submitPaidTournamentQuiz(
                    student = profile,
                    paidConfig = paidConfig,
                    paper = tournament,
                    selectedAnswers = answersList,
                    durationMillis = paidDuration,
                    timedOut = timedOut
                )
                result.fold(
                    onSuccess = { summary ->
                        _quizSession.value = _quizSession.value.copy(
                            submitting = false,
                            submittedSummary = summary
                        )
                        awardDailyStreakBonusAutomatically(StreakSourceType.PAID_TOURNAMENT)
                        if (paidConfig.evaluate().isResultDeclared) {
                            triggerPaidTournamentResultSettlement(paidConfig)
                        }
                    },
                    onFailure = { error ->
                        _quizSession.value = _quizSession.value.copy(
                            submitting = false,
                            errorMessage = error.message ?: "சிறப்புப் போட்டி முடிவைச் சமர்ப்பிக்க முடியவில்லை."
                        )
                    }
                )
            }
            return
        }

        viewModelScope.launch {
            _quizSession.value = current.copy(
                submitting = true,
                elapsedMillis = finalDuration,
                remainingMillis = (DailyExamRules.TIME_LIMIT_MILLIS - finalDuration).coerceAtLeast(0L),
                errorMessage = null
            )
            val result = repository.submitOfficialTournament(
                student = profile,
                tournament = tournament,
                selectedAnswers = answersList,
                durationMillis = finalDuration,
                timedOut = timedOut,
                endedEarlyByQuit = endedEarlyByQuit
            )
            result.fold(
                onSuccess = { summary ->
                    draftStore.clearDraft(currentUid)
                    _quizSession.value = _quizSession.value.copy(
                        submitting = false,
                        submittedSummary = summary
                    )
                    awardDailyStreakBonusAutomatically(StreakSourceType.DAILY_EXAM)
                    if (TournamentScheduleEngine.isResultDeclaredForDate(
                            dateKey = tournament.dateKey,
                            settings = tournamentSettings.value
                        )
                    ) {
                        triggerResultSettlementForDate(tournament.dateKey)
                    }
                },
                onFailure = { error ->
                    _quizSession.value = _quizSession.value.copy(
                        submitting = false,
                        errorMessage = error.message ?: "தேர்வு முடிவைச் சமர்ப்பிக்க முடியவில்லை."
                    )
                }
            )
        }
    }

    // --- EXTRA PAID TOURNAMENTS (MORNING 8 AM, AFTERNOON 3 PM & ADMIN SPECIALS) ---

    fun ensureTodayPaidTournamentsSeeded() {
        val dateKey = todayDateKey
        if (dateKey.isBlank()) return
        viewModelScope.launch {
            paidTournamentRepository.ensureDefaultDailyPaidTournaments(dateKey)
        }
    }

    fun retryPaidTournaments() {
        _paidTournamentsRetryNonce.value = _paidTournamentsRetryNonce.value + 1
        ensureTodayPaidTournamentsSeeded()
    }

    fun selectPaidTournamentForLeaderboard(tournamentId: String?) {
        _selectedPaidLeaderboardTournamentId.value = tournamentId
    }

    fun dismissPaidTournamentFeedback() {
        _paidTournamentFeedback.value = null
    }

    fun registerForPaidTournament(config: PaidTournamentConfig, onRegistered: () -> Unit = {}) {
        val tId = config.effectiveId
        if (_registeringPaidTournamentId.value != null || tId.isBlank()) return
        if (_deviceIntegrityReport.value.shouldLockSensitiveFeatures) {
            _paidTournamentFeedback.value = RewardFeedback(
                message = "பாதுகாப்புக் கட்டுப்பாடு: Root / மாற்றப்பட்ட சாதனத்தில் சிறப்புப் புள்ளிகள் போட்டிகள் தற்காலிகமாகப் பூட்டப்பட்டுள்ளன.",
                isError = true
            )
            return
        }
        val student = (studentProfileState.value as? UiState.Success)?.data
        if (student == null) {
            _paidTournamentFeedback.value = RewardFeedback(
                message = "மாணவர் சுயவிவரம் ஏற்றப்படவில்லை. மீண்டும் முயற்சிக்கவும்.",
                isError = true
            )
            return
        }
        viewModelScope.launch {
            _registeringPaidTournamentId.value = tId
            _paidTournamentFeedback.value = null
            val result = paidTournamentRepository.registerForPaidTournament(
                student = student,
                tournament = config
            )
            _registeringPaidTournamentId.value = null
            result.fold(
                onSuccess = { newBalance ->
                    _paidTournamentFeedback.value = RewardFeedback(
                        message = "✅ '${config.title}' போட்டியில் வெற்றிகரமாகப் பதிவு செய்யப்பட்டது! -${config.entryFeePoints} புள்ளிகள் கழிக்கப்பட்டது (உங்கள் இருப்பு: $newBalance புள்ளிகள்)."
                    )
                    onRegistered()
                },
                onFailure = { error ->
                    _paidTournamentFeedback.value = RewardFeedback(
                        message = error.message ?: "போட்டியில் பதிவு செய்ய முடியவில்லை.",
                        isError = true
                    )
                }
            )
        }
    }

    fun launchPaidTournament(config: PaidTournamentConfig, reviewOnly: Boolean = false) {
        val tId = config.effectiveId
        if (tId.isBlank()) return

        val myAttempts = (myPaidAttemptsState.value as? UiState.Success)?.data.orEmpty()
        val existingAttempt = myAttempts.firstOrNull { it.tournamentId == tId || it.docId == tId }
        if (!reviewOnly && existingAttempt != null) {
            launchPaidTournament(config = config, reviewOnly = true)
            return
        }

        if (!reviewOnly) {
            if (_deviceIntegrityReport.value.shouldLockSensitiveFeatures) {
                _paidTournamentFeedback.value = RewardFeedback(
                    message = "பாதுகாப்புக் கட்டுப்பாடு: Root / மாற்றப்பட்ட சாதனத்தில் சிறப்புத் தேர்வைத் தொடங்க முடியாது.",
                    isError = true
                )
                return
            }
            if (config.isCancelled) {
                _paidTournamentFeedback.value = RewardFeedback(
                    message = "இந்தப் போட்டி நிர்வாகியால் ரத்து செய்யப்பட்டுள்ளது. நுழைவுக் கட்டணப் புள்ளிகள் திருப்பி அளிக்கப்பட்டன.",
                    isError = true
                )
                return
            }
            val eval = config.evaluate()
            if (!eval.isExamOpen) {
                _paidTournamentFeedback.value = RewardFeedback(
                    message = "இந்த சிறப்புத் தேர்வு ${config.dateKey} அன்று ${config.formattedWindowRangeIst()} நேரத்தில் மட்டுமே திறக்கும்!",
                    isError = true
                )
                return
            }
            val myRegs = (paidRegistrationsState.value as? UiState.Success)?.data.orEmpty()
            val isRegistered = myRegs.any { it.tournamentId == tId && it.uid == currentUid && !it.refunded }
            if (!isRegistered) {
                _paidTournamentFeedback.value = RewardFeedback(
                    message = "தேர்வைத் தொடங்குவதற்கு முன்பு ${config.entryFeePoints} புள்ளிகள் செலுத்திப் பதிவு செய்யவும்.",
                    isError = true
                )
                return
            }
        }

        timerJob?.cancel()
        val limitMillis = config.timeLimitMillis
        viewModelScope.launch {
            _quizSession.value = QuizSessionState(
                active = true,
                reviewOnly = reviewOnly,
                practiceMode = false,
                paidTournamentConfig = config,
                loading = true,
                timeLimitMillis = limitMillis,
                remainingMillis = limitMillis
            )

            if (reviewOnly) {
                if (existingAttempt == null || existingAttempt.questions.isEmpty()) {
                    _quizSession.value = QuizSessionState(
                        active = true,
                        reviewOnly = true,
                        practiceMode = false,
                        paidTournamentConfig = config,
                        loading = false,
                        errorMessage = "இந்த சிறப்புப் போட்டியின் விடைத்தாள் விவரங்கள் கிடைக்கவில்லை."
                    )
                    return@launch
                }
                val reviewPaper = DailyTournament(
                    docId = "paid_${tId}_$currentUid",
                    dateKey = config.dateKey,
                    title = config.title,
                    theme = config.subtitle.ifBlank { "சிறப்புப் புள்ளிகள் போட்டி" },
                    questions = existingAttempt.questions,
                    createdByUid = currentUid
                )
                val answersMap = existingAttempt.selectedAnswers
                    .mapIndexedNotNull { idx, ans ->
                        val intAns = ans.toInt()
                        if (intAns >= 0) idx to intAns else null
                    }
                    .toMap()
                val passedFlag = existingAttempt.passed || existingAttempt.score >= config.passMark
                val rankInt = existingAttempt.rank.toInt().coerceAtLeast(1)
                val projectedPts = config.prizeForRank(rank = rankInt, passed = passedFlag)
                val isDeclared = config.evaluate().isResultDeclared
                val allocated = existingAttempt.pointsAllocated || existingAttempt.pointsEarned > 0L || isDeclared
                val effectiveEarned = when {
                    existingAttempt.pointsAllocated || existingAttempt.pointsEarned > 0L -> existingAttempt.pointsEarned
                    isDeclared -> projectedPts
                    else -> 0L
                }

                _quizSession.value = QuizSessionState(
                    active = true,
                    reviewOnly = true,
                    practiceMode = false,
                    paidTournamentConfig = config,
                    loading = false,
                    tournament = reviewPaper,
                    selectedAnswers = answersMap,
                    elapsedMillis = existingAttempt.durationMillis,
                    timeLimitMillis = limitMillis,
                    remainingMillis = (limitMillis - existingAttempt.durationMillis).coerceAtLeast(0L),
                    submittedSummary = TournamentSubmitSummary(
                        score = existingAttempt.score,
                        correctCount = existingAttempt.correctCount.toInt(),
                        wrongCount = existingAttempt.wrongCount.toInt(),
                        unansweredCount = existingAttempt.unansweredCount.toInt(),
                        totalQuestions = existingAttempt.totalQuestions.toInt(),
                        passed = passedFlag,
                        rank = rankInt,
                        durationMillis = existingAttempt.durationMillis,
                        pointsEarned = effectiveEarned,
                        projectedPoints = projectedPts,
                        pointsAllocated = allocated,
                        streakAfter = (studentProfileState.value as? UiState.Success)?.data?.currentStreak ?: 1L
                    )
                )
                return@launch
            }

            val paperResult = paidTournamentRepository.createPaidTournamentPaper(
                tournament = config,
                leagueRepository = repository
            )
            paperResult.fold(
                onSuccess = { paper ->
                    val startedNow = System.currentTimeMillis()
                    sprintStartMarkMillis = startedNow
                    _quizSession.value = QuizSessionState(
                        active = true,
                        practiceMode = false,
                        paidTournamentConfig = config,
                        loading = false,
                        tournament = paper,
                        timeLimitMillis = limitMillis,
                        remainingMillis = limitMillis
                    )
                    startExamTimer(
                        isOfficialCountdown = false,
                        timeLimitMillis = limitMillis,
                        startMarkMillis = startedNow
                    )
                },
                onFailure = { error ->
                    _quizSession.value = QuizSessionState(
                        active = true,
                        practiceMode = false,
                        paidTournamentConfig = config,
                        loading = false,
                        errorMessage = error.message ?: "சிறப்புப் போட்டி வினாக்களை ஏற்ற முடியவில்லை."
                    )
                }
            )
        }
    }

    private fun triggerPaidTournamentResultSettlement(config: PaidTournamentConfig) {
        val tId = config.effectiveId
        if (tId.isBlank() || tId in settledPaidTournamentsThisSession) return
        if (!inFlightPaidSettlements.add(tId)) return
        viewModelScope.launch {
            try {
                val res = paidTournamentRepository.settlePaidTournamentResult(config)
                res.onSuccess { outcome ->
                    settledPaidTournamentsThisSession.add(tId)
                    if (outcome != null && outcome.pointsAllocated > 0L) {
                        val worth = PrizeValuePolicy.formatRupeeWorth(outcome.pointsAllocated)
                        val msg = "🏆 '${config.title}' முடிவு வெளியானது! தரம் #${outcome.finalRank} • +${outcome.pointsAllocated} பரிசுப் புள்ளிகள் ($worth) உங்கள் கணக்கில் சேர்க்கப்பட்டது!"
                        _paidTournamentFeedback.value = RewardFeedback(message = msg)
                        _rewardFeedback.value = RewardFeedback(message = msg)
                    }
                }
            } finally {
                inFlightPaidSettlements.remove(tId)
            }
        }
    }

    private fun triggerCancelledPaidTournamentRefund(config: PaidTournamentConfig) {
        val tId = config.effectiveId
        if (tId.isBlank() || !inFlightPaidRefunds.add(tId)) return
        viewModelScope.launch {
            try {
                val res = paidTournamentRepository.refundCancelledRegistrationIfNeeded(tId)
                res.onSuccess { refundedPts ->
                    if (refundedPts > 0L) {
                        val msg = "ℹ️ '${config.title}' போட்டி ரத்து செய்யப்பட்டதால், உங்கள் நுழைவுக் கட்டணம் +$refundedPts புள்ளிகள் கணக்கில் திருப்பி அளிக்கப்பட்டது."
                        _paidTournamentFeedback.value = RewardFeedback(message = msg)
                        _rewardFeedback.value = RewardFeedback(message = msg)
                    }
                }
            } finally {
                inFlightPaidRefunds.remove(tId)
            }
        }
    }

    fun retryPracticeRewardCredit() {
        val current = _quizSession.value
        val payload = current.pendingPracticeCredit ?: return
        val existingSummary = current.submittedSummary ?: return
        if (current.submitting) return

        val netScore = PracticeTournamentRules.calculateNetScore(
            correctCount = payload.correctCount,
            wrongCount = payload.wrongCount
        )
        val earnedPoints = PracticeTournamentRules.rewardPointsForScore(netScore)

        viewModelScope.launch {
            _quizSession.value = current.copy(submitting = true)
            val result = repository.recordPracticeTournamentParticipation(
                attemptId = payload.attemptId,
                dateKey = payload.dateKey,
                modeLabel = payload.modeLabel,
                correctCount = payload.correctCount,
                wrongCount = payload.wrongCount,
                unansweredCount = payload.unansweredCount,
                totalQuestions = payload.totalQuestions,
                durationMillis = payload.durationMillis
            )
            result.fold(
                onSuccess = {
                    _quizSession.value = _quizSession.value.copy(
                        submitting = false,
                        pendingPracticeCredit = null,
                        submittedSummary = existingSummary.copy(
                            score = netScore,
                            passed = PracticeTournamentRules.isPassed(netScore),
                            pointsEarned = earnedPoints,
                            rewardCreditError = null
                        )
                    )
                    awardDailyStreakBonusAutomatically(StreakSourceType.PRACTICE_TEST)
                },
                onFailure = { error ->
                    _quizSession.value = _quizSession.value.copy(
                        submitting = false,
                        submittedSummary = existingSummary.copy(
                            rewardCreditError = error.message
                                ?: "+${PracticeTournamentRules.PASS_REWARD_POINTS} தேர்ச்சிப் புள்ளிகளைப் பதிவு செய்ய முடியவில்லை. மீண்டும் முயற்சிக்கவும்."
                        )
                    )
                }
            )
        }
    }

    fun closeQuizSession() {
        timerJob?.cancel()
        _quizSession.value = QuizSessionState()
    }

    // --- SAMACHEER KALVI PERFORMANCE STUDY GUIDE (DATA-DRIVEN) ---

    fun generateStudyGuide() {
        val student = (studentProfileState.value as? UiState.Success)?.data ?: return
        val rankedCats = student.categoryStats.entries.map { (cat, counts) ->
            val c = counts["correct"] ?: 0L
            val t = (counts["total"] ?: 1L).coerceAtLeast(1L)
            Triple(cat, c, (c * 100L / t).toInt())
        }.sortedBy { it.third }

        val weakest = rankedCats.firstOrNull()
        val strongest = rankedCats.lastOrNull()

        val plan = buildString {
            appendLine("• தினசரி தேர்வு நேரம்: தினமும் இரவு 8:00 – 8:15 (IST) நுழைவு நேரத்தில் 20 வினாக்களை 10 நிமிடத்திற்குள் எழுதி 12+ மதிப்பெண் பெறுங்கள்.")
            appendLine("• சிறிய பயிற்சிப் போட்டி: மற்ற நேரங்களில் விளம்பரம் பார்த்து 10 வினாக்கள் (5 நிமிடம்) பயிற்சிப் போட்டி விளையாடி ஒவ்வொரு முறையும் +1 புள்ளி வெல்லுங்கள்.")
            appendLine("• எதிர்மறை மதிப்பெண் உத்தி: உறுதி இல்லாத வினாக்களைத் தவிர்த்தால் (-0.25) மதிப்பெண் இழப்பைத் தடுக்கலாம்; ஒரு வினாவிற்கு அதிகபட்சம் 30 வினாடிகள் ஒதுக்குங்கள்.")
            if (weakest != null) {
                appendLine("• மேம்படுத்த வேண்டிய பாடநூல் பகுதி: ${weakest.first} (${weakest.third}% துல்லியம்). சமச்சீர் கல்வி வகுப்பு 6–12 பயிற்சிப் போட்டியில் இப்பகுதியை மீண்டும் பயிற்சி செய்யுங்கள்.")
            } else {
                appendLine("• தொடக்கப் பயிற்சி: வகுப்பு 6 முதல் 10 வரையிலான தமிழ் மற்றும் அறிவியல் பாடநூல் பயிற்சிப் போட்டிகளை முதலில் முடிக்கவும்.")
            }
            if (strongest != null && strongest.first != weakest?.first) {
                appendLine("• உங்கள் பலமான பகுதி: ${strongest.first} (${strongest.third}% துல்லியம்) — இதே வேகத்தைத் தொடர்ந்தால் முதல் 10 இடத்தில் 50 புள்ளிகள் வெல்லலாம்!")
            } else {
                append("• வேகத் தரவரிசை குறிப்பு: விரைவாக முடித்து சமர்ப்பிப்பவருக்கே முன்னுரிமை — தினமும் தொடர் (${student.currentStreak} நாட்கள்) பயிற்சி செய்யுங்கள்.")
            }
        }
        _coachState.value = CoachUiState.Success(plan.trim())
    }

    // --- REWARDS ---

    fun claimReward(item: RewardCatalogItem) {
        if (_deviceIntegrityReport.value.shouldLockSensitiveFeatures) {
            _rewardFeedback.value = RewardFeedback(
                message = "பாதுகாப்புக் கட்டுப்பாடு: Root / மாற்றப்பட்ட சாதனத்தில் பரிசு மற்றும் பணப் பரிசு பெறுவது பூட்டப்பட்டுள்ளது.",
                isError = true
            )
            return
        }
        val monthlyList = (monthlyLeaderboardState.value as? UiState.Success)?.data.orEmpty()
        val myMonthlyRank = monthlyList.indexOfFirst { it.uid == currentUid }
            .takeIf { it >= 0 }
            ?.plus(1)

        viewModelScope.launch {
            _claimingRewardId.value = item.id
            val result = repository.claimCatalogReward(item, currentMonthKey, myMonthlyRank)
            _claimingRewardId.value = null
            result.fold(
                onSuccess = { claim ->
                    _rewardFeedback.value = RewardFeedback(
                        message = "${claim.rewardTitle} வெற்றிகரமாகப் பெறப்பட்டது! குறியீடு: ${claim.claimCode}",
                        recentClaim = claim
                    )
                },
                onFailure = { error ->
                    _rewardFeedback.value = RewardFeedback(
                        message = error.message ?: "பரிசைப் பெற முடியவில்லை.",
                        isError = true
                    )
                }
            )
        }
    }

    fun claimCashPayout(
        pointsToRedeem: Long,
        upiId: String,
        onSuccess: () -> Unit = {}
    ) {
        if (_deviceIntegrityReport.value.shouldLockSensitiveFeatures) {
            _rewardFeedback.value = RewardFeedback(
                message = "பாதுகாப்புக் கட்டுப்பாடு: Root / மாற்றப்பட்ட சாதனத்தில் UPI பணப் பரிசு கோரிக்கை பூட்டப்பட்டுள்ளது.",
                isError = true
            )
            return
        }
        viewModelScope.launch {
            _claimingRewardId.value = "cash_payout"
            val result = repository.claimCashPayout(
                pointsToRedeem = pointsToRedeem,
                upiId = upiId,
                monthKey = currentMonthKey
            )
            _claimingRewardId.value = null
            result.fold(
                onSuccess = { claim ->
                    val amountLabel = PrizeValuePolicy.formatRupees(
                        claim.cashValueRupees ?: PrizeValuePolicy.pointsToRupees(claim.pointsCost)
                    )
                    _rewardFeedback.value = RewardFeedback(
                        message = "$amountLabel பணப் பரிசு கோரிக்கை பதிவு செய்யப்பட்டது! UPI: ${claim.payoutDestination.orEmpty()} • குறியீடு: ${claim.claimCode}",
                        recentClaim = claim
                    )
                    onSuccess()
                },
                onFailure = { error ->
                    _rewardFeedback.value = RewardFeedback(
                        message = error.message ?: "பணப் பரிசு கோரிக்கையைச் சமர்ப்பிக்க முடியவில்லை.",
                        isError = true
                    )
                }
            )
        }
    }

    fun dismissRewardFeedback() {
        _rewardFeedback.value = null
    }

    // --- DAILY STREAK & MILESTONE BONUS ---

    private fun awardDailyStreakBonusAutomatically(sourceType: String) {
        viewModelScope.launch {
            val result = repository.claimDailyStreakBonus(
                uid = currentUid,
                sourceType = sourceType
            )
            result.onSuccess { outcome ->
                if (outcome is StreakBonusClaimResult.Awarded) {
                    _streakFeedback.value = RewardFeedback(
                        message = buildStreakAwardedMessage(outcome)
                    )
                }
            }
        }
    }

    fun claimTodayStreakBonusIfEligible(sourceType: String) {
        if (_claimingStreakBonus.value) return
        viewModelScope.launch {
            _claimingStreakBonus.value = true
            val result = repository.claimDailyStreakBonus(
                uid = currentUid,
                sourceType = sourceType
            )
            _claimingStreakBonus.value = false
            result.fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        is StreakBonusClaimResult.Awarded -> {
                            _streakFeedback.value = RewardFeedback(
                                message = buildStreakAwardedMessage(outcome)
                            )
                        }
                        StreakBonusClaimResult.AlreadyClaimed -> {
                            _streakFeedback.value = RewardFeedback(
                                message = "இன்றைய தொடர் வெற்றி போனஸ் ஏற்கனவே சேர்க்கப்பட்டுவிட்டது."
                            )
                        }
                    }
                },
                onFailure = { error ->
                    _streakFeedback.value = RewardFeedback(
                        message = error.message ?: "தொடர் போனஸைப் பெற முடியவில்லை. மீண்டும் முயற்சிக்கவும்.",
                        isError = true
                    )
                }
            )
        }
    }

    fun dismissStreakFeedback() {
        _streakFeedback.value = null
    }

    private fun buildStreakAwardedMessage(outcome: StreakBonusClaimResult.Awarded): String {
        return if (outcome.milestoneBonus > 0L) {
            "🔥 ${outcome.streakDay} நாள் தொடர் + மைல்கல் போனஸ்! +${outcome.totalBonus} புள்ளிகள் (+${outcome.dailyBonus} தினசரி + ${outcome.milestoneBonus} மைல்கல்) சேர்க்கப்பட்டது!"
        } else {
            "🔥 ${outcome.streakDay} நாள் தொடர் போனஸ்! +${outcome.totalBonus} பரிசுப் புள்ளிகள் உங்கள் கணக்கில் சேர்க்கப்பட்டது!"
        }
    }

    // --- IN-APP FIRESTORE SUPPORT CHAT ("CHAT US") ---

    fun sendSupportMessage(topic: String, body: String, onSent: () -> Unit = {}) {
        if (_sendingSupportMessage.value) return
        val cleanBody = body.trim()
        if (cleanBody.isEmpty()) {
            _supportChatError.value = "தயவுசெய்து உங்கள் செய்தியை உள்ளிடவும்."
            return
        }
        viewModelScope.launch {
            _sendingSupportMessage.value = true
            _supportChatError.value = null
            val result = repository.sendSupportMessage(topic = topic, body = cleanBody)
            _sendingSupportMessage.value = false
            result.fold(
                onSuccess = { onSent() },
                onFailure = { error ->
                    _supportChatError.value = error.message ?: "செய்தியை அனுப்ப முடியவில்லை. மீண்டும் முயற்சிக்கவும்."
                }
            )
        }
    }

    fun dismissSupportChatError() {
        _supportChatError.value = null
    }

    // --- UPCOMING 8:00 PM TOURNAMENT LOBBY ---

    fun joinUpcomingTournamentLobby(onJoined: () -> Unit = {}) {
        if (_joiningLobby.value) return
        val student = (studentProfileState.value as? UiState.Success)?.data
        if (student == null) {
            _lobbyError.value = "மாணவர் சுயவிவரம் ஏற்றப்படவில்லை. மீண்டும் முயற்சிக்கவும்."
            return
        }
        val targetDateKey = scheduleState.value.upcomingTournamentDateKey
        viewModelScope.launch {
            _joiningLobby.value = true
            _lobbyError.value = null
            val result = repository.joinTournamentLobby(student = student, dateKey = targetDateKey)
            _joiningLobby.value = false
            result.fold(
                onSuccess = { onJoined() },
                onFailure = { error ->
                    _lobbyError.value = error.message ?: "போட்டி லாபியில் இணைய முடியவில்லை. மீண்டும் முயற்சிக்கவும்."
                }
            )
        }
    }

    fun retryLobby() {
        _lobbyRetryNonce.value = _lobbyRetryNonce.value + 1
    }

    fun dismissLobbyError() {
        _lobbyError.value = null
    }

    // --- REFERRAL REWARDS (+100 POINTS PER QUALIFIED FRIEND) ---

    fun syncReferralStateOnStartup(student: StudentProfile, emailHint: String?) {
        if (referralStartupSynced) return
        referralStartupSynced = true
        viewModelScope.launch {
            // 1. Register unique referral code & backfill legacy profiles if needed
            repository.ensureReferralCodeRegistered(student)

            // 2. Apply any optional referral code staged during Sign Up / Google welcome dialog
            val stagedCode = PendingReferralStore.peekPendingCode(
                context = appContext,
                uid = currentUid,
                email = emailHint
            )
            if (stagedCode != null) {
                PendingReferralStore.clearPendingCode(appContext)
                if (student.tournamentsCompleted == 0L && student.practiceTournamentsCompleted == 0L) {
                    val applyResult = repository.applyReferralCode(student = student, rawCode = stagedCode)
                    applyResult.fold(
                        onSuccess = { record ->
                            _referralFeedback.value = RewardFeedback(
                                message = "பரிந்துரை குறியீடு (${record.referralCode}) இணைக்கப்பட்டது! உங்கள் முதல் வினாடி வினாவை முடித்ததும் ${record.referrerName} அவர்களுக்கு +${ReferralPolicy.BONUS_POINTS} புள்ளிகள் கிடைக்கும்."
                            )
                        },
                        onFailure = { err ->
                            _referralFeedback.value = RewardFeedback(
                                message = (err.message ?: "பரிந்துரை குறியீட்டை இணைக்க முடியவில்லை.") +
                                    " முதல் வினாடி வினாவிற்கு முன்பு 'பரிந்துரை & சம்பாதி' பக்கத்தில் மீண்டும் உள்ளிடலாம்.",
                                isError = true
                            )
                        }
                    )
                }
            }

            // 3. Safety-net qualification if student already finished a quiz while offline
            if (student.tournamentsCompleted > 0L || student.practiceTournamentsCompleted > 0L) {
                repository.qualifyMyReferralIfPending()
            }
        }
    }

    fun applyReferralCode(rawCode: String, onSuccess: () -> Unit = {}) {
        if (_referralActionBusy.value) return
        val student = (studentProfileState.value as? UiState.Success)?.data
        if (student == null) {
            _referralFeedback.value = RewardFeedback(
                message = "மாணவர் சுயவிவரம் ஏற்றப்படவில்லை. மீண்டும் முயற்சிக்கவும்.",
                isError = true
            )
            return
        }
        viewModelScope.launch {
            _referralActionBusy.value = true
            _referralFeedback.value = null
            val result = repository.applyReferralCode(student = student, rawCode = rawCode)
            _referralActionBusy.value = false
            result.fold(
                onSuccess = { record ->
                    PendingReferralStore.clearPendingCode(appContext)
                    _referralFeedback.value = RewardFeedback(
                        message = "பரிந்துரை குறியீடு (${record.referralCode}) வெற்றிகரமாக இணைக்கப்பட்டது! உங்கள் முதல் வினாடி வினாவை முடித்ததும் ${record.referrerName} அவர்களுக்கு +${ReferralPolicy.BONUS_POINTS} புள்ளிகள் கிடைக்கும்."
                    )
                    onSuccess()
                },
                onFailure = { error ->
                    _referralFeedback.value = RewardFeedback(
                        message = error.message ?: "பரிந்துரை குறியீட்டைப் பயன்படுத்த முடியவில்லை.",
                        isError = true
                    )
                }
            )
        }
    }

    fun claimQualifiedReferral(referredUid: String) {
        if (_referralActionBusy.value || referredUid.isBlank()) return
        if (!inFlightReferralCredits.add(referredUid)) return
        viewModelScope.launch {
            _referralActionBusy.value = true
            try {
                val result = repository.creditQualifiedReferral(referredUid)
                result.fold(
                    onSuccess = { newBalance ->
                        val worth = PrizeValuePolicy.formatRupeeWorth(ReferralPolicy.BONUS_POINTS)
                        _referralFeedback.value = RewardFeedback(
                            message = "+${ReferralPolicy.BONUS_POINTS} பரிசுப் புள்ளிகள் ($worth) உங்கள் கணக்கில் சேர்க்கப்பட்டது! புதிய இருப்பு: $newBalance புள்ளிகள்."
                        )
                    },
                    onFailure = { error ->
                        _referralFeedback.value = RewardFeedback(
                            message = error.message ?: "பரிந்துரை புள்ளிகளைச் சேர்க்க முடியவில்லை. மீண்டும் முயற்சிக்கவும்.",
                            isError = true
                        )
                    }
                )
            } finally {
                _referralActionBusy.value = false
                inFlightReferralCredits.remove(referredUid)
            }
        }
    }

    fun dismissReferralFeedback() {
        _referralFeedback.value = null
    }

    private fun <T> unwrapFirestoreFlowError(error: Throwable, fallback: String): UiState<T> {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        return UiState.Error(rootError.message ?: fallback)
    }

    override fun onCleared() {
        persistActiveOfficialDraft()
        super.onCleared()
        timerJob?.cancel()
    }

    companion object {
        const val MAX_MONTH_HISTORY_OFFSET = 6
    }

    class Factory(
        private val context: Context,
        private val uid: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appCtx = context.applicationContext
            return GKLeagueViewModel(
                currentUid = uid,
                appContext = appCtx,
                repository = GKLeagueRepository(appCtx),
                adminRepository = AdminRepository(appCtx),
                paidTournamentRepository = PaidTournamentRepository(appCtx),
                institutionDirectoryRepository = InstitutionDirectoryRepository(appCtx),
                securityAlertRepository = SecurityAlertRepository(appCtx),
                draftStore = ActiveTournamentDraftStore(appCtx)
            ) as T
        }
    }
}
