package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.R
import com.example.data.DualRankedEntry
import com.example.data.InstitutionDirectoryEntry
import com.example.data.InstitutionType
import com.example.data.LeaderboardFilterEngine
import com.example.data.LeaderboardFilterState
import com.example.data.LeagueTimeUtils
import com.example.data.MonthlyRanking
import com.example.data.TamilNaduDistricts
import com.example.data.TournamentScoringEngine
import com.example.ui.components.DualStateRankBadge
import com.example.ui.components.LeaderboardFilterBar
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.DrawerSurfaceLight
import com.example.ui.theme.PastelGradients
import com.example.ui.theme.PodiumBronze
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.PodiumSilver
import com.example.viewmodel.UiState

private data class RankedMonthlyStudent(
    val rank: Int,
    val overallStateRank: Int,
    val student: MonthlyRanking
)

/**
 * Standalone full-screen wrapper displaying the Top 100 students for the current month
 * based on accumulated Firestore points (`monthly_rankings`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Top100MonthlyStudentsScreen(
    currentUid: String,
    currentMonthKey: String,
    top100State: UiState<List<MonthlyRanking>>,
    institutionDirectory: List<InstitutionDirectoryEntry> = emptyList(),
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val monthTitle = remember(currentMonthKey) {
        LeagueTimeUtils.prettyMonthForKey(currentMonthKey)
    }
    var selectedDistrict by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedInstitution by rememberSaveable { mutableStateOf<String?>(null) }
    var govtAspirantOnly by rememberSaveable { mutableStateOf(false) }
    val filterState = LeaderboardFilterState(
        selectedDistrict = selectedDistrict,
        selectedInstitution = selectedInstitution,
        govtAspirantOnly = govtAspirantOnly
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.top100_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$monthTitle • நடப்பு மாதம்",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("top100_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "பின்செல்"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("top100_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "புதுப்பி"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DrawerSurfaceLight,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(PastelGradients.ScreenBackdrop),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
            ) {
                LeaderboardFilterBar(
                    filterState = filterState,
                    directory = institutionDirectory,
                    testTagPrefix = "top100_standalone_filter",
                    onFilterChange = { updated ->
                        selectedDistrict = updated.selectedDistrict
                        selectedInstitution = updated.selectedInstitution
                        govtAspirantOnly = updated.govtAspirantOnly
                    },
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
                Top100MonthlyLeaderboardComponent(
                    currentUid = currentUid,
                    currentMonthKey = currentMonthKey,
                    top100State = top100State,
                    searchQuery = "",
                    filterState = filterState,
                    institutionDirectory = institutionDirectory,
                    onClearSearch = {
                        selectedDistrict = null
                        selectedInstitution = null
                        govtAspirantOnly = false
                    },
                    onRetry = onRetry,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Reusable Top 100 Current Month Students leaderboard component backed by live Firestore data.
 * Shows each student's rank (#1..#100), name, and total accumulated points for the current month.
 */
