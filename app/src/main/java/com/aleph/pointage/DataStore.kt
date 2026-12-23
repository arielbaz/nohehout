package com.aleph.pointage

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.Locale

data class SessionRecord(
    val arrival: Int? = null,
    val departure: Int? = null,
    val late: Int? = null,
    val eventId: Long? = null
)

data class DayRecord(
    val s1: SessionRecord = SessionRecord(),
    val s2: SessionRecord = SessionRecord(),
    val note: String = ""
) {
    fun session(index: Int): SessionRecord = if (index == 0) s1 else s2
    fun withSession(index: Int, value: SessionRecord): DayRecord =
        if (index == 0) copy(s1 = value) else copy(s2 = value)

    fun withNote(value: String): DayRecord = copy(note = value)

    fun isPointed(): Boolean = s1.arrival != null || s2.arrival != null
    fun lateTotal(): Int = (s1.late ?: 0) + (s2.late ?: 0)
}

data class AppSettings(
    val s1Start: Int = 9 * 60 + 15,
    val s1End: Int = 13 * 60,
    val s2Start: Int = 16 * 60,
    val s2End: Int = 19 * 60,
    val reminderMinute: Int = 9 * 60 + 15,
    val reminderEnabled: Boolean = true,
    val graceMinutes: Int = 0,
    val calendarEnabled: Boolean = false,
    val calendarId: Long = -1L,
    val calendarLabel: String = "",
    val hebrewCalendar: Boolean = true
) {
    fun startOf(index: Int): Int = if (index == 0) s1Start else s2Start
    fun endOf(index: Int): Int = if (index == 0) s1End else s2End
}

data class MonthStats(
    val total: Int,
    val s1Total: Int,
    val s2Total: Int,
    val lateDays: Int,
    val pointedSessions: Int
)

/** Déclencheur automatique : Wi-Fi, boîtier Bluetooth, puce NFC, QR code ou position. */
data class AutoTrigger(
    val id: String,
    val type: String,          // wifi | ble | nfc | qr | geo
    val value: String = "",    // SSID / adresse MAC / UID NFC / contenu QR
    val label: String = "",
    val enabled: Boolean = true,
    val radius: Int = 30,      // mètres (geo)
    val lat: Double = 0.0,
    val lng: Double = 0.0
)

object DataStore {
    private const val PREFS = "pointage_prefs"
    private const val DAY_PREFIX = "day_"

