package com.aleph.pointage

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.TimePicker
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

class MonthActivity : AppCompatActivity() {

    private var year: Int = 0
    private var month: Int = 0

    private lateinit var tvMonthLabel: TextView
    private lateinit var tvMonthBig: TextView
    private lateinit var tvMonthBigSub: TextView
    private lateinit var tvStatS1: TextView
    private lateinit var tvStatS2: TextView
    private lateinit var tvStatLateDays: TextView
    private lateinit var rvDays: RecyclerView
    private lateinit var tvEmpty: TextView

    private var editDialog: AlertDialog? = null

    private val adapter = DayAdapter { date -> showEditDialog(date) }

    companion object {
        /** Date ISO (yyyy-MM-dd) d'une journée à ouvrir directement en édition. */
        const val EXTRA_DATE = "extra_date"
    }

    private fun locale() = DataStore.uiLocale(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DataStore.init(this)
        setContentView(R.layout.activity_month)

        val initialDate = intent.getStringExtra(EXTRA_DATE)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val now = YearMonth.from(initialDate ?: LocalDate.now())
        year = now.year
        month = now.monthValue

        tvMonthLabel = findViewById(R.id.tvMonthLabel)
        tvMonthBig = findViewById(R.id.tvMonthBig)
        tvMonthBigSub = findViewById(R.id.tvMonthBigSub)
        tvStatS1 = findViewById(R.id.tvStatS1)
        tvStatS2 = findViewById(R.id.tvStatS2)
        tvStatLateDays = findViewById(R.id.tvStatLateDays)
        rvDays = findViewById(R.id.rvDays)
        tvEmpty = findViewById(R.id.tvEmpty)

        rvDays.layoutManager = LinearLayoutManager(this)
        rvDays.adapter = adapter
        rvDays.itemAnimator = null

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnMonthSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<View>(R.id.btnPrevMonth).setOnClickListener { shiftMonth(-1) }
        findViewById<View>(R.id.btnNextMonth).setOnClickListener { shiftMonth(1) }
        findViewById<View>(R.id.btnAddDay).setOnClickListener { pickDateToEdit() }

        refresh()

        // Ouverture directe d'une journée (ex. : depuis « Derniers jours » de l'accueil)
        if (initialDate != null) {
            rvDays.post { showEditDialog(initialDate) }
        }
    }

    /** Permet de choisir n'importe quelle date (mois précédents compris) puis de saisir ses heures. */
    private fun pickDateToEdit() {
        val today = LocalDate.now()
        val initial = if (today.year == year && today.monthValue == month) today
        else LocalDate.of(year, month, 1)
        DatePickerDialog(
            this,
            { _, y, m, d ->
                val date = LocalDate.of(y, m + 1, d)
                if (date.year != year || date.monthValue != month) {
                    year = date.year
                    month = date.monthValue
                    refresh()
                }
                showEditDialog(date)
            },
            initial.year,
            initial.monthValue - 1,
            initial.dayOfMonth
        ).show()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun shiftMonth(delta: Int) {
        val ym = YearMonth.of(year, month).plusMonths(delta.toLong())
        year = ym.year
        month = ym.monthValue
        refresh()
    }

    private fun refresh() {
        val locale = locale()
        val ym = YearMonth.of(year, month)
        val settings = DataStore.settings()
        val stats = DataStore.monthStats(year, month)

        val monthName = ym.month.getDisplayName(TextStyle.FULL, locale)
        tvMonthLabel.text = "${monthName.replaceFirstChar { it.uppercase(locale) }} $year".uppercase(locale)

        tvMonthBig.text = getString(R.string.min_fmt, stats.total)
        tvMonthBigSub.text = if (stats.total >= 60) {
            getString(R.string.month_total_sub_hours, DataStore.formatDuration(this, stats.total))
        } else {
            getString(R.string.month_total_sub_plain)
        }
        tvStatS1.text = getString(R.string.min_fmt, stats.s1Total)
        tvStatS2.text = getString(R.string.min_fmt, stats.s2Total)
        tvStatLateDays.text = getString(R.string.days_fmt, stats.lateDays)

        val today = LocalDate.now()
        val days = DataStore.monthDays(year, month)
        val length = ym.lengthOfMonth()
        val items = (1..length).map { d ->
            val date = LocalDate.of(year, month, d)
            MonthDayItem(
                date = date,
                record = days[d] ?: DayRecord(),
                settings = settings,
                isToday = today.year == year && today.monthValue == month && today.dayOfMonth == d
            )
        }
        adapter.submit(items)
        tvEmpty.visibility = if (stats.pointedSessions == 0) View.VISIBLE else View.GONE
        if (today.year == year && today.monthValue == month) {
            rvDays.scrollToPosition((today.dayOfMonth - 2).coerceAtLeast(0))
        } else {
            rvDays.scrollToPosition(0)
        }
    }

    // ---------- Édition d'une journée ----------

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun showEditDialog(date: LocalDate) {
        val s = DataStore.settings()
        val day = DataStore.loadDay(date)
        val locale = locale()
        val fullFormat = DateTimeFormatter.ofPattern(getString(R.string.date_pattern_full_year), locale)
        val schoolDay = DataStore.isSchoolDay(date)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(4), dp(22), dp(4))
        }

