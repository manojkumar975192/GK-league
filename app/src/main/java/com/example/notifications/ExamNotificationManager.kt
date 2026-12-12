package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.R
import com.example.data.DailyExamRules
import com.example.data.LeagueTimeUtils
import com.example.data.TournamentScheduleEngine
import com.example.data.TournamentSettings
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.EmeraldLight
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar
import java.util.Date

private const val TAG = "ExamNotificationMgr"

object ExamNotificationScheduler {
    const val EXAM_START_CHANNEL_ID = "gk_league_exam_start_alerts"
    const val ACTION_EXAM_START_ALARM = "com.example.action.EXAM_START_ALARM"
    const val EXTRA_OPEN_EXAM_FROM_NOTIFICATION = "extra_open_exam_from_notification"

    private const val PREFS_NAME = "gk_league_exam_alert_prefs"
    private const val KEY_ALERT_ENABLED = "exam_alert_enabled"
    private const val KEY_START_HOUR_IST = "exam_start_hour_ist"
    private const val KEY_START_MINUTE_IST = "exam_start_minute_ist"
    private const val KEY_ENTRY_WINDOW_MINS = "exam_entry_window_mins"
    private const val KEY_TOTAL_QUESTIONS = "exam_total_questions"
    private const val KEY_LAST_NOTIFIED_DATE = "last_notified_date_key"
    private const val KEY_AUTO_PROMPTED_PERMISSION = "auto_prompted_notification_permission"

    private const val ALARM_REQUEST_CODE = 8001
    private const val NOTIFICATION_ID_EXAM_START = 8020

