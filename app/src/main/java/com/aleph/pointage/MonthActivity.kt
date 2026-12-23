package com.aleph.pointage

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.TimePicker
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

class MonthActivity : AppCompatActivity() {

    /** Date de référence de la vue courante (mois hébraïque ou grégorien selon le réglage). */
    private lateinit var anchorDate: LocalDate

    private lateinit var tvMonthLabel: TextView
    private lateinit var tvMonthRange: TextView
    private lateinit var tvMonthBig: TextView
    private lateinit var tvMonthBigSub: TextView
    private lateinit var tvStatS1: TextView
    private lateinit var tvStatS2: TextView
    private lateinit var tvStatLateDays: TextView
    private lateinit var weekHeader: LinearLayout
    private lateinit var grid: LinearLayout
    private lateinit var tvEmpty: TextView

    private var editDialog: AlertDialog? = null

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
        anchorDate = initialDate ?: LocalDate.now()

        tvMonthLabel = findViewById(R.id.tvMonthLabel)
        tvMonthRange = findViewById(R.id.tvMonthRange)
        tvMonthBig = findViewById(R.id.tvMonthBig)
        tvMonthBigSub = findViewById(R.id.tvMonthBigSub)
        tvStatS1 = findViewById(R.id.tvStatS1)
        tvStatS2 = findViewById(R.id.tvStatS2)
        tvStatLateDays = findViewById(R.id.tvStatLateDays)
        weekHeader = findViewById(R.id.weekHeader)
        grid = findViewById(R.id.layoutCalendarGrid)
        tvEmpty = findViewById(R.id.tvEmpty)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnMonthSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<View>(R.id.btnPrevMonth).setOnClickListener { shiftMonth(-1) }
        findViewById<View>(R.id.btnNextMonth).setOnClickListener { shiftMonth(1) }
        findViewById<View>(R.id.btnAddDay).setOnClickListener { pickDateToEdit() }

        refresh()

