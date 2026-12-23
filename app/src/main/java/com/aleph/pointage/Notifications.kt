package com.aleph.pointage

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.util.Calendar

object Notifications {
    const val CHANNEL_ID = "pointage_rappels"
    const val ID_REMINDER = 1001
    const val ID_CONFIRM = 1002
    const val AUTO_CHANNEL_ID = "pointage_auto"
    const val ID_SERVICE = 1003

    /** (Re)crée le canal pour que son nom suive aussi la langue choisie. */
    fun ensureChannel(rawContext: Context) {
        val context = DataStore.localizedContext(rawContext)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_desc)
        }
        nm.createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Canal discret de la notification persistante du pointage automatique. */
    fun ensureAutoChannel(rawContext: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val context = DataStore.localizedContext(rawContext)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            AUTO_CHANNEL_ID,
            context.getString(R.string.auto_service_channel),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.auto_service_channel_desc)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    fun serviceNotification(rawContext: Context): android.app.Notification {
        val context = DataStore.localizedContext(rawContext)
        ensureAutoChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context, 2010, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, AUTO_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(context.getString(R.string.auto_service_title))
            .setContentText(context.getString(R.string.auto_service_text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPi)
            .build()
    }

    fun scheduleReminder(rawContext: Context, settings: AppSettings) {
        val context = DataStore.localizedContext(rawContext)
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            1001,
            Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
        if (!settings.reminderEnabled) return

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, settings.reminderMinute / 60)
            set(Calendar.MINUTE, settings.reminderMinute % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        am.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pi
        )
    }

    fun showReminder(rawContext: Context) {
        DataStore.init(rawContext)
        val context = DataStore.localizedContext(rawContext)
        ensureChannel(context)
        if (!canPost(context)) return
        val settings = DataStore.settings()
        if (!settings.reminderEnabled) return

        val today = LocalDate.now()
        // Pas de rappel les jours qui ne comptent pas (vendredi, samedi).
        if (!DataStore.isSchoolDay(today)) return

        val day = DataStore.loadDay(today)
        val session = DataStore.activeSession(DataStore.currentMinutes(), settings)
        if (day.session(session).arrival != null) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context, 2001, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val arriveIntent = Intent(context, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_ARRIVE)
        val arrivePi = PendingIntent.getBroadcast(
            context, 2002, arriveIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val heure = DataStore.formatTime(settings.startOf(session))
        val sederName = DataStore.sederName(context, session)
        val actionLabel = context.getString(R.string.notif_action_arrive)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(context.getString(R.string.notif_reminder_title, sederName))
            .setContentText(context.getString(R.string.notif_reminder_text, sederName, heure))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(context.getString(R.string.notif_reminder_big, sederName, heure, actionLabel))
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .addAction(0, actionLabel, arrivePi)
            .build()

        runCatching { NotificationManagerCompat.from(context).notify(ID_REMINDER, notification) }
    }

    fun showConfirm(rawContext: Context, text: String) {
        val context = DataStore.localizedContext(rawContext)
        ensureChannel(context)
        if (!canPost(context)) return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context, 2003, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(context.getString(R.string.notif_confirm_title))
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(ID_CONFIRM, notification) }
    }
}
