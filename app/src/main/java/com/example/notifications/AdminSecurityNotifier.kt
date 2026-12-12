package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.SecurityAlert

private const val TAG = "AdminSecurityNotifier"

/**
 * Real-time Android notification dispatcher for authorized Admins.
 * Posts high-priority local notifications whenever a new open security alert arrives
 * (e.g. a student attempting to exceed the 500 points/day limit, compromised APK/root,
 * or live exam anti-cheat auto-submit). Deduplicates by alertId so each alert notifies once.
 */
object AdminSecurityNotifier {
    const val CHANNEL_ID = "gk_league_admin_security_alerts"
    const val EXTRA_OPEN_ADMIN_SECURITY = "extra_open_admin_security"

    private const val PREFS_NAME = "gk_league_admin_security_notify_prefs"
    private const val KEY_NOTIFIED_IDS = "notified_security_alert_ids"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Admin Security & Fraud Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Instant alerts when a student hits the 500 pts/day safety cap or triggers anti-cheat protections."
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    /**
     * Checks incoming open alerts and posts Android system notifications for any unseen
     * high or medium severity alert.
     */
    fun notifyNewOpenAlerts(context: Context, alerts: List<SecurityAlert>) {
        if (alerts.isEmpty()) return
        val appContext = context.applicationContext
        ensureChannel(appContext)
        if (!ExamNotificationScheduler.hasNotificationPermission(appContext)) return

        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val seenIds = prefs.getStringSet(KEY_NOTIFIED_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()

        val newlyTriggered = alerts.filter { alert ->
            alert.status == "open" &&
                alert.alertId.isNotBlank() &&
                alert.alertId !in seenIds &&
                (alert.severity == "high" || alert.severity == "medium")
        }
        if (newlyTriggered.isEmpty()) return

        val manager = NotificationManagerCompat.from(appContext)
        for (alert in newlyTriggered.take(3)) {
            try {
                val intent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(EXTRA_OPEN_ADMIN_SECURITY, true)
                }
                val pendingIntent = PendingIntent.getActivity(
                    appContext,
                    alert.alertId.hashCode(),
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val title = when (alert.alertType) {
                    "daily_points_cap_exceeded" -> "500 Pts/Day Limit Alert: ${alert.studentName}"
                    "device_integrity_risk" -> "Tampered / Rooted Device: ${alert.studentName}"
                    "exam_tab_switch_autosubmit" -> "Exam Anti-Cheat Auto-Submit: ${alert.studentName}"
                    "suspicious_exam_speed" -> "Suspicious Exam Speed: ${alert.studentName}"
                    else -> "Security Alert: ${alert.studentName}"
                }
                val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title)
                    .setContentText(alert.summary)
                    .setStyle(NotificationCompat.BigTextStyle().bigText("${alert.summary}\n${alert.details.orEmpty()}".trim()))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .setAutoCancel(true)
                    .setContentIntent(pendingIntent)
                    .build()

                manager.notify(9100 + (alert.alertId.hashCode() and 0x0FFF), notification)
            } catch (se: SecurityException) {
                Log.w(TAG, "Notification permission revoked while posting admin alert", se)
            } catch (e: Exception) {
                Log.e(TAG, "Failed posting admin security notification", e)
            }
        }

        newlyTriggered.forEach { seenIds.add(it.alertId) }
        // Keep stored ID set bounded to the 100 most recent alert IDs
        val bounded = if (seenIds.size > 100) seenIds.toList().takeLast(100).toSet() else seenIds
        prefs.edit().putStringSet(KEY_NOTIFIED_IDS, bounded).apply()
    }
}