    /** On peut pointer l'arrivée à partir de ce délai avant le début du seder. */
    const val ARRIVAL_LEAD_MINUTES = 30

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        if (!::prefs.isInitialized) {
            prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        }
    }

    // ---------- Réglages ----------

    fun settings(): AppSettings = AppSettings(
        s1Start = prefs.getInt("s1Start", 9 * 60 + 15),
        s1End = prefs.getInt("s1End", 13 * 60),
        s2Start = prefs.getInt("s2Start", 16 * 60),
        s2End = prefs.getInt("s2End", 19 * 60),
        reminderMinute = prefs.getInt("reminderMinute", 9 * 60 + 15),
        reminderEnabled = prefs.getBoolean("reminderEnabled", true),
        graceMinutes = prefs.getInt("graceMinutes", 0),
        calendarEnabled = prefs.getBoolean("calendarEnabled", false),
        calendarId = prefs.getLong("calendarId", -1L),
        calendarLabel = prefs.getString("calendarLabel", "") ?: "",
        hebrewCalendar = prefs.getBoolean("hebrewCalendar", true)
    )

    fun saveSettings(s: AppSettings) {
        prefs.edit()
            .putInt("s1Start", s.s1Start)
            .putInt("s1End", s.s1End)
            .putInt("s2Start", s.s2Start)
            .putInt("s2End", s.s2End)
            .putInt("reminderMinute", s.reminderMinute)
            .putBoolean("reminderEnabled", s.reminderEnabled)
            .putInt("graceMinutes", s.graceMinutes)
            .putBoolean("calendarEnabled", s.calendarEnabled)
            .putLong("calendarId", s.calendarId)
            .putString("calendarLabel", s.calendarLabel)
            .putBoolean("hebrewCalendar", s.hebrewCalendar)
            .apply()
    }

    // ---------- Automatisation (v1.2) ----------

    fun autoEnabled(): Boolean = prefs.getBoolean("autoEnabled", false)

    fun setAutoEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("autoEnabled", enabled).apply()
    }

    fun triggers(): List<AutoTrigger> {
        val raw = prefs.getString("autoTriggers", null) ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            val list = ArrayList<AutoTrigger>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val type = o.optString("t")
                if (id.isBlank() || type.isBlank()) continue
                list.add(
                    AutoTrigger(
                        id = id,
                        type = type,
                        value = o.optString("v", ""),
                        label = o.optString("l", ""),
                        enabled = o.optBoolean("e", true),
                        radius = o.optInt("r", 30),
                        lat = o.optDouble("la", 0.0),
                        lng = o.optDouble("ln", 0.0)
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    fun saveTriggers(list: List<AutoTrigger>) {
        val arr = org.json.JSONArray()
        for (t in list) {
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("t", t.type)
                put("v", t.value)
                put("l", t.label)
                put("e", t.enabled)
                put("r", t.radius)
                put("la", t.lat)
                put("ln", t.lng)
            })
        }
        prefs.edit().putString("autoTriggers", arr.toString()).apply()
    }

    fun addTrigger(t: AutoTrigger) {
        val list = triggers().toMutableList()
        list.add(t)
        saveTriggers(list)
    }

    fun updateTrigger(t: AutoTrigger) {
        saveTriggers(triggers().map { if (it.id == t.id) t else it })
    }

    fun removeTrigger(id: String) {
        saveTriggers(triggers().filter { it.id != id })
    }

    fun newTriggerId(): String = "t" + System.currentTimeMillis().toString(36) + (100..999).random().toString(36)

    // ---------- Journées ----------

    private fun sessionJson(r: SessionRecord): JSONObject = JSONObject().apply {
        if (r.arrival != null) put("a", r.arrival) else put("a", JSONObject.NULL)
        if (r.departure != null) put("d", r.departure) else put("d", JSONObject.NULL)
        if (r.late != null) put("l", r.late) else put("l", JSONObject.NULL)
        if (r.eventId != null) put("ev", r.eventId) else put("ev", JSONObject.NULL)
    }

    private fun readSession(o: JSONObject?): SessionRecord {
        if (o == null) return SessionRecord()
        fun intOrNull(k: String): Int? =
            if (o.has(k) && !o.isNull(k)) o.optInt(k) else null
        fun longOrNull(k: String): Long? =
            if (o.has(k) && !o.isNull(k)) o.optLong(k) else null
        return SessionRecord(
            arrival = intOrNull("a"),
            departure = intOrNull("d"),
            late = intOrNull("l"),
            eventId = longOrNull("ev")
        )
    }

    const val DEFAULT_COLLEL = "Collel Lev Mordehaï"
    private const val COLLEL_KEY = "collel_name"

    fun collelName(): String = prefs.getString(COLLEL_KEY, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_COLLEL

    fun setCollelName(name: String) {
        prefs.edit().putString(COLLEL_KEY, name.trim().ifBlank { DEFAULT_COLLEL }).apply()
    }

    /** Toutes les journées enregistrées (pour l'export CSV). */
    fun allDays(): Map<LocalDate, DayRecord> {
        val out = linkedMapOf<LocalDate, DayRecord>()
        prefs.all.keys.forEach { k ->
            if (k.startsWith(DAY_PREFIX)) {
                runCatching { LocalDate.parse(k.removePrefix(DAY_PREFIX)) }.getOrNull()?.let { out[it] = loadDay(it) }
            }
        }
        return out
    }

    fun loadDay(date: LocalDate): DayRecord {
        val raw = prefs.getString(DAY_PREFIX + date.toString(), null) ?: return DayRecord()
        return runCatching {
            val o = JSONObject(raw)
            normalizeDay(
                DayRecord(
                    readSession(o.optJSONObject("s1")),
                    readSession(o.optJSONObject("s2")),
                    o.optString("n", "")
                )
            )
        }.getOrDefault(DayRecord())
    }

    fun saveDay(date: LocalDate, record: DayRecord) {
        val normalized = normalizeDay(record)
        val o = JSONObject()
        o.put("s1", sessionJson(normalized.s1))
        o.put("s2", sessionJson(normalized.s2))
        if (normalized.note.isNotBlank()) o.put("n", normalized.note) else o.put("n", "")
        prefs.edit().putString(DAY_PREFIX + date.toString(), o.toString()).apply()
    }

    /**
     * Minutes comptées pour une séance : retard à l'arrivée + départ anticipé
     * (minutes manquantes avant la fin normale), moins la tolérance.
     */
    fun sessionLate(rec: SessionRecord, index: Int, s: AppSettings = settings()): Int {
        val arrival = rec.arrival ?: return 0
        val arrivalLate = maxOf(0, arrival - s.startOf(index))
        val earlyLeave = rec.departure?.let { maxOf(0, s.endOf(index) - it) } ?: 0
        return maxOf(0, arrivalLate + earlyLeave - s.graceMinutes)
    }

    /** Recalcule et enregistre en mémoire le retard combiné de chaque séance. */
    fun normalizeDay(day: DayRecord, s: AppSettings = settings()): DayRecord {
        fun norm(i: Int, r: SessionRecord): SessionRecord =
            if (r.arrival == null) r.copy(late = null)
            else r.copy(late = sessionLate(r, i, s))
        return day.copy(s1 = norm(0, day.s1), s2 = norm(1, day.s2))
    }

    fun saveNote(date: LocalDate, note: String) {
        val current = loadDay(date)
        val updated = current.withNote(note.trim())
        if (!updated.isPointed() && updated.note.isBlank() &&
            updated.s1.departure == null && updated.s2.departure == null
        ) {
            clearDay(date)
        } else {
            saveDay(date, updated)
        }
    }

    fun clearDay(date: LocalDate) {
        prefs.edit().remove(DAY_PREFIX + date.toString()).apply()
    }

    /** Jours d'une plage inclusive (mois hébraïque : du 1er au 29/30). */
    fun monthDays(start: LocalDate, end: LocalDate): List<Pair<LocalDate, DayRecord>> {
        val result = ArrayList<Pair<LocalDate, DayRecord>>()
        var d = start
        while (!d.isAfter(end)) {
            result.add(d to loadDay(d))
            d = d.plusDays(1)
        }
        return result
    }

    /** Totalise uniquement les jours qui comptent (dimanche à jeudi). */
    fun monthStats(start: LocalDate, end: LocalDate): MonthStats {
        var total = 0
        var s1 = 0
        var s2 = 0
        var lateDays = 0
        var pointed = 0
        val s = settings()
        for ((date, rec) in monthDays(start, end)) {
            if (!isSchoolDay(date)) continue
            val l1 = if (rec.s1.arrival != null) sessionLate(rec.s1, 0, s) else 0
            val l2 = if (rec.s2.arrival != null) sessionLate(rec.s2, 1, s) else 0
            if (rec.s1.arrival != null) pointed++
            if (rec.s2.arrival != null) pointed++
            s1 += l1
            s2 += l2
            total += l1 + l2
            if (l1 > 0 || l2 > 0) lateDays++
        }
        return MonthStats(total, s1, s2, lateDays, pointed)
    }

    fun hebrewMonthStats(month: HebrewMonth): MonthStats = monthStats(month.start, month.end)

    // ---------- Horaires & jours ----------

    /** Les horaires ne comptent que du dimanche au jeudi. */
    fun isSchoolDay(date: LocalDate): Boolean {
        val d = date.dayOfWeek
        return d != DayOfWeek.FRIDAY && d != DayOfWeek.SATURDAY
    }

    /** Arrivée possible de 30 min avant le début jusqu'à la fin du seder. */
    fun canRecordArrival(now: Int, session: Int, s: AppSettings): Boolean =
        now in (s.startOf(session) - ARRIVAL_LEAD_MINUTES)..s.endOf(session)

    /** Départ possible pendant les horaires du seder (début → fin). */
    fun canRecordDeparture(now: Int, session: Int, s: AppSettings): Boolean =
        now in s.startOf(session)..s.endOf(session)

    fun lateMinutes(arrival: Int?, start: Int, grace: Int): Int =
        if (arrival == null) 0 else maxOf(0, arrival - start - grace)

    fun formatTime(minutes: Int): String =
        String.format(Locale.FRANCE, "%02d:%02d", minutes / 60, minutes % 60)

    /** Plage horaire protégée des effets bidi (hébreu). */
    fun timeRange(start: Int, end: Int): String =
        "\u2066" + formatTime(start) + " → " + formatTime(end) + "\u2069"

    fun currentMinutes(): Int = LocalTime.now().let { it.hour * 60 + it.minute }

    /**
     * Lettre hébraïque du seder : א pour le premier, ב pour le second.
     * Encadrée par des isolateurs Unicode (LRI/PDI) pour ne pas inverser
     * l'ordre des heures et du texte latin qui l'entourent.
     */
    fun sederLetter(index: Int): String = "\u2066" + (if (index == 0) "א" else "ב") + "\u2069"

    fun sederName(context: Context, index: Int): String =
        context.getString(R.string.seder_name, sederLetter(index))

    /** Seder א tant qu'on n'a pas dépassé sa fin, sinon Seder ב. */
    fun activeSession(now: Int, s: AppSettings): Int = if (now <= s.s1End) 0 else 1

    fun formatDuration(context: Context, minutes: Int): String {
        if (minutes < 60) return context.getString(R.string.min_fmt, minutes)
        val h = minutes / 60
        val m = minutes % 60
        return if (m == 0) context.getString(R.string.hour_fmt, h)
        else context.getString(R.string.hour_min_fmt, h, m)
    }

    // ---------- Langue ----------

    /** Langue enregistrée : "fr" (défaut) ou "he". */
    fun savedLanguage(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("uiLang", "fr")
            ?.takeIf { it == "he" || it == "fr" } ?: "fr"

    fun saveLanguage(context: Context, lang: String) {
        prefs.edit().putString("uiLang", lang).apply()
    }

    /** Enveloppe le contexte avec la langue enregistrée (config + direction RTL/LTR). */
    fun localizedContext(base: Context): Context {
        val loc = if (savedLanguage(base) == "he") Locale("he", "IL") else Locale.FRENCH
        Locale.setDefault(loc)
        val config = Configuration(base.resources.configuration)
        config.setLocale(loc)
        config.setLayoutDirection(loc)
        return base.createConfigurationContext(config)
    }

    /** Locale réellement appliquée à l'application (fr par défaut, he en hébreu). */
    fun uiLocale(context: Context): Locale {
        val l = context.resources.configuration.locales[0]
        // Android expose l'hébreu sous le code historique « iw » ou moderne « he ».
        return if (l.language == "he" || l.language == "iw") Locale("he", "IL") else Locale.FRENCH
    }

    fun isRtl(context: Context): Boolean = uiLocale(context).language == "he"
}
