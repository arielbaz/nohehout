package com.aleph.pointage

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

data class CalInfo(val id: Long, val name: String, val account: String)

object CalendarSync {

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun calendars(context: Context): List<CalInfo> {
        if (!hasPermission(context)) return emptyList()
        val result = ArrayList<CalInfo>()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL
        )
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?",
                arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
                null
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val name = c.getString(1) ?: "Calendrier"
                    val account = c.getString(2) ?: ""
                    result.add(CalInfo(id, name, account))
                }
            }
        }
        return result
    }

    private fun millis(date: LocalDate, minuteOfDay: Int): Long =
        date.atStartOfDay().plusMinutes(minuteOfDay.toLong())
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /**
     * Crée ou met à jour l'événement de la séance dans le calendrier choisi.
     * Retourne l'identifiant de l'événement (ou null si désactivé / échec).
     */
    fun sync(
        context: Context,
        date: LocalDate,
        index: Int,
        record: SessionRecord,
        settings: AppSettings
    ): Long? {
        if (!settings.calendarEnabled || settings.calendarId < 0) return null
        if (!hasPermission(context)) return null
        val arrival = record.arrival ?: return record.eventId
        val start = settings.startOf(index)
        val end = settings.endOf(index)
        val departure = record.departure ?: end
        val late = DataStore.sessionLate(record, index, settings)

        val locale = DataStore.uiLocale(context)
        val arrivalText = DataStore.formatTime(arrival)
        val departureText = DataStore.formatTime(departure)
        val details = if (late > 0) {
            context.getString(R.string.cal_desc_late, arrivalText, departureText, late)
        } else {
            context.getString(R.string.cal_desc_ontime, arrivalText, departureText)
        }
        val title: String
        val description: String
        if (settings.hebrewCalendar) {
            val hebrewDate = HebrewDates.fullLabel(date, locale)
            title = context.getString(R.string.cal_title, DataStore.sederName(context, index), hebrewDate)
            description = context.getString(R.string.cal_desc_date, hebrewDate) + "\n" + details
        } else {
            title = context.getString(R.string.cal_title_plain, DataStore.sederName(context, index))
            description = details
        }

        val begin = millis(date, arrival)
        val finish = maxOf(millis(date, departure), begin + 15 * 60 * 1000L)

        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, settings.calendarId)
            put(CalendarContract.Events.TITLE, title)
            put(CalendarContract.Events.DESCRIPTION, description)
            put(CalendarContract.Events.DTSTART, begin)
            put(CalendarContract.Events.DTEND, finish)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            put(CalendarContract.Events.HAS_ALARM, 0)
        }

        return runCatching {
            val existing = record.eventId
            if (existing != null) {
                val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existing)
                val updated = context.contentResolver.update(uri, values, null, null)
                if (updated > 0) return@runCatching existing
            }
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
            uri?.lastPathSegment?.toLongOrNull()
        }.getOrNull()
    }

    fun deleteEvent(context: Context, eventId: Long?) {
        if (eventId == null || !hasPermission(context)) return
        runCatching {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            context.contentResolver.delete(uri, null, null)
        }
    }
}
