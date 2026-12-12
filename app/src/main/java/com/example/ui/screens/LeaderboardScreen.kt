package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyExamRules
import com.example.data.DualRankedEntry
import com.example.data.InstitutionDirectoryEntry
import com.example.data.InstitutionDirectoryUtils
import com.example.data.InstitutionType
import com.example.data.LeaderboardFilterEngine
import com.example.data.LeaderboardFilterState
import com.example.data.LeagueTimeUtils
import com.example.data.MonthlyRanking
import com.example.data.TamilNaduDistricts
import com.example.data.TournamentScheduleEngine
import com.example.data.TournamentScheduleState
import com.example.data.TournamentSubmission
import com.example.ui.components.DualStateRankBadge
import com.example.ui.components.LeaderboardFilterBar
import com.example.ui.components.TournamentResultStatusBanner
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.PastelGradients
import com.example.ui.theme.PodiumBronze
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.PodiumSilver
import com.example.viewmodel.GKLeagueViewModel
import com.example.viewmodel.UiState

private data class IndexedMonthlyEntry(
    val rank: Int,
    val entry: MonthlyRanking
)

private data class IndexedDailyEntry(
    val rank: Int,
    val entry: TournamentSubmission
)

private data class PinnedRankSummary(
    val rankText: String,
    val title: String,
    val subtitle: String,
    val primaryMetric: String,
    val secondaryMetric: String,
    val statusNote: String,
    val isRanked: Boolean
)