        if (!schoolDay) {
            val note = TextView(this).apply {
                text = getString(R.string.hero_rest_detail)
                setTextColor(ContextCompat.getColor(context, R.color.warning))
                textSize = 12f
                setPadding(0, dp(6), 0, dp(2))
            }
            container.addView(note)
        }

        for (i in 0..1) {
            val rec = day.session(i)
            val start = s.startOf(i)
            val end = s.endOf(i)

            val header = TextView(this).apply {
                text = getString(
                    R.string.seder_header,
                    DataStore.sederLetter(i),
                    DataStore.timeRange(start, end)
                )
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                textSize = 11f
                letterSpacing = 0.08f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                setPadding(0, dp(14), 0, dp(4))
            }
            container.addView(header)

            container.addView(
                buildEditRow(
                    label = getString(R.string.edit_arrival),
                    value = rec.arrival?.let { DataStore.formatTime(it) } ?: getString(R.string.edit_not_pointed),
                    chipText = if (rec.arrival != null) {
                        val late = rec.late ?: 0
                        if (late > 0) getString(R.string.chip_late, late) else getString(R.string.chip_ontime)
                    } else null,
                    chipKind = when {
                        rec.arrival == null -> 0
                        (rec.late ?: 0) > 0 -> 2
                        else -> 1
                    },
                    onEdit = {
                        pickTime(rec.arrival ?: start) { minute -> setArrival(date, i, minute) }
                    },
                    onClear = if (rec.arrival != null) {
                        { clearSession(date, i) }
                    } else null
                )
            )

            if (rec.arrival != null) {
                container.addView(
                    buildEditRow(
                        label = getString(R.string.edit_departure, DataStore.formatTime(end)),
                        value = rec.departure?.let { DataStore.formatTime(it) } ?: getString(R.string.edit_normal_end),
                        chipText = if (rec.departure != null) getString(R.string.chip_early) else null,
                        chipKind = if (rec.departure != null) 2 else 0,
                        onEdit = {
                            pickTime(rec.departure ?: end) { minute -> setDeparture(date, i, minute) }
                        },
                        onClear = if (rec.departure != null) {
                            { clearDeparture(date, i) }
                        } else null
                    )
                )
            }
        }

