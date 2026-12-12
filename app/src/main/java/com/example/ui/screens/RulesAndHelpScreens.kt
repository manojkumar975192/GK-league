package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TournamentScheduleEngine
import com.example.data.TournamentScheduleState
import com.example.data.TournamentWindowPhase
import com.example.ui.components.TournamentCountdownTimerPanel
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.DrawerSurfaceLight
import com.example.ui.theme.PastelGradients

private data class RuleCardItem(
    val number: String,
    val title: String,
    val body: String,
    val icon: ImageVector
)

private data class FaqItem(
    val id: String,
    val question: String,
    val answer: String
)

private val TOURNAMENT_RULES = listOf(
    RuleCardItem(
        number = "01",
        title = "தினசரி தேர்வு நேரம் (8:00 – 8:15 PM IST)",
        body = "தினசரி 20 வினா போட்டி தினமும் இரவு 8:00 மணி முதல் 8:15 மணி வரை (இந்திய நேரப்படி / IST) மட்டுமே நுழைவிற்குத் திறந்திருக்கும். ஒரு நாளைக்கு ஒரு முறை மட்டுமே பங்கேற்க முடியும்.",
        icon = Icons.Filled.Schedule
    ),
    RuleCardItem(
        number = "02",
        title = "20 வினாக்கள் • 10 நிமிடம் • எதிர்மறை மதிப்பெண்",
        body = "தமிழ்நாடு சமச்சீர் கல்வி வகுப்பு 6–12 வினா வங்கியிலிருந்து ஒவ்வொரு மாணவருக்கும் 20 தனித்துவமான வினாக்கள் வழங்கப்படும். சரியான விடை: +1.0, தவறான விடை: -0.25, தவிர்த்த வினா: 0.0. தேர்ச்சி மதிப்பெண்: 12 / 20 (60%).",
        icon = Icons.Filled.Timer
    ),
    RuleCardItem(
        number = "03",
        title = "இடையில் வெளியேறினால் தானியங்கி சமர்ப்பிப்பு",
        body = "தேர்வு நடக்கும்போது பின்செல் (Back), மூடு (Close) அல்லது செயலியை முழுமையாக மூடினால் (Force-close), அதுவரை நீங்கள் குறித்த விடைகள் தானாகவே சமர்ப்பிக்கப்பட்டு அன்றைய தேர்வு உடனடியாக முடிவடையும்.",
        icon = Icons.Filled.LockClock
    ),
    RuleCardItem(
        number = "04",
        title = "தினசரி தரவரிசைப் பரிசுப் புள்ளிகள்",
        body = "12+ மதிப்பெண் பெற்று தேர்ச்சி பெறுபவர்களுக்கு வேகத் தரவரிசைப்படி புள்ளிகள் வழங்கப்படும்: இடம் 1–10 = 50 புள்ளிகள் • 11–20 = 20 புள்ளிகள் • 21–30 = 10 புள்ளிகள் • 31+ = 5 புள்ளிகள் • தோல்வி (< 12) = 0 புள்ளி.",
        icon = Icons.Filled.EmojiEvents
    ),
    RuleCardItem(
        number = "05",
        title = "சிறிய பயிற்சிப் போட்டி (+2 புள்ளி தேர்ச்சிக்கு • வரம்பற்றது)",
        body = "இரவு 8:00–8:15 தவிர மற்ற நேரங்களில் முழு விளம்பரத்தைப் பார்த்து 10 வினாக்கள் கொண்ட 5 நிமிட சிறிய பயிற்சிப் போட்டியை எத்தனை முறை வேண்டுமானாலும் விளையாடலாம். சரியான விடை: +1.0, தவறான விடை: -0.25. 6/10 மதிப்பெண் பெற்று தேர்ச்சி பெற்றால் +2 புள்ளிகள் கிடைக்கும் (தோல்விக்கு 0 புள்ளி).",
        icon = Icons.Filled.PlayCircle
    ),
    RuleCardItem(
        number = "06",
        title = "நடப்பு மாத முதல் 100 மாணவர்கள் & சான்றிதழ்",
        body = "தினசரி தேர்வுகள் மற்றும் பயிற்சிப் போட்டிகளில் நடப்பு மாதத்தில் திரட்டும் மொத்த புள்ளிகள் Firestore-இல் கணக்கிடப்பட்டு முதல் 100 மாணவர்கள் பட்டியலிடப்படுவர். முதல் 3 இடங்களைப் பிடிப்பவர்களுக்கு மாதாந்திர வெற்றியாளர் சான்றிதழ் கிடைக்கும்.",
        icon = Icons.Filled.Leaderboard
    ),
    RuleCardItem(
        number = "07",
        title = "நண்பர் பரிந்துரைப் போனஸ் (+100 புள்ளிகள் = ₹5)",
        body = "ஒவ்வொரு மாணவருக்கும் தனித்துவமான பரிந்துரை குறியீடு வழங்கப்படும். புதிய நண்பர் Sign Up செய்யும்போது (விருப்பம்) உங்கள் குறியீட்டை உள்ளிட்டு தனது முதல் வினாடி வினாவை (தினசரி அல்லது பயிற்சி) முடித்தவுடன் உங்களுக்கு +100 புள்ளிகள் (₹5 மதிப்பு) கிடைக்கும். பரிந்துரை எண்ணிக்கைக்கு வரம்பு இல்லை; சுய பரிந்துரை அனுமதிக்கப்படாது.",
        icon = Icons.Filled.GroupAdd
    )
)

