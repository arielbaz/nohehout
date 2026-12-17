package com.aleph.pointage

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import java.time.LocalDate

/** Gère l'action « J'arrive » depuis la notification du matin. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(rawContext: Context, intent: Intent) {
        if (intent.action != ACTION_ARRIVE) return
        DataStore.init(rawContext)
        val context = DataStore.localizedContext(rawContext)
        val settings = DataStore.settings()
        val now = DataStore.currentMinutes()
        val session = DataStore.activeSession(now, settings)
        val today = LocalDate.now()
        var day = DataStore.loadDay(today)
        var rec = day.session(session)

        if (rec.arrival != null) {
            Notifications.showConfirm(
                context,
                context.getString(R.string.notif_already, DataStore.formatTime(rec.arrival))
            )
        } else if (!DataStore.isSchoolDay(today)) {
            Notifications.showConfirm(context, context.getString(R.string.rest_day_toast))
        } else if (!DataStore.canRecordArrival(now, session, settings)) {
            Notifications.showConfirm(context, context.getString(R.string.hero_no_arrival))
        } else {
            val late = DataStore.lateMinutes(now, settings.startOf(session), settings.graceMinutes)
            rec = rec.copy(arrival = now, late = late)
            day = day.withSession(session, rec)
            val eventId = CalendarSync.sync(context, today, session, rec, settings)
            if (eventId != null) {
                rec = rec.copy(eventId = eventId)
                day = day.withSession(session, rec)
            }
            DataStore.saveDay(today, day)
            val suffix = if (late > 0) context.getString(R.string.toast_late_suffix, late)
            else context.getString(R.string.toast_ontime_suffix)
            Notifications.showConfirm(
                context,
                context.getString(R.string.toast_arrival, DataStore.formatTime(now), suffix)
            )
        }
        runCatching { NotificationManagerCompat.from(context).cancel(Notifications.ID_REMINDER) }
    }

    companion object {
        const val ACTION_ARRIVE = "com.aleph.pointage.ACTION_ARRIVE"
    }
}