    private val _alertEnabledFlow = MutableStateFlow(true)
    val alertEnabledFlow: StateFlow<Boolean> = _alertEnabledFlow.asStateFlow()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)
        val enabled = prefs(appContext).getBoolean(KEY_ALERT_ENABLED, true)
        _alertEnabledFlow.value = enabled
        if (enabled) {
            scheduleNextExamAlert(appContext)
        }
    }

    fun isAlertEnabled(context: Context): Boolean {
        val enabled = prefs(context).getBoolean(KEY_ALERT_ENABLED, true)
        _alertEnabledFlow.value = enabled
        return enabled
    }

    fun setAlertEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        prefs(appContext).edit().putBoolean(KEY_ALERT_ENABLED, enabled).apply()
        _alertEnabledFlow.value = enabled
        if (enabled) {
            scheduleNextExamAlert(appContext)
        } else {
            cancelScheduledExamAlert(appContext)
        }
    }

    fun hasAutoPromptedPermission(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_PROMPTED_PERMISSION, false)

    fun markAutoPromptedPermission(context: Context) {
        prefs(context).edit().putBoolean(KEY_AUTO_PROMPTED_PERMISSION, true).apply()
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun syncTournamentSettings(context: Context, settings: TournamentSettings) {
        val appContext = context.applicationContext
        val p = prefs(appContext)
        val safeHour = settings.startHourIst.coerceIn(0, 23)
        val safeMinute = settings.startMinuteIst.coerceIn(0, 59)
        val safeWindow = settings.entryWindowMinutes.coerceIn(5, 60)
        val safeQuestions = settings.totalQuestions.coerceAtLeast(1)

        val oldHour = p.getInt(KEY_START_HOUR_IST, TournamentScheduleEngine.START_HOUR_IST)
        val oldMin = p.getInt(KEY_START_MINUTE_IST, TournamentScheduleEngine.START_MINUTE_IST)

        p.edit()
            .putInt(KEY_START_HOUR_IST, safeHour)
            .putInt(KEY_START_MINUTE_IST, safeMinute)
            .putInt(KEY_ENTRY_WINDOW_MINS, safeWindow)
            .putInt(KEY_TOTAL_QUESTIONS, safeQuestions)
            .apply()

        if (isAlertEnabled(appContext)) {
            if (oldHour != safeHour || oldMin != safeMinute) {
                Log.d(TAG, "Tournament schedule changed to $safeHour:$safeMinute IST; rescheduling alarm.")
            }
            scheduleNextExamAlert(appContext)
        }
    }

    fun getSavedSettings(context: Context): TournamentSettings {
        val p = prefs(context)
        return TournamentSettings(
            startHourIst = p.getInt(KEY_START_HOUR_IST, TournamentScheduleEngine.START_HOUR_IST),
            startMinuteIst = p.getInt(KEY_START_MINUTE_IST, TournamentScheduleEngine.START_MINUTE_IST),
            entryWindowMinutes = p.getInt(KEY_ENTRY_WINDOW_MINS, TournamentScheduleEngine.ENTRY_WINDOW_MINUTES),
            totalQuestions = p.getInt(KEY_TOTAL_QUESTIONS, DailyExamRules.TOTAL_QUESTIONS)
        )
    }

    fun computeNextExamStartMillis(
        nowMillis: Long = System.currentTimeMillis(),
        startHourIst: Int = TournamentScheduleEngine.START_HOUR_IST,
        startMinuteIst: Int = TournamentScheduleEngine.START_MINUTE_IST
    ): Long {
        val tz = TournamentScheduleEngine.istTimeZone()
        val targetCal = Calendar.getInstance(tz).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, startHourIst.coerceIn(0, 23))
            set(Calendar.MINUTE, startMinuteIst.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (targetCal.timeInMillis <= nowMillis) {
            targetCal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return targetCal.timeInMillis
    }

    fun scheduleNextExamAlert(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)
        if (!isAlertEnabled(appContext)) {
            cancelScheduledExamAlert(appContext)
            return
        }

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val settings = getSavedSettings(appContext)
        val triggerAtMillis = computeNextExamStartMillis(
            nowMillis = nowMillis,
            startHourIst = settings.startHourIst,
            startMinuteIst = settings.startMinuteIst
        )
        val alarmPendingIntent = buildAlarmPendingIntent(appContext)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        alarmPendingIntent
                    )
                } else {
                    alarmManager.setWindow(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        60_000L,
                        alarmPendingIntent
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    alarmPendingIntent
                )
            }
            Log.d(
                TAG,
                "Scheduled next daily exam alert for ${settings.formattedStartTimeIst()} (triggerAt=$triggerAtMillis)"
            )
        } catch (se: SecurityException) {
            Log.w(TAG, "Exact alarm not permitted; falling back to inexact idle alarm", se)
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    alarmPendingIntent
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to schedule fallback exam alarm", e)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule exam alarm", e)
        }
    }

    fun cancelScheduledExamAlert(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try {
            alarmManager.cancel(buildAlarmPendingIntent(appContext))
            Log.d(TAG, "Cancelled scheduled daily exam alert.")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to cancel exam alarm", e)
        }
    }

    fun showExamStartNotificationIfNotShownToday(context: Context): Boolean {
        val appContext = context.applicationContext
        if (!isAlertEnabled(appContext)) return false
        if (!hasNotificationPermission(appContext)) {
            Log.w(TAG, "Skipping exam start notification: POST_NOTIFICATIONS not granted.")
            return false
        }

        val todayKey = LeagueTimeUtils.todayDateKey(Date())
        val p = prefs(appContext)
        if (p.getString(KEY_LAST_NOTIFIED_DATE, null) == todayKey) {
            return false
        }
        p.edit().putString(KEY_LAST_NOTIFIED_DATE, todayKey).apply()

        ensureNotificationChannel(appContext)
        val settings = getSavedSettings(appContext)
        val startTimeLabel = settings.formattedStartTimeIst()
        val windowRangeLabel = settings.formattedWindowRangeIst()

        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_EXAM_FROM_NOTIFICATION, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID_EXAM_START,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "இன்றைய $startTimeLabel தமிழ் GK போட்டி தொடங்கிவிட்டது!"
        val shortBody =
            "${settings.totalQuestions} வினாக்கள் • நுழைவு நேரம் ${settings.entryWindowMinutes} நிமிடம் மட்டுமே. உடனே பங்கேற்கத் தட்டவும்!"
        val expandedBody =
            "இன்றைய ${settings.totalQuestions} வினா தமிழ் GK போட்டி இப்போது நேரலையில் திறந்துள்ளது ($windowRangeLabel). முதல் இடங்களைப் பிடித்து 50 புள்ளிகள் வரை வெல்ல உடனே தேர்வைத் தொடங்குங்கள்!"

        val notification = NotificationCompat.Builder(appContext, EXAM_START_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_gk_trophy)
            .setContentTitle(title)
            .setContentText(shortBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(contentPendingIntent)
            .addAction(
                R.drawable.ic_stat_gk_trophy,
                appContext.getString(R.string.exam_alert_notification_cta),
                contentPendingIntent
            )
            .build()

        return try {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID_EXAM_START, notification)
            Log.d(TAG, "Posted 8:00 PM exam start notification for $todayKey.")
            true
        } catch (se: SecurityException) {
            Log.e(TAG, "SecurityException posting exam start notification", se)
            false
        }
    }

    private fun buildAlarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ExamNotificationReceiver::class.java).apply {
            action = ACTION_EXAM_START_ALARM
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = manager.getNotificationChannel(EXAM_START_CHANNEL_ID)
            if (existing != null) return

            val channel = NotificationChannel(
                EXAM_START_CHANNEL_ID,
                context.getString(R.string.exam_alert_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.exam_alert_channel_desc)
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }
}

class ExamNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action.orEmpty()
        Log.d(TAG, "ExamNotificationReceiver received action: $action")
        when (action) {
            ExamNotificationScheduler.ACTION_EXAM_START_ALARM -> {
                ExamNotificationScheduler.showExamStartNotificationIfNotShownToday(context)
                // Immediately arm tomorrow's daily exam start alarm
                ExamNotificationScheduler.scheduleNextExamAlert(
                    context = context,
                    nowMillis = System.currentTimeMillis() + 2_000L
                )
            }

            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                if (ExamNotificationScheduler.isAlertEnabled(context)) {
                    ExamNotificationScheduler.scheduleNextExamAlert(context)
                }
            }
        }
    }
}

/**
 * Compact dark-card toggle bar displayed on both the Home (Arena) Daily Tournament card
 * and the 8:00 PM Tournament Lobby card so students can see and control their daily exam start
 * notification alert with one tap.
 */
@Composable
fun ExamNotificationToggleBar(
    startTimeLabel: String,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "exam_alert"
) {
    val context = LocalContext.current
    val isAlertEnabled by ExamNotificationScheduler.alertEnabledFlow.collectAsStateWithLifecycle()
    var hasPermission by remember {
        mutableStateOf(ExamNotificationScheduler.hasNotificationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) {
            ExamNotificationScheduler.setAlertEnabled(context, true)
        }
    }

    // Auto-enable & request Android 13+ notification permission once on initial signed-in entry
    LaunchedEffect(Unit) {
        ExamNotificationScheduler.initialize(context)
        hasPermission = ExamNotificationScheduler.hasNotificationPermission(context)
        if (isAlertEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasPermission &&
            !ExamNotificationScheduler.hasAutoPromptedPermission(context)
        ) {
            ExamNotificationScheduler.markAutoPromptedPermission(context)
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val effectiveActive = isAlertEnabled && hasPermission

    fun handleToggle(targetEnabled: Boolean) {
        if (targetEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !ExamNotificationScheduler.hasNotificationPermission(context)
            ) {
                ExamNotificationScheduler.setAlertEnabled(context, true)
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                hasPermission = true
                ExamNotificationScheduler.setAlertEnabled(context, true)
            }
        } else {
            ExamNotificationScheduler.setAlertEnabled(context, false)
        }
    }

    Surface(
        color = if (effectiveActive) {
            EmeraldLight.copy(alpha = 0.18f)
        } else {
            Color.White.copy(alpha = 0.12f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (effectiveActive) {
                EmeraldLight.copy(alpha = 0.65f)
            } else {
                Color.White.copy(alpha = 0.28f)
            }
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable { handleToggle(!effectiveActive) }
            .testTag("${testTagPrefix}_toggle_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (effectiveActive) {
                    Icons.Filled.NotificationsActive
                } else {
                    Icons.Outlined.NotificationsOff
                },
                contentDescription = stringResource(R.string.exam_alert_toggle_title),
                tint = if (effectiveActive) ChampionshipGold else Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(22.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = "${stringResource(R.string.exam_alert_toggle_title)} • $startTimeLabel",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = when {
                        effectiveActive -> stringResource(R.string.exam_alert_toggle_on_subtitle)
                        isAlertEnabled && !hasPermission -> stringResource(R.string.exam_alert_permission_denied_subtitle)
                        else -> stringResource(R.string.exam_alert_toggle_off_subtitle)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
            Switch(
                checked = effectiveActive,
                onCheckedChange = { handleToggle(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ArenaNavyDeep,
                    checkedTrackColor = ChampionshipGold,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_switch")
            )
        }
    }
}