@Composable
fun LeaderboardScreen(
    currentUid: String,
    todayDateKey: String,
    currentMonthKey: String,
    selectedMonthKey: String,
    selectedMonthOffset: Int,
    scheduleState: TournamentScheduleState = TournamentScheduleEngine.evaluate(),
    isAdmin: Boolean = false,
    onAdminEditLeaderboardEntry: ((entry: TournamentSubmission, displayRank: Int) -> Unit)? = null,
    top100CurrentMonthState: UiState<List<MonthlyRanking>>,
    dailyState: UiState<List<TournamentSubmission>>,
    monthlyState: UiState<List<MonthlyRanking>>,
    institutionDirectory: List<InstitutionDirectoryEntry> = emptyList(),
    onStepMonth: (deltaMonthsBack: Int) -> Unit,
    onRetryMonthly: () -> Unit,
    onRetryTop100: () -> Unit
) {
    // Default tab: 0 = Top 100 Current Month (முதல் 100), 1 = Monthly History (மாத வரலாறு), 2 = Daily Speed (இன்றைய வேகம்)
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedDistrict by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedInstitution by rememberSaveable { mutableStateOf<String?>(null) }
    var govtAspirantOnly by rememberSaveable { mutableStateOf(false) }

    val filterState = LeaderboardFilterState(
        selectedDistrict = selectedDistrict,
        selectedInstitution = selectedInstitution,
        govtAspirantOnly = govtAspirantOnly,
        searchQuery = searchQuery
    )
    val isFiltered = filterState.hasAnyFilter
    val clearAllFilters: () -> Unit = {
        searchQuery = ""
        selectedDistrict = null
        selectedInstitution = null
        govtAspirantOnly = false
    }

    val directoryIndex = remember(institutionDirectory) {
        LeaderboardFilterEngine.buildNameToDistrictIndex(institutionDirectory)
    }

    val currentMonthTitle = remember(currentMonthKey) {
        LeagueTimeUtils.prettyMonthForKey(currentMonthKey)
    }
    val monthTitle = remember(selectedMonthKey) {
        LeagueTimeUtils.prettyMonthForKey(selectedMonthKey)
    }
    val trimmedQuery = searchQuery.trim()
    val isSearching = trimmedQuery.isNotEmpty()

    val indexedMonthly = remember(monthlyState) {
        val list = (monthlyState as? UiState.Success)?.data.orEmpty()
        list.mapIndexed { idx, item -> IndexedMonthlyEntry(rank = idx + 1, entry = item) }
    }
    val filteredMonthly: List<DualRankedEntry<MonthlyRanking>> = remember(indexedMonthly, filterState, directoryIndex) {
        LeaderboardFilterEngine.applyFilters(
            rankedEntries = indexedMonthly.map { it.rank to it.entry },
            filter = filterState,
            directoryByNormalizedName = directoryIndex,
            studentNameOf = { it.studentName },
            schoolNameOf = { it.schoolName },
            districtOf = { it.district },
            institutionTypeOf = { it.institutionType }
        )
    }

    val indexedDaily = remember(dailyState) {
        val list = (dailyState as? UiState.Success)?.data.orEmpty()
        list.mapIndexed { idx, item -> IndexedDailyEntry(rank = idx + 1, entry = item) }
    }
    val filteredDaily: List<DualRankedEntry<TournamentSubmission>> = remember(indexedDaily, filterState, directoryIndex) {
        LeaderboardFilterEngine.applyFilters(
            rankedEntries = indexedDaily.map { it.rank to it.entry },
            filter = filterState,
            directoryByNormalizedName = directoryIndex,
            studentNameOf = { it.studentName },
            schoolNameOf = { it.schoolName },
            districtOf = { it.district },
            institutionTypeOf = { it.institutionType }
        )
    }

    val activeTabExtraInstitutions = remember(selectedTab, top100CurrentMonthState, indexedMonthly, indexedDaily, directoryIndex) {
        val pairs: List<Triple<String, String?, String?>> = when (selectedTab) {
            0 -> (top100CurrentMonthState as? UiState.Success)?.data.orEmpty()
                .map { Triple(it.schoolName, it.district, it.institutionType) }
            1 -> indexedMonthly.map { Triple(it.entry.schoolName, it.entry.district, it.entry.institutionType) }
            else -> indexedDaily.map { Triple(it.entry.schoolName, it.entry.district, it.entry.institutionType) }
        }
        pairs.mapNotNull { (school, dist, type) ->
            val clean = school.trim()
            if (clean.length < 2 || InstitutionType.isGovtAspirant(type, clean)) return@mapNotNull null
            val resolvedDist = LeaderboardFilterEngine.resolveDistrict(dist, clean, directoryIndex).ifBlank { "Chennai" }
            InstitutionDirectoryEntry(
                institutionId = InstitutionDirectoryUtils.buildInstitutionId(resolvedDist, clean),
                name = clean,
                type = type ?: InstitutionType.SCHOOL,
                district = resolvedDist,
                normalizedKey = InstitutionDirectoryUtils.buildNormalizedKey(resolvedDist, clean),
                verified = false
            )
        }
    }

    val isResultDeclaredToday = scheduleState.isResultDeclaredToday
    val resultTimeLabel = scheduleState.settings.formattedResultTimeIst()

    val pinnedSummary = remember(
        selectedTab,
        indexedMonthly,
        filteredMonthly,
        indexedDaily,
        filteredDaily,
        isFiltered,
        currentUid,
        selectedMonthOffset,
        monthTitle,
        isResultDeclaredToday,
        resultTimeLabel
    ) {
        if (selectedTab == 1) {
            val myRow = indexedMonthly.firstOrNull { it.entry.uid == currentUid }
            val myFilteredRow = if (isFiltered) filteredMonthly.firstOrNull { it.item.uid == currentUid } else null
            if (myRow != null) {
                val thirdPlaceScore = indexedMonthly.getOrNull(2)?.entry?.monthlyScore
                val gapNote = when {
                    myRow.rank <= 3 -> "முதல் 3 வெற்றியாளர் சான்றிதழ் பட்டியலில் உள்ளீர்கள்!"
                    thirdPlaceScore != null -> {
                        val needed = (thirdPlaceScore - myRow.entry.monthlyScore + 1L).coerceAtLeast(1L)
                        "முதல் 3 இடத்திற்கு இன்னும் $needed புள்ளிகள் தேவை"
                    }
                    else -> "தினசரி தேர்வுகளில் பங்கேற்று தரவரிசையை உயர்த்துங்கள்"
                }
                val displayRankText = if (myFilteredRow != null) "#${myFilteredRow.filteredRank}" else "#${myRow.rank}"
                val rankTitle = if (myFilteredRow != null) {
                    "எனது தரவரிசை • மாநிலம் #${myRow.rank}"
                } else {
                    "எனது மாதாந்திர தரவரிசை • ${myRow.entry.studentName}"
                }
                PinnedRankSummary(
                    rankText = displayRankText,
                    title = rankTitle,
                    subtitle = "${myRow.entry.tournamentsPlayed} தேர்வுகள் • மொத்த நேரம் ${LeagueTimeUtils.formatCompactDuration(myRow.entry.totalDurationMillis)}",
                    primaryMetric = "${myRow.entry.monthlyScore} புள்ளி",
                    secondaryMetric = when {
                        myFilteredRow != null -> "வடிகட்டி #${myFilteredRow.filteredRank}"
                        myRow.rank <= 3 -> "முதல் 3 இடம்"
                        else -> "இடம் #${myRow.rank}"
                    },
                    statusNote = gapNote,
                    isRanked = true
                )
            } else {
                PinnedRankSummary(
                    rankText = "—",
                    title = "எனது மாதாந்திர தரவரிசை ($monthTitle)",
                    subtitle = if (selectedMonthOffset == 0) {
                        "இந்த மாதம் இன்னும் தினசரி தேர்வில் பங்கேற்கவில்லை"
                    } else {
                        "$monthTitle மாதத்தில் உங்கள் போட்டிப் பதிவு இல்லை"
                    },
                    primaryMetric = "0 புள்ளி",
                    secondaryMetric = "தரவரிசை இல்லை",
                    statusNote = if (selectedMonthOffset == 0) {
                        "இன்றைய 20 வினா தேர்வை எழுதி மாதாந்திர பட்டியலில் இணையுங்கள்"
                    } else {
                        "நடப்பு மாதத்திற்குத் திரும்பி இன்றைய தேர்வில் பங்கேற்கவும்"
                    },
                    isRanked = false
                )
            }
        } else {
            val myDaily = indexedDaily.firstOrNull { it.entry.uid == currentUid }
            val myFilteredDaily = if (isFiltered) filteredDaily.firstOrNull { it.item.uid == currentUid } else null
            if (myDaily != null) {
                val passed = myDaily.entry.passed || DailyExamRules.isPassed(myDaily.entry.score)
                val tierPoints = DailyExamRules.rewardPointsForRank(myDaily.rank, passed)
                val allocated = isResultDeclaredToday || myDaily.entry.pointsAllocated || myDaily.entry.pointsEarned > 0L
                val effectivePts = if (myDaily.entry.pointsAllocated || myDaily.entry.pointsEarned > 0L) {
                    myDaily.entry.pointsEarned
                } else {
                    tierPoints
                }
                val displayRankText = if (myFilteredDaily != null) "#${myFilteredDaily.filteredRank}" else "#${myDaily.rank}"
                PinnedRankSummary(
                    rankText = displayRankText,
                    title = when {
                        myFilteredDaily != null -> "எனது தரவரிசை • மாநிலம் #${myDaily.rank}"
                        allocated -> "இன்றைய இறுதித் தரவரிசை • ${myDaily.entry.studentName}"
                        else -> "இன்றைய நேரலைத் தரவரிசை • ${myDaily.entry.studentName}"
                    },
                    subtitle = "${if (passed) "தேர்ச்சி" else "தோல்வி"} • நேரம் ${LeagueTimeUtils.formatStopwatch(myDaily.entry.durationMillis)}",
                    primaryMetric = "${DailyExamRules.formatScore(myDaily.entry.score)}/${myDaily.entry.totalQuestions}",
                    secondaryMetric = when {
                        !passed -> "0 புள்ளி"
                        allocated -> "+$effectivePts புள்ளி ✓"
                        else -> "எதிர்பார்ப்பு +$tierPoints"
                    },
                    statusNote = when {
                        !passed -> "தேர்ச்சிக்கு 12/20 மதிப்பெண் தேவை"
                        allocated -> "அதிகாரப்பூர்வ முடிவு ($resultTimeLabel) வெளியாகி புள்ளிகள் வழங்கப்பட்டன"
                        else -> "இன்று $resultTimeLabel மணிக்கு இறுதித் தரவரிசைப்படி புள்ளிகள் கணக்கில் சேர்க்கப்படும்"
                    },
                    isRanked = true
                )
            } else {
                PinnedRankSummary(
                    rankText = "—",
                    title = "இன்றைய எனது தரவரிசை ($todayDateKey)",
                    subtitle = "இன்றைய 20 வினா தேர்வை இன்னும் சமர்ப்பிக்கவில்லை",
                    primaryMetric = "—/20",
                    secondaryMetric = "நிலுவையில்",
                    statusNote = "போட்டிப் பக்கத்தில் 10 நிமிடத் தேர்வை எழுதி $resultTimeLabel முடிவில் 50 புள்ளிகள் வரை வெல்லுங்கள்",
                    isRanked = false
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PastelGradients.ScreenBackdrop),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            // Top Controls Header (Minimal High-Contrast Monochrome)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "தரவரிசைப் பட்டியல்",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = when (selectedTab) {
                            0 -> "$currentMonthTitle • முதல் 100 மாணவர்கள் • Firestore நேரலை"
                            1 -> "$monthTitle மாதாந்திர சாம்பியன்ஷிப் • Firestore நேரலை"
                            else -> "தினசரி 20 வினா தேர்வு • $todayDateKey • தேர்ச்சி: 12"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Segmented Toggle: Top 100 Current Month (Default) | Monthly Archive | Daily Speed
                val segColors = SegmentedButtonDefaults.colors(
                    activeContainerColor = ArenaNavyDeep,
                    activeContentColor = Color.White,
                    activeBorderColor = ArenaNavyDeep,
                    inactiveContainerColor = MaterialTheme.colorScheme.surface,
                    inactiveContentColor = MaterialTheme.colorScheme.onSurface,
                    inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        colors = segColors,
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                        modifier = Modifier.testTag("leaderboard_tab_top100")
                    ) {
                        Text(
                            text = stringResource(R.string.leaderboard_top100),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        colors = segColors,
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                        modifier = Modifier.testTag("leaderboard_tab_monthly")
                    ) {
                        Text(
                            text = stringResource(R.string.leaderboard_monthly),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SegmentedButton(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        colors = segColors,
                        shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                        modifier = Modifier.testTag("leaderboard_tab_daily")
                    ) {
                        Text(
                            text = stringResource(R.string.leaderboard_daily),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Month Switcher (Monthly archive tab only: current & up to 6 past months)
                AnimatedVisibility(
                    visible = selectedTab == 1,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    MonthSwitcherBar(
                        monthTitle = monthTitle,
                        isCurrentMonth = selectedMonthOffset == 0,
                        canGoPrevious = selectedMonthOffset < GKLeagueViewModel.MAX_MONTH_HISTORY_OFFSET,
                        canGoNext = selectedMonthOffset > 0,
                        onPreviousMonth = { onStepMonth(1) },
                        onNextMonth = { onStepMonth(-1) }
                    )
                }

                // Minimal Search by Student or School Name
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it.take(60) },
                    placeholder = {
                        Text(
                            text = "மாணவர் அல்லது பள்ளி பெயர் தேடு…",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "தேடு",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (isSearching) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("leaderboard_clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "தேடலை நீக்கு"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = ArenaNavyDeep,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("leaderboard_search_input")
                )

                // District + School/College + Government Exam Aspirant Filters (shared across all 3 tabs)
                val activeCounts: Pair<Int, Int>? = when (selectedTab) {
                    1 -> if (monthlyState is UiState.Success) filteredMonthly.size to indexedMonthly.size else null
                    2 -> if (dailyState is UiState.Success) filteredDaily.size to indexedDaily.size else null
                    else -> null
                }
                LeaderboardFilterBar(
                    filterState = filterState,
                    directory = institutionDirectory,
                    extraInstitutions = activeTabExtraInstitutions,
                    shownCount = activeCounts?.first,
                    totalCount = activeCounts?.second,
                    testTagPrefix = "leaderboard_filter",
                    onFilterChange = { updated ->
                        selectedDistrict = updated.selectedDistrict
                        selectedInstitution = updated.selectedInstitution
                        govtAspirantOnly = updated.govtAspirantOnly
                    }
                )
            }

            if (selectedTab == 0) {
                Top100MonthlyLeaderboardComponent(
                    currentUid = currentUid,
                    currentMonthKey = currentMonthKey,
                    top100State = top100CurrentMonthState,
                    searchQuery = searchQuery,
                    filterState = filterState,
                    institutionDirectory = institutionDirectory,
                    onClearSearch = clearAllFilters,
                    onRetry = onRetryTop100,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            } else {
                // Scrollable Rankings List (Monthly Archive & Daily Speed)
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (selectedTab == 2) {
                        item {
                            TournamentResultStatusBanner(
                                scheduleState = scheduleState,
                                testTagPrefix = "daily_leaderboard_result_status"
                            )
                        }
                    }

                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (selectedTab == 1) Icons.Filled.WorkspacePremium else Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (selectedTab == 1) {
                                        "மாதாந்திர வெற்றியாளர்கள்: $monthTitle மாதத்தில் அதிக புள்ளிகள் & விரைவான நேரத்தில் முதல் 3 இடங்களைப் பிடிக்கும் மாணவர்கள் சான்றிதழ் பெறுவர்."
                                    } else {
                                        "பரிசு விதி (தேர்ச்சி ≥ 12 • முடிவு நேரம்: $resultTimeLabel): 1–10 இடம் = 50 புள்ளி • 11–20 = 20 • 21–30 = 10 • பிற தேர்ச்சி = 5 • தோல்வி = 0."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (selectedTab == 1) {
                    when (monthlyState) {
                        is UiState.Loading -> {
                            item { LeaderboardLoadingPlaceholder() }
                        }
                        is UiState.Error -> {
                            item {
                                LeaderboardErrorCard(
                                    message = monthlyState.message,
                                    onRetry = onRetryMonthly
                                )
                            }
                        }
                        is UiState.Success -> {
                            if (indexedMonthly.isEmpty()) {
                                item {
                                    LeaderboardEmptyState(
                                        title = if (selectedMonthOffset == 0) {
                                            "மாதாந்திர போட்டி இப்போது தொடங்கியது"
                                        } else {
                                            "$monthTitle மாதப் பதிவுகள் இல்லை"
                                        },
                                        subtitle = if (selectedMonthOffset == 0) {
                                            "$monthTitle மாதம் முழுவதும் தினசரி தேர்வுகளில் தேர்ச்சி பெற்று மாதாந்திர வெற்றியாளர் மேடையில் இடம் பிடியுங்கள்!"
                                        } else {
                                            "இந்த மாதத்திற்கான தரவரிசைப் பதிவுகள் எதுவும் Firestore-இல் இல்லை."
                                        }
                                    )
                                }
                            } else if (filteredMonthly.isEmpty()) {
                                item {
                                    LeaderboardSearchEmptyState(
                                        query = trimmedQuery.ifBlank {
                                            selectedDistrict?.let { TamilNaduDistricts.tamilLabelFor(it) }
                                                ?: selectedInstitution
                                                ?: if (govtAspirantOnly) "அரசுத் தேர்வு" else "வடிகட்டி"
                                        },
                                        onClearSearch = clearAllFilters
                                    )
                                }
                            } else {
                                if (!isFiltered) {
                                    item {
                                        PodiumRow(
                                            first = indexedMonthly.getOrNull(0)?.entry?.let {
                                                PodiumEntry(
                                                    name = it.studentName,
                                                    primary = "${it.monthlyScore} புள்ளி",
                                                    secondary = "${it.tournamentsPlayed} தேர்வு"
                                                )
                                            },
                                            second = indexedMonthly.getOrNull(1)?.entry?.let {
                                                PodiumEntry(
                                                    name = it.studentName,
                                                    primary = "${it.monthlyScore} புள்ளி",
                                                    secondary = "${it.tournamentsPlayed} தேர்வு"
                                                )
                                            },
                                            third = indexedMonthly.getOrNull(2)?.entry?.let {
                                                PodiumEntry(
                                                    name = it.studentName,
                                                    primary = "${it.monthlyScore} புள்ளி",
                                                    secondary = "${it.tournamentsPlayed} தேர்வு"
                                                )
                                            }
                                        )
                                    }
                                }

                                items(
                                    items = filteredMonthly,
                                    key = { dual -> dual.item.docId.ifBlank { "${dual.item.uid}_${dual.overallStateRank}" } }
                                ) { dual ->
                                    val item = dual.item
                                    val displayRank = if (isFiltered) dual.filteredRank else dual.overallStateRank
                                    val isMe = item.uid == currentUid
                                    val resolvedDist = LeaderboardFilterEngine.resolveDistrict(
                                        explicitDistrict = item.district,
                                        schoolName = item.schoolName,
                                        directoryByNormalizedName = directoryIndex
                                    )
                                    val schoolLine = listOfNotNull(
                                        item.schoolName.takeIf { it.isNotBlank() },
                                        TamilNaduDistricts.tamilLabelFor(resolvedDist).takeIf { it.isNotBlank() }
                                    ).joinToString(" • ")
                                    LeaderboardRowCard(
                                        rank = displayRank,
                                        overallStateRank = dual.overallStateRank,
                                        showStateRankPill = isFiltered,
                                        name = item.studentName,
                                        school = schoolLine,
                                        metaLine = "${item.tournamentsPlayed} தேர்வுகள் • நேரம் ${LeagueTimeUtils.formatCompactDuration(item.totalDurationMillis)}",
                                        primaryMetric = "${item.monthlyScore} புள்ளி",
                                        secondaryMetric = if (dual.overallStateRank <= 3) "வெற்றியாளர்" else "போட்டியாளர்",
                                        isCurrentUser = isMe
                                    )
                                }
                            }
                        }
                    }
                } else {
                    when (dailyState) {
                        is UiState.Loading -> {
                            item { LeaderboardLoadingPlaceholder() }
                        }
                        is UiState.Error -> {
                            item { LeaderboardErrorCard(message = dailyState.message) }
                        }
                        is UiState.Success -> {
                            if (indexedDaily.isEmpty()) {
                                item {
                                    LeaderboardEmptyState(
                                        title = "இன்று இதுவரை சமர்ப்பிப்புகள் இல்லை",
                                        subtitle = "போட்டிப் பக்கத்தில் 20 வினா நேரத் தேர்வை எழுதி 12+ மதிப்பெண் பெற்று 50 புள்ளிகள் வெல்லுங்கள்!"
                                    )
                                }
                            } else if (filteredDaily.isEmpty()) {
                                item {
                                    LeaderboardSearchEmptyState(
                                        query = trimmedQuery.ifBlank {
                                            selectedDistrict?.let { TamilNaduDistricts.tamilLabelFor(it) }
                                                ?: selectedInstitution
                                                ?: if (govtAspirantOnly) "அரசுத் தேர்வு" else "வடிகட்டி"
                                        },
                                        onClearSearch = clearAllFilters
                                    )
                                }
                            } else {
                                if (!isFiltered) {
                                    item {
                                        PodiumRow(
                                            first = indexedDaily.getOrNull(0)?.entry?.let {
                                                val passed = it.passed || DailyExamRules.isPassed(it.score)
                                                val pts = DailyExamRules.rewardPointsForRank(1, passed)
                                                val allocated = isResultDeclaredToday || it.pointsAllocated || it.pointsEarned > 0L
                                                PodiumEntry(
                                                    name = it.studentName,
                                                    primary = "${DailyExamRules.formatScore(it.score)}/${it.totalQuestions}",
                                                    secondary = if (!passed) "0 புள்ளி" else if (allocated) "+$pts புள்ளி ✓" else "எதிர்பார்ப்பு +$pts"
                                                )
                                            },
                                            second = indexedDaily.getOrNull(1)?.entry?.let {
                                                val passed = it.passed || DailyExamRules.isPassed(it.score)
                                                val pts = DailyExamRules.rewardPointsForRank(2, passed)
                                                val allocated = isResultDeclaredToday || it.pointsAllocated || it.pointsEarned > 0L
                                                PodiumEntry(
                                                    name = it.studentName,
                                                    primary = "${DailyExamRules.formatScore(it.score)}/${it.totalQuestions}",
                                                    secondary = if (!passed) "0 புள்ளி" else if (allocated) "+$pts புள்ளி ✓" else "எதிர்பார்ப்பு +$pts"
                                                )
                                            },
                                            third = indexedDaily.getOrNull(2)?.entry?.let {
                                                val passed = it.passed || DailyExamRules.isPassed(it.score)
                                                val pts = DailyExamRules.rewardPointsForRank(3, passed)
                                                val allocated = isResultDeclaredToday || it.pointsAllocated || it.pointsEarned > 0L
                                                PodiumEntry(
                                                    name = it.studentName,
                                                    primary = "${DailyExamRules.formatScore(it.score)}/${it.totalQuestions}",
                                                    secondary = if (!passed) "0 புள்ளி" else if (allocated) "+$pts புள்ளி ✓" else "எதிர்பார்ப்பு +$pts"
                                                )
                                            }
                                        )
                                    }
                                }

                                items(
                                    items = filteredDaily,
                                    key = { dual -> dual.item.docId.ifBlank { "${dual.item.uid}_${dual.overallStateRank}" } }
                                ) { dual ->
                                    val item = dual.item
                                    val displayRank = if (isFiltered) dual.filteredRank else dual.overallStateRank
                                    val stateRank = dual.overallStateRank
                                    val isMe = item.uid == currentUid
                                    val passed = item.passed || DailyExamRules.isPassed(item.score)
                                    // Reward points always follow overall state rank
                                    val tierPoints = DailyExamRules.rewardPointsForRank(stateRank, passed)
                                    val allocated = isResultDeclaredToday || item.pointsAllocated || item.pointsEarned > 0L
                                    val effectivePts = if (item.pointsAllocated || item.pointsEarned > 0L) item.pointsEarned else tierPoints
                                    val resolvedDist = LeaderboardFilterEngine.resolveDistrict(
                                        explicitDistrict = item.district,
                                        schoolName = item.schoolName,
                                        directoryByNormalizedName = directoryIndex
                                    )
                                    val schoolLine = listOfNotNull(
                                        item.schoolName.takeIf { it.isNotBlank() },
                                        TamilNaduDistricts.tamilLabelFor(resolvedDist).takeIf { it.isNotBlank() }
                                    ).joinToString(" • ")
                                    LeaderboardRowCard(
                                        rank = displayRank,
                                        overallStateRank = stateRank,
                                        showStateRankPill = isFiltered,
                                        name = item.studentName,
                                        school = schoolLine,
                                        metaLine = "${if (passed) "தேர்ச்சி" else "தோல்வி"} • நேரம் ${LeagueTimeUtils.formatStopwatch(item.durationMillis)}",
                                        primaryMetric = "${DailyExamRules.formatScore(item.score)}/${item.totalQuestions}",
                                        secondaryMetric = when {
                                            !passed -> "0 புள்ளி"
                                            allocated -> "+$effectivePts புள்ளி ✓"
                                            else -> "எதிர்பார்ப்பு +$tierPoints"
                                        },
                                        isCurrentUser = isMe,
                                        isFail = !passed,
                                        showAdminEdit = isAdmin && onAdminEditLeaderboardEntry != null,
                                        onAdminEdit = onAdminEditLeaderboardEntry?.let { cb -> { cb(item, stateRank) } }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

                // Pinned "My Monthly Rank" / "My Daily Rank" Card — Always visible without overlapping list rows
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                PinnedMyRankCard(
                    summary = pinnedSummary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun MonthSwitcherBar(
    monthTitle: String,
    isCurrentMonth: Boolean,
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard_month_switcher")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onPreviousMonth,
                enabled = canGoPrevious,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("leaderboard_prev_month_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "முந்தைய மாதம்",
                    tint = if (canGoPrevious) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = ArenaNavyDeep,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (isCurrentMonth) {
                    Surface(
                        color = ArenaNavyDeep,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "நடப்பு",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onNextMonth,
                enabled = canGoNext,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("leaderboard_next_month_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "அடுத்த மாதம்",
                    tint = if (canGoNext) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant
                )
            }
        }
    }
}

@Composable
private fun PinnedMyRankCard(
    summary: PinnedRankSummary,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.Transparent,
        contentColor = Color.White,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.testTag("pinned_my_rank_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PastelGradients.HeroBanner)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = summary.rankText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = ArenaNavyDeep
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = summary.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = summary.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = summary.primaryMetric,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = summary.secondaryMetric,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (summary.isRanked) Icons.Filled.EmojiEvents else Icons.Filled.Timer,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = summary.statusNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private data class PodiumEntry(
    val name: String,
    val primary: String,
    val secondary: String
)

@Composable
private fun PodiumRow(
    first: PodiumEntry?,
    second: PodiumEntry?,
    third: PodiumEntry?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        PodiumColumn(
            modifier = Modifier.weight(1f),
            rank = 2,
            entry = second,
            heightDp = 114
        )
        PodiumColumn(
            modifier = Modifier.weight(1.12f),
            rank = 1,
            entry = first,
            heightDp = 138
        )
        PodiumColumn(
            modifier = Modifier.weight(1f),
            rank = 3,
            entry = third,
            heightDp = 100
        )
    }
}

@Composable
private fun PodiumColumn(
    modifier: Modifier,
    rank: Int,
    entry: PodiumEntry?,
    heightDp: Int
) {
    val isFirst = rank == 1
    val badgeBg = when (rank) {
        1 -> Color.White
        2 -> PodiumSilver
        else -> PodiumBronze
    }
    val badgeFg = if (isFirst) PodiumGold else Color.White
    val borderTint = when (rank) {
        1 -> PodiumGold
        2 -> PodiumSilver.copy(alpha = 0.45f)
        else -> PodiumBronze.copy(alpha = 0.45f)
    }

    Card(
        modifier = modifier.height(heightDp.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isFirst) Color.Transparent else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (isFirst) 1.5.dp else 1.dp,
            color = borderTint
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isFirst) Modifier.background(PastelGradients.GoldChampionBrush)
                    else Modifier
                )
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = badgeBg,
                shape = CircleShape,
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "#$rank",
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = entry?.name?.substringBefore(" ") ?: "காலி",
                style = MaterialTheme.typography.titleSmall,
                color = if (isFirst) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = entry?.primary ?: "—",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isFirst) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = entry?.secondary ?: "காத்திருக்கிறது",
                style = MaterialTheme.typography.labelSmall,
                color = if (isFirst) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LeaderboardRowCard(
    rank: Int,
    overallStateRank: Int = rank,
    showStateRankPill: Boolean = false,
    name: String,
    school: String,
    metaLine: String,
    primaryMetric: String,
    secondaryMetric: String,
    isCurrentUser: Boolean,
    isFail: Boolean = false,
    isPinnedRank: Boolean = false,
    showAdminEdit: Boolean = false,
    onAdminEdit: (() -> Unit)? = null
) {
    val rankBg = when {
        isFail -> MaterialTheme.colorScheme.errorContainer
        rank == 1 -> PodiumGold
        rank == 2 -> PodiumSilver
        rank == 3 -> PodiumBronze
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val rankFg = when {
        isFail -> MaterialTheme.colorScheme.onErrorContainer
        rank <= 3 -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrentUser) MaterialTheme.colorScheme.surfaceContainerLow
            else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (isCurrentUser) 2.dp else 1.dp,
            color = if (isCurrentUser) ArenaNavyDeep else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(if (isCurrentUser) "leaderboard_my_row" else "leaderboard_row_$rank")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(rankBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$rank",
                    style = MaterialTheme.typography.labelLarge,
                    color = rankFg,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isCurrentUser) FontWeight.Bold else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isCurrentUser) {
                        Surface(
                            color = ArenaNavyDeep,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "நீங்கள்",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (isPinnedRank) {
                        Surface(
                            color = ChampionshipGold.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "PINNED",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = ArenaNavyDeep,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                if (showStateRankPill) {
                    DualStateRankBadge(
                        overallStateRank = overallStateRank,
                        modifier = Modifier.testTag("leaderboard_state_rank_pill_$overallStateRank")
                    )
                }
                Text(
                    text = school,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isFail) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = primaryMetric,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isFail) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = secondaryMetric,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isFail) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (showAdminEdit && onAdminEdit != null) {
                IconButton(
                    onClick = onAdminEdit,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("leaderboard_row_${rank}_admin_edit_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit student leaderboard entry",
                        tint = ArenaNavyDeep,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaderboardLoadingPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun LeaderboardErrorCard(
    message: String,
    onRetry: (() -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            if (onRetry != null) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArenaNavyDeep,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("leaderboard_retry_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("மீண்டும் முயற்சி")
                }
            }
        }
    }
}

@Composable
private fun LeaderboardSearchEmptyState(
    query: String,
    onClearSearch: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = ArenaNavyDeep,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = "\"$query\" — பொருந்தும் மாணவர்கள் இல்லை",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = "வேறு மாணவர் பெயர் அல்லது பள்ளிப் பெயரைத் தேடவும்.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            OutlinedButton(
                onClick = onClearSearch,
                border = BorderStroke(1.dp, ArenaNavyDeep),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("leaderboard_reset_search_button")
            ) {
                Text("தேடலை நீக்கு", color = ArenaNavyDeep)
            }
        }
    }
}

@Composable
private fun LeaderboardEmptyState(title: String, subtitle: String) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Leaderboard,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(38.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