        editDialog = MaterialAlertDialogBuilder(this)
            .setTitle(date.format(fullFormat).replaceFirstChar { it.uppercase(locale) })
            .setView(container)
            .setPositiveButton(R.string.close, null)
            .setNeutralButton(R.string.delete_all) { _, _ ->
                val d = DataStore.loadDay(date)
                CalendarSync.deleteEvent(this, d.s1.eventId)
                CalendarSync.deleteEvent(this, d.s2.eventId)
                DataStore.clearDay(date)
                Toast.makeText(this, getString(R.string.edit_cleared_toast), Toast.LENGTH_SHORT).show()
                refresh()
                showEditDialog(date)
            }
            .create()
        editDialog?.show()
    }

    private fun buildEditRow(
        label: String,
        value: String,
        chipText: String?,
        chipKind: Int, // 0 = neutre, 1 = succès, 2 = avertissement
        onEdit: () -> Unit,
        onClear: (() -> Unit)?
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
            isClickable = true
            setOnClickListener { onEdit() }
        }
        val labelView = TextView(this).apply {
            text = label
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        row.addView(labelView)

        if (chipText != null) {
            val chip = TextView(this).apply {
                text = chipText
                textSize = 11f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                setPadding(dp(9), dp(4), dp(9), dp(4))
                when (chipKind) {
                    1 -> {
                        setTextColor(ContextCompat.getColor(context, R.color.success))
                        setBackgroundResource(R.drawable.bg_pill_success)
                    }
                    2 -> {
                        setTextColor(ContextCompat.getColor(context, R.color.warning))
                        setBackgroundResource(R.drawable.bg_pill_warning)
                    }
                    else -> {
                        setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                        setBackgroundResource(R.drawable.bg_pill_neutral)
                    }
                }
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.marginStart = dp(6)
            row.addView(chip, lp)
        }

        val valueView = TextView(this).apply {
            text = value
            textSize = 13f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setTextColor(
                if (chipKind == 0 && chipText == null)
                    ContextCompat.getColor(context, R.color.text_secondary)
                else ContextCompat.getColor(context, R.color.primary)
            )
            setBackgroundResource(R.drawable.bg_pill_soft)
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        val vlp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        vlp.marginStart = dp(6)
        row.addView(valueView, vlp)

        if (onClear != null) {
            val clear = TextView(this).apply {
                text = "✕"
                textSize = 13f
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                setPadding(dp(10), dp(8), dp(2), dp(8))
                setOnClickListener { onClear() }
            }
            row.addView(clear)
        }
        return row
    }

    private fun pickTime(initial: Int, onPick: (Int) -> Unit) {
        TimePickerDialog(
            this,
            { _: TimePicker, h: Int, m: Int -> onPick(h * 60 + m) },
            initial / 60,
            initial % 60,
            true
        ).show()
    }

    private fun afterChange(date: LocalDate) {
        editDialog?.dismiss()
        refresh()
        showEditDialog(date)
    }

    private fun setArrival(date: LocalDate, index: Int, minute: Int) {
        val s = DataStore.settings()
        var day = DataStore.loadDay(date)
        var rec = day.session(index)
        rec = rec.copy(
            arrival = minute,
            late = DataStore.lateMinutes(minute, s.startOf(index), s.graceMinutes)
        )
        if (rec.departure != null && rec.departure!! < minute) rec = rec.copy(departure = null)
        day = day.withSession(index, rec)
        DataStore.saveDay(date, day)
        val ev = CalendarSync.sync(this, date, index, rec, s)
        if (ev != null) {
            rec = rec.copy(eventId = ev)
            day = day.withSession(index, rec)
            DataStore.saveDay(date, day)
        }
        afterChange(date)
    }

    private fun setDeparture(date: LocalDate, index: Int, minute: Int) {
        val s = DataStore.settings()
        var day = DataStore.loadDay(date)
        val rec = day.session(index)
        if (rec.arrival == null) return
        var updated = rec.copy(departure = minute)
        day = day.withSession(index, updated)
        DataStore.saveDay(date, day)
        val ev = CalendarSync.sync(this, date, index, updated, s)
        if (ev != null) {
            updated = updated.copy(eventId = ev)
            day = day.withSession(index, updated)
            DataStore.saveDay(date, day)
        }
        afterChange(date)
    }

    private fun clearDeparture(date: LocalDate, index: Int) {
        val s = DataStore.settings()
        var day = DataStore.loadDay(date)
        val rec = day.session(index)
        if (rec.arrival == null) return
        var updated = rec.copy(departure = null)
        day = day.withSession(index, updated)
        DataStore.saveDay(date, day)
        val ev = CalendarSync.sync(this, date, index, updated, s)
        if (ev != null) {
            updated = updated.copy(eventId = ev)
            day = day.withSession(index, updated)
            DataStore.saveDay(date, day)
        }
        afterChange(date)
    }

    private fun clearSession(date: LocalDate, index: Int) {
        var day = DataStore.loadDay(date)
        val rec = day.session(index)
        CalendarSync.deleteEvent(this, rec.eventId)
        day = day.withSession(index, SessionRecord())
        if (!day.isPointed()) DataStore.clearDay(date) else DataStore.saveDay(date, day)
        afterChange(date)
    }
}