@Composable
fun Top100MonthlyLeaderboardComponent(
    currentUid: String,
    currentMonthKey: String,
    top100State: UiState<List<MonthlyRanking>>,
    searchQuery: String,
    filterState: LeaderboardFilterState = LeaderboardFilterState(),
    institutionDirectory: List<InstitutionDirectoryEntry> = emptyList(),
    onClearSearch: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val monthTitle = remember(currentMonthKey) {
        LeagueTimeUtils.prettyMonthForKey(currentMonthKey)
    }
    val effectiveFilter = remember(filterState, searchQuery) {
        filterState.copy(searchQuery = searchQuery.ifBlank { filterState.searchQuery })
    }
    val isFiltered = effectiveFilter.hasAnyFilter
    val directoryIndex = remember(institutionDirectory) {
        LeaderboardFilterEngine.buildNameToDistrictIndex(institutionDirectory)
    }

    val rankedTop100 = remember(top100State) {
        val raw = (top100State as? UiState.Success)?.data.orEmpty()
        raw.take(TournamentScoringEngine.TOP_MONTHLY_STUDENTS_LIMIT)
            .mapIndexed { idx, item ->
                RankedMonthlyStudent(rank = idx + 1, overallStateRank = idx + 1, student = item)
            }
    }

    val filteredTop100: List<DualRankedEntry<MonthlyRanking>> = remember(rankedTop100, effectiveFilter, directoryIndex) {
        LeaderboardFilterEngine.applyFilters(
            rankedEntries = rankedTop100.map { it.overallStateRank to it.student },
            filter = effectiveFilter,
            directoryByNormalizedName = directoryIndex,
            studentNameOf = { it.studentName },
            schoolNameOf = { it.schoolName },
            districtOf = { it.district },
            institutionTypeOf = { it.institutionType }
        )
    }

    val myOverallEntry = remember(rankedTop100, currentUid) {
        rankedTop100.firstOrNull { it.student.uid == currentUid }
    }
    val myFilteredEntry = remember(filteredTop100, currentUid) {
        filteredTop100.firstOrNull { it.item.uid == currentUid }
    }

    Column(modifier = modifier) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("top100_monthly_list"),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Current-month Top 100 Hero Summary Card
            item(key = "top100_hero_header") {
                Top100HeroHeaderCard(
                    monthTitle = monthTitle,
                    rankedCount = rankedTop100.size,
                    topPoints = rankedTop100.firstOrNull()?.student?.monthlyScore ?: 0L,
                    myRank = myOverallEntry?.rank,
                    onRefresh = onRetry
                )
            }

            when (top100State) {
                is UiState.Loading -> {
                    item(key = "top100_loading") {
                        Top100LoadingCard()
                    }
                }

                is UiState.Error -> {
                    item(key = "top100_error") {
                        Top100ErrorCard(
                            message = top100State.message,
                            onRetry = onRetry
                        )
                    }
                }

                is UiState.Success -> {
                    if (rankedTop100.isEmpty()) {
                        item(key = "top100_empty") {
                            Top100EmptyCard(monthTitle = monthTitle)
                        }
                    } else if (filteredTop100.isEmpty()) {
                        item(key = "top100_no_match") {
                            val activeLabel = buildString {
                                if (!effectiveFilter.selectedDistrict.isNullOrBlank()) {
                                    append(TamilNaduDistricts.tamilLabelFor(effectiveFilter.selectedDistrict))
                                }
                                if (effectiveFilter.govtAspirantOnly) {
                                    if (isNotEmpty()) append(" • ")
                                    append("அரசுத் தேர்வு")
                                } else if (!effectiveFilter.selectedInstitution.isNullOrBlank()) {
                                    if (isNotEmpty()) append(" • ")
                                    append(effectiveFilter.selectedInstitution)
                                }
                                if (effectiveFilter.searchQuery.isNotBlank()) {
                                    if (isNotEmpty()) append(" • ")
                                    append(effectiveFilter.searchQuery.trim())
                                }
                            }
                            Top100SearchEmptyCard(
                                query = activeLabel.ifBlank { "வடிகட்டி" },
                                onClear = onClearSearch
                            )
                        }
                    } else {
                        // Top 3 Spotlight Podium when not filtering
                        if (!isFiltered) {
                            item(key = "top100_podium") {
                                Top100PodiumRow(
                                    first = rankedTop100.getOrNull(0),
                                    second = rankedTop100.getOrNull(1),
                                    third = rankedTop100.getOrNull(2),
                                    currentUid = currentUid
                                )
                            }
                        }

                        // Table Column Header: Rank | Student Name | Total Points
                        item(key = "top100_column_header") {
                            Top100ColumnHeaderStrip(
                                shownCount = filteredTop100.size,
                                totalTopCount = rankedTop100.size,
                                isSearching = isFiltered
                            )
                        }

                        // Ranked Rows (#1 .. #100) with Dual Rank when filtered
                        items(
                            items = filteredTop100,
                            key = { "top100_${it.item.uid}_${it.overallStateRank}" }
                        ) { dual ->
                            val resolvedDist = LeaderboardFilterEngine.resolveDistrict(
                                explicitDistrict = dual.item.district,
                                schoolName = dual.item.schoolName,
                                directoryByNormalizedName = directoryIndex
                            )
                            Top100StudentRowCard(
                                rank = if (isFiltered) dual.filteredRank else dual.overallStateRank,
                                overallStateRank = dual.overallStateRank,
                                showStateRankPill = isFiltered,
                                student = dual.item,
                                districtTamil = TamilNaduDistricts.tamilLabelFor(resolvedDist).ifBlank { null },
                                isMe = dual.item.uid == currentUid
                            )
                        }
                    }
                }
            }

            item(key = "top100_bottom_spacer") {
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        // Pinned Current-Month Standing Footer
        if (top100State is UiState.Success) {
            Top100PinnedMyStandingBar(
                monthTitle = monthTitle,
                myEntry = myOverallEntry,
                myFilteredRank = if (isFiltered) myFilteredEntry?.filteredRank else null,
                hundredthScore = rankedTop100.getOrNull(TournamentScoringEngine.TOP_MONTHLY_STUDENTS_LIMIT - 1)?.student?.monthlyScore,
                thirdScore = rankedTop100.getOrNull(2)?.student?.monthlyScore
            )
        }
    }
}