private val HELP_FAQS = listOf(
    FaqItem(
        id = "faq_8pm",
        question = "தினசரி 20 வினா தேர்வு எப்போது திறக்கும்?",
        answer = "தினமும் இந்திய நேரப்படி (IST) இரவு 8:00 மணி முதல் 8:15 மணி வரை 15 நிமிடங்கள் மட்டுமே தினசரி தேர்வு திறந்திருக்கும். மற்ற நேரங்களில் பயிற்சிப் போட்டிகள் திறந்திருக்கும்."
    ),
    FaqItem(
        id = "faq_practice_ad",
        question = "சிறிய பயிற்சிப் போட்டியில் +2 புள்ளிகள் எவ்வாறு பெறுவது?",
        answer = "பயிற்சிப் போட்டி அட்டையைத் தட்டி, முழு விளம்பரத்தைப் பார்த்தவுடன் 10 வினாக்கள் (5 நிமிடம்) தேர்வு திறக்கும். சரியான விடைக்கு +1.0 மற்றும் தவறான விடைக்கு -0.25 மதிப்பெண் கணக்கிடப்படும். 6/10 மதிப்பெண் பெற்று தேர்ச்சி பெற்றவுடன் +2 புள்ளிகள் உங்கள் இருப்பு மற்றும் நடப்பு மாத முதல் 100 பட்டியலில் சேரும்."
    ),
    FaqItem(
        id = "faq_quit_exam",
        question = "தேர்வின் நடுவில் செயலி மூடப்பட்டால் என்ன ஆகும்?",
        answer = "நீங்கள் பின்செல்/மூடு என்பதை உறுதிப்படுத்தினாலோ அல்லது செயலியை Force-close செய்தாலோ, அதுவரை குறித்த விடைகள் தானாகச் சமர்ப்பிக்கப்பட்டு அன்றைய தேர்வு முடிவடையும். அடுத்த நாள் இரவு 8:00 மணிக்கு மீண்டும் பங்கேற்கலாம்."
    ),
    FaqItem(
        id = "faq_top100",
        question = "நடப்பு மாத முதல் 100 மாணவர் பட்டியலில் எப்படி இடம் பிடிப்பது?",
        answer = "நடப்பு மாதத்தில் தினசரி 20 வினா தேர்வுகள் மற்றும் சிறிய பயிற்சிப் போட்டிகளில் திரட்டும் மொத்த புள்ளிகளின் அடிப்படையில் முதல் 100 மாணவர்கள் நேரலையில் தரவரிசைப்படுத்தப்படுகிறார்கள்."
    ),
    FaqItem(
        id = "faq_profile_edit",
        question = "எனது பெயர், பள்ளி அல்லது வகுப்பை மாற்ற முடியுமா?",
        answer = "ஆம். மேல் இடதுபுறம் உள்ள மெனு (☰) மூலம் 'சுயவிவரம் திருத்து' என்பதைத் தேர்ந்தெடுத்து உங்கள் விவரங்களை எப்போது வேண்டுமானாலும் புதுப்பிக்கலாம்."
    ),
    FaqItem(
        id = "faq_reward_code",
        question = "நான் பெற்ற பரிசுக் குறியீடுகளை எங்கே பார்ப்பது?",
        answer = "பரிசுக் கடை (Reward Store) பக்கத்தின் கீழ்ப்பகுதியிலும், மெனுவில் உள்ள 'வரலாறு -> பரிசுகள்' பிரிவிலும் உங்கள் அனைத்துப் பரிசுக் குறியீடுகளும் சான்றிதழ்களும் பாதுகாப்பாகச் சேமிக்கப்பட்டுள்ளன."
    ),
    FaqItem(
        id = "faq_referral",
        question = "நண்பர் பரிந்துரை மூலம் +100 புள்ளிகள் எப்படிப் பெறுவது?",
        answer = "மெனுவில் உள்ள 'பரிந்துரை & சம்பாதி' பக்கத்தில் உங்கள் தனித்துவமான குறியீட்டைப் பகிருங்கள். புதிய நண்பர் Sign Up செய்யும்போது (அல்லது முதல் வினாடி வினாவிற்கு முன்பு) அக்குறியீட்டை உள்ளிட்டு முதல் வினாடி வினாவை முடித்ததும் உங்களுக்கு +100 புள்ளிகள் (₹5 மதிப்பு) தானாகக் கிடைக்கும் — வரம்பற்ற நண்பர்களை அழைக்கலாம்!"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesScreen(
    scheduleState: TournamentScheduleState,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val countdown = TournamentScheduleEngine.formatCountdownHms(scheduleState.millisUntilTransition)
    val scheduleBannerText = when (scheduleState.phase) {
        TournamentWindowPhase.LIVE_OPEN -> "இப்போது நேரலை! தினசரி 8:00 PM தேர்வு திறந்துள்ளது ($countdown மீதம்)"
        TournamentWindowPhase.UPCOMING_TODAY -> "இன்றைய இரவு 8:00 PM தேர்வு தொடங்க $countdown உள்ளது"
        TournamentWindowPhase.CLOSED_FOR_TODAY -> "இன்றைய 8:00–8:15 PM தேர்வு முடிந்தது • நாளை 8:00 PM ($countdown)"
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.drawer_rules),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Vinaval அதிகாரப்பூர்வ விதிமுறைகள்",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("rules_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "பின்செல்"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DrawerSurfaceLight,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(PastelGradients.ScreenBackdrop),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .testTag("rules_list"),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "rules_hero") {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PastelGradients.HeroBanner)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Gavel,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "நேர்மையான போட்டி விதிகள்",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = scheduleBannerText,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                            TournamentCountdownTimerPanel(
                                scheduleState = scheduleState,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                itemsIndexed(TOURNAMENT_RULES, key = { _, rule -> rule.number }) { _, rule ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                color = ArenaNavyDeep,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = rule.icon,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${rule.number}. ${rule.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = rule.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(
    onOpenChatUs: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var expandedFaqId by rememberSaveable { mutableStateOf<String?>(HELP_FAQS.first().id) }

    val filteredFaqs = remember(searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) HELP_FAQS
        else HELP_FAQS.filter {
            it.question.contains(q, ignoreCase = true) || it.answer.contains(q, ignoreCase = true)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.drawer_help),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "அடிக்கடி கேட்கப்படும் கேள்விகள்",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("help_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "பின்செல்"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DrawerSurfaceLight,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(PastelGradients.ScreenBackdrop),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .testTag("help_faq_list"),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "help_search") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it.take(80) },
                        placeholder = {
                            Text(
                                text = "உதவித் தலைப்பைத் தேடுங்கள்…",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "தேடு"
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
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
                            .testTag("help_search_input")
                    )
                }

                itemsIndexed(filteredFaqs, key = { _, item -> item.id }) { _, faq ->
                    val expanded = expandedFaqId == faq.id
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            width = if (expanded) 1.5.dp else 1.dp,
                            color = if (expanded) ArenaNavyDeep else MaterialTheme.colorScheme.outlineVariant
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedFaqId = if (expanded) null else faq.id }
                            .testTag("help_faq_${faq.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 36.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = faq.question,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (expanded) "சுருக்கு" else "விரி",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            AnimatedVisibility(
                                visible = expanded,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Text(
                                    text = faq.answer,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item(key = "help_chat_cta") {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PastelGradients.HeroBanner)
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "இன்னும் உதவி தேவையா?",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "எங்கள் நேரலை உதவி அரட்டை (Chat Us) மூலம் உங்கள் கேள்வியை அனுப்புங்கள் — உங்கள் செய்திகள் அனைத்தும் பாதுகாப்பாகச் சேமிக்கப்படும்.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                            Button(
                                onClick = onOpenChatUs,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = ArenaNavyDeep
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("help_open_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.drawer_chat_us),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}