        if (initialDate != null) {
            grid.post { showEditDialog(initialDate) }
        }
    }

    /** Bornes du mois affiché : mois hébraïque ou mois grégorien selon le réglage. */
    private fun viewBounds(settings: AppSettings): Pair<LocalDate, LocalDate> {
        return if (settings.hebrewCalendar) {
            val m = HebrewDates.monthContaining(anchorDate)
            m.start to m.end
        } else {
            val ym = YearMonth.from(anchorDate)
            ym.atDay(1) to ym.atEndOfMonth()
        }
    }

    /** Choisir n'importe quelle date (mois précédents compris) puis saisir ses heures. */
    private fun pickDateToEdit() {
        val today = LocalDate.now()
        val (start, end) = viewBounds(DataStore.settings())
        val initial = if (!today.isBefore(start) && !today.isAfter(end)) today else start
        DatePickerDialog(
            this,
            { _, y, m, d ->
                val date = LocalDate.of(y, m + 1, d)
                anchorDate = date
                refresh()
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
        if (DataStore.settings().hebrewCalendar) {
            anchorDate = HebrewDates.shift(HebrewDates.monthContaining(anchorDate), delta).start
        } else {
            anchorDate = YearMonth.from(anchorDate).plusMonths(delta.toLong()).atDay(1)
        }
        refresh()
    }

    private fun refresh() {
        val locale = locale()
        val settings = DataStore.settings()
        val (start, end) = viewBounds(settings)
        val stats = DataStore.monthStats(start, end)

        if (settings.hebrewCalendar) {
            val month = HebrewDates.monthContaining(anchorDate)
            tvMonthLabel.text = HebrewDates.label(this, month)
            tvMonthRange.text = HebrewDates.periodLabel(this, month) +
                "\n" + HebrewDates.gregorianRange(month, locale)
        } else {
            val ym = YearMonth.from(anchorDate)
            tvMonthLabel.text = HebrewDates.gregorianMonthTitle(ym, locale)
            tvMonthRange.text = HebrewDates.gregorianMonthRange(ym, locale)
        }
        tvMonthBig.text = getString(R.string.min_fmt, stats.total)
        tvMonthBigSub.text = getString(R.string.month_total_sub_pointed, stats.pointedSessions)
        tvStatS1.text = getString(R.string.min_fmt, stats.s1Total)
        tvStatS2.text = getString(R.string.min_fmt, stats.s2Total)
        tvStatLateDays.text = getString(R.string.days_fmt, stats.lateDays)

        buildWeekHeader(locale)
        buildGrid(start, end, settings, locale)
        tvEmpty.visibility = if (stats.pointedSessions == 0) View.VISIBLE else View.GONE
    }

    private fun buildWeekHeader(locale: java.util.Locale) {
        weekHeader.removeAllViews()
        val hebrew = locale.language == "he" || locale.language == "iw"
        val labels = if (hebrew) {
            listOf("א׳", "ב׳", "ג׳", "ד׳", "ה׳", "ו׳", "ש׳")
        } else {
            listOf("D", "L", "M", "M", "J", "V", "S")
        }
        for (label in labels) {
            weekHeader.addView(TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                textSize = 11f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
        }
    }

    /** Grille compacte : tout le mois visible d'un coup (1 → 29/30 en hébraïque, 1 → 28/31 en grégorien). */
    private fun buildGrid(start: LocalDate, end: LocalDate, settings: AppSettings, locale: java.util.Locale) {
        grid.removeAllViews()
        val today = LocalDate.now()
        val days = DataStore.monthDays(start, end)
        val firstDow = start.dayOfWeek.value % 7 // dimanche = 0
        var week = 0
        while (week * 7 < days.size + firstDow) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                if (week > 0) setPadding(0, dp(4), 0, 0)
            }
            for (col in 0..6) {
                val positionInMonth = week * 7 + col - firstDow
                if (positionInMonth < 0 || positionInMonth >= days.size) {
                    row.addView(View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
                    })
                } else {
                    val (date, record) = days[positionInMonth]
                    val dayNumber = positionInMonth + 1
                    val label = if (settings.hebrewCalendar) {
                        HebrewDates.dayLabel(dayNumber, locale)
                    } else {
                        dayNumber.toString()
                    }
                    row.addView(buildDayCell(date, label, record, settings, locale, today))
                }
            }
            grid.addView(row)
            week++
        }
    }

    private fun buildDayCell(
        date: LocalDate,
        dayLabel: String,
        record: DayRecord,
        settings: AppSettings,
        locale: java.util.Locale,
        today: LocalDate
    ): View {
        val schoolDay = DataStore.isSchoolDay(date)
        val total = if (schoolDay) {
            DataStore.sessionLate(record.s1, 0, settings) + DataStore.sessionLate(record.s2, 1, settings)
        } else 0
        val isToday = date == today

        val bg = when {
            isToday -> R.drawable.bg_cell_today
            !schoolDay -> R.drawable.bg_cell_rest
            total > 0 -> R.drawable.bg_cell_late
            record.isPointed() -> R.drawable.bg_cell_ok
            else -> R.drawable.bg_cell_none
        }

        val frame = android.widget.FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                marginStart = dp(2)
                marginEnd = dp(2)
            }
            setBackgroundResource(bg)
            isClickable = true
            isFocusable = true
            setOnClickListener { showEditDialog(date) }
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        content.addView(TextView(this).apply {
            text = dayLabel
            gravity = Gravity.CENTER
            textSize = 13f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setTextColor(
                ContextCompat.getColor(
                    context,
                    if (!schoolDay) R.color.text_secondary else R.color.primary_dark
                )
            )
        })

        val status = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 8f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            when {
                !schoolDay -> {
                    text = "–"
                    setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                }
                total > 0 -> {
                    text = "-$total"
                    setTextColor(ContextCompat.getColor(context, R.color.warning))
                }
                else -> {
                    text = "✓"
                    setTextColor(ContextCompat.getColor(context, R.color.success))
                }
            }
        }
        content.addView(status)
        frame.addView(content)

        if (record.note.isNotBlank()) {
            frame.addView(View(this).apply {
                setBackgroundResource(R.drawable.bg_note_dot)
                layoutParams = android.widget.FrameLayout.LayoutParams(dp(6), dp(6), Gravity.TOP or Gravity.END).apply {
                    topMargin = dp(5)
                    marginEnd = dp(5)
                }
            })
        }
        return frame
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
            container.addView(TextView(this).apply {
                text = getString(R.string.hero_rest_detail)
                setTextColor(ContextCompat.getColor(context, R.color.warning))
                textSize = 12f
                setPadding(0, dp(6), 0, dp(2))
            })
        }

        for (i in 0..1) {
            val rec = day.session(i)
            val start = s.startOf(i)
            val end = s.endOf(i)

            container.addView(TextView(this).apply {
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
            })

            container.addView(
                buildEditRow(
                    label = getString(R.string.edit_arrival),
                    value = rec.arrival?.let { DataStore.formatTime(it) } ?: getString(R.string.edit_not_pointed),
                    chipText = if (rec.arrival != null) {
                        val late = DataStore.lateMinutes(rec.arrival, start, s.graceMinutes)
                        if (late > 0) getString(R.string.chip_late, late) else getString(R.string.chip_ontime)
                    } else null,
                    chipKind = when {
                        rec.arrival == null -> 0
                        DataStore.lateMinutes(rec.arrival, start, s.graceMinutes) > 0 -> 2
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
                val earlyMinutes = rec.departure?.let { maxOf(0, end - it) } ?: 0
                container.addView(
                    buildEditRow(
                        label = getString(R.string.edit_departure, DataStore.formatTime(end)),
                        value = rec.departure?.let { DataStore.formatTime(it) } ?: getString(R.string.edit_normal_end),
                        chipText = when {
                            rec.departure == null -> null
                            earlyMinutes > 0 -> getString(R.string.chip_early_min, earlyMinutes)
                            else -> getString(R.string.chip_ontime)
                        },
                        chipKind = when {
                            rec.departure == null -> 0
                            earlyMinutes > 0 -> 2
                            else -> 1
                        },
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

        // Note libre pour la journée (visible aussi dans la grille du mois).
        container.addView(TextView(this).apply {
            text = getString(R.string.note_label)
            setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            textSize = 11f
            letterSpacing = 0.08f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setPadding(0, dp(16), 0, dp(5))
        })
        val noteInput = EditText(this).apply {
            setText(day.note)
            hint = getString(R.string.note_hint)
            textSize = 14f
            minLines = 2
            maxLines = 5
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            setHintTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            setBackgroundResource(R.drawable.bg_note_field)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    DataStore.saveNote(date, s?.toString() ?: "")
                }
            })
        }
        container.addView(noteInput)

        editDialog = MaterialAlertDialogBuilder(this)
            .setTitle(
                date.format(fullFormat).replaceFirstChar { it.uppercase(locale) } +
                    if (s.hebrewCalendar) " · " + HebrewDates.fullLabel(date, locale) else ""
            )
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
        rec = rec.copy(arrival = minute)
        if (rec.departure != null && rec.departure!! < minute) rec = rec.copy(departure = null)
        rec = rec.copy(late = DataStore.sessionLate(rec, index, s))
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
        updated = updated.copy(late = DataStore.sessionLate(updated, index, s))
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
        updated = updated.copy(late = DataStore.sessionLate(updated, index, s))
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
        if (!day.isPointed() && day.note.isBlank()) DataStore.clearDay(date) else DataStore.saveDay(date, day)
        afterChange(date)
    }
}