@Composable
private fun Top100HeroHeaderCard(
    monthTitle: String,
    rankedCount: Int,
    topPoints: Long,
    myRank: Int?,
    onRefresh: () -> Unit
) {
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("top100_monthly_header")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PastelGradients.HeroBanner)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            Text(
                                text = "$monthTitle • நடப்பு மாதம் • நேரலை",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.top100_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "நடப்பு மாதத்தில் திரட்டிய மொத்த புள்ளிகளின் அடிப்படையில் சிறந்த 100 மாணவர்கள்",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }

                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("top100_header_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "முதல் 100 பட்டியலைப் புதுப்பி",
                        tint = Color.White
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroStatPill(
                    label = "பட்டியலில்",
                    value = "$rankedCount / 100",
                    modifier = Modifier.weight(1f)
                )
                HeroStatPill(
                    label = "முதலிடப் புள்ளி",
                    value = "$topPoints",
                    modifier = Modifier.weight(1f)
                )
                HeroStatPill(
                    label = "எனது இடம்",
                    value = if (myRank != null) "#$myRank" else "—",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.11f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun Top100PodiumRow(
    first: RankedMonthlyStudent?,
    second: RankedMonthlyStudent?,
    third: RankedMonthlyStudent?,
    currentUid: String
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("top100_podium_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PastelGradients.SoftCardWash)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.WorkspacePremium,
                    contentDescription = null,
                    tint = PodiumGold,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "நடப்பு மாத முதல் 3 வெற்றியாளர்கள்",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Top100PodiumSlot(
                    rank = 2,
                    entry = second,
                    accent = PodiumSilver,
                    isMe = second?.student?.uid == currentUid,
                    heightDp = 112,
                    modifier = Modifier.weight(1f)
                )
                Top100PodiumSlot(
                    rank = 1,
                    entry = first,
                    accent = PodiumGold,
                    isMe = first?.student?.uid == currentUid,
                    heightDp = 128,
                    modifier = Modifier.weight(1f)
                )
                Top100PodiumSlot(
                    rank = 3,
                    entry = third,
                    accent = PodiumBronze,
                    isMe = third?.student?.uid == currentUid,
                    heightDp = 104,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun Top100PodiumSlot(
    rank: Int,
    entry: RankedMonthlyStudent?,
    accent: Color,
    isMe: Boolean,
    heightDp: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (rank == 1) Color.Transparent else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isMe || rank == 1) 1.5.dp else 1.dp,
            color = if (rank == 1) PodiumGold else if (isMe) MaterialTheme.colorScheme.primary else accent.copy(alpha = 0.45f)
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.heightIn(min = heightDp.dp)
    ) {
        val textColor = if (rank == 1) Color.White else MaterialTheme.colorScheme.onSurface
        val subColor = if (rank == 1) Color.White.copy(alpha = 0.86f) else MaterialTheme.colorScheme.onSurfaceVariant

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = heightDp.dp)
                .then(
                    if (rank == 1) Modifier.background(PastelGradients.GoldChampionBrush)
                    else Modifier
                )
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = if (rank == 1) Color.White else accent,
                shape = CircleShape,
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "#$rank",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (rank == 1) PodiumGold else Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = entry?.student?.studentName ?: "—",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (entry != null) "${entry.student.monthlyScore} புள்ளி" else "—",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = textColor,
                maxLines = 1
            )

            if (isMe) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "நீங்கள்",
                    style = MaterialTheme.typography.labelSmall,
                    color = subColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun Top100ColumnHeaderStrip(
    shownCount: Int,
    totalTopCount: Int,
    isSearching: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isSearching) {
                    "தேடல் முடிவுகள் ($shownCount / $totalTopCount)"
                } else {
                    "முதல் $totalTopCount மாணவர்கள் • புள்ளி வரிசை"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.top100_col_rank),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(56.dp)
                )
                Text(
                    text = stringResource(R.string.top100_col_name),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(R.string.top100_col_points),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

@Composable
private fun Top100StudentRowCard(
    rank: Int,
    overallStateRank: Int = rank,
    showStateRankPill: Boolean = false,
    student: MonthlyRanking,
    districtTamil: String? = null,
    isMe: Boolean
) {
    val rankBadgeColor = when (rank) {
        1 -> PodiumGold
        2 -> PodiumSilver
        3 -> PodiumBronze
        in 4..10 -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val rankTextColor = when (rank) {
        1, 2, 3 -> Color.White
        in 4..10 -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isMe) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (isMe) 2.dp else 1.dp,
            color = if (isMe) ArenaNavyDeep else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("top100_student_row_$rank")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Rank Badge (#1 .. #100)
            Surface(
                color = rankBadgeColor,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "#$rank",
                        style = if (rank >= 100) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = rankTextColor
                    )
                }
            }

            // Student Name & School/District/Activity Subtitle
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = student.studentName.ifBlank { "தமிழ் மாணவர்" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isMe) {
                        Surface(
                            color = ArenaNavyDeep,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "நீங்கள்",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (rank <= 10) {
                        Icon(
                            imageVector = Icons.Filled.MilitaryTech,
                            contentDescription = "முதல் 10 இடம்",
                            tint = when (rank) {
                                1 -> PodiumGold
                                2 -> PodiumSilver
                                3 -> PodiumBronze
                                else -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (showStateRankPill) {
                    DualStateRankBadge(
                        overallStateRank = overallStateRank,
                        modifier = Modifier.testTag("top100_state_rank_pill_$overallStateRank")
                    )
                }
                val distSuffix = districtTamil?.let { " • $it" }.orEmpty()
                val activityText = if (student.tournamentsPlayed > 0L) {
                    "${student.schoolName}$distSuffix • ${student.tournamentsPlayed} தேர்வுகள்"
                } else {
                    "${student.schoolName}$distSuffix • பயிற்சிப் புள்ளிகள்"
                }
                Text(
                    text = activityText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Total Monthly Points Pill
            val pointsPillBg = when {
                rank == 1 -> PodiumGold
                rank == 2 -> PodiumSilver
                rank == 3 -> PodiumBronze
                isMe -> ArenaNavyDeep
                else -> MaterialTheme.colorScheme.surfaceContainer
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Surface(
                    color = pointsPillBg,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${student.monthlyScore}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (rank <= 3 || isMe) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "புள்ளி",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (rank <= 3 || isMe) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Top100PinnedMyStandingBar(
    monthTitle: String,
    myEntry: RankedMonthlyStudent?,
    myFilteredRank: Int? = null,
    hundredthScore: Long?,
    thirdScore: Long?
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Surface(
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("top100_my_rank_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PastelGradients.HeroBanner)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val badgeRank = myFilteredRank ?: myEntry?.rank
                        Text(
                            text = if (badgeRank != null) "#$badgeRank" else "—",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = ArenaNavyDeep
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (myEntry != null) {
                            if (myFilteredRank != null) {
                                "எனது நிலை • மாநிலம் #${myEntry.overallStateRank}"
                            } else {
                                "எனது நிலை • ${myEntry.student.studentName}"
                            }
                        } else {
                            "நடப்பு மாத முதல் 100 ($monthTitle)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val note = when {
                        myEntry != null && myEntry.rank <= 3 ->
                            "வாழ்த்துகள்! நடப்பு மாத முதல் 3 இடங்களில் உள்ளீர்கள்!"
                        myEntry != null && thirdScore != null -> {
                            val gap = (thirdScore - myEntry.student.monthlyScore + 1L).coerceAtLeast(1L)
                            "முதல் 3 இடத்திற்கு இன்னும் $gap புள்ளிகள் தேவை"
                        }
                        myEntry != null ->
                            "முதல் 100 பட்டியலில் இடம்பிடித்துள்ளீர்கள் — தொடர்ந்து முன்னேறுங்கள்!"
                        hundredthScore != null ->
                            "முதல் 100-இல் இணைய குறைந்தது ${hundredthScore + 1L} புள்ளிகள் திரட்டுங்கள்"
                        else ->
                            "தினசரி தேர்வு அல்லது பயிற்சிப் போட்டியில் பங்கேற்று முதல் 100-இல் இணையுங்கள்"
                    }
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${myEntry?.student?.monthlyScore ?: 0L} புள்ளி",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = if (myEntry != null) {
                            if (myFilteredRank != null) "வடிகட்டி #$myFilteredRank" else "முதல் 100"
                        } else {
                            "வெளியே"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
            }
        }
    }
}

@Composable
private fun Top100LoadingCard() {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = "Firestore-இலிருந்து நடப்பு மாத முதல் 100 மாணவர்கள் ஏற்றப்படுகிறார்கள்…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun Top100ErrorCard(
    message: String,
    onRetry: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "முதல் 100 பட்டியலை ஏற்ற முடியவில்லை",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArenaNavyDeep,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("top100_retry_button")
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

@Composable
private fun Top100EmptyCard(monthTitle: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("top100_empty_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = "$monthTitle முதல் 100 பட்டியல் தயாராக உள்ளது",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = "தினசரி 20 வினா தேர்வு அல்லது சிறிய பயிற்சிப் போட்டியில் (தேர்ச்சிக்கு +2 புள்ளி) பங்கேற்று நடப்பு மாத #1 இடத்தைப் பிடியுங்கள்!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun Top100SearchEmptyCard(
    query: String,
    onClear: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "\"$query\" என்ற பெயரில் முதல் 100 பட்டியலில் மாணவர் இல்லை",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            OutlinedButton(
                onClick = onClear,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("top100_clear_search_empty_button")
            ) {
                Text("தேடலை நீக்கு")
            }
        }
    }
}
