package com.aleph.pointage

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.os.Bundle
import android.view.View
import android.graphics.Typeface
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate
import android.widget.TimePicker
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch

class SettingsActivity : AppCompatActivity() {

    private var settings = AppSettings()
    private var updating = false

    private lateinit var tvS1Start: TextView
    private lateinit var tvS1End: TextView
    private lateinit var tvS2Start: TextView
    private lateinit var tvS2End: TextView
    private lateinit var tvReminderTime: TextView
    private lateinit var tvReminderInfo: TextView
    private lateinit var tvGraceValue: TextView
    private lateinit var tvGraceInfo: TextView
    private lateinit var tvCalendarName: TextView
    private lateinit var tvCalendarDesc: TextView
    private lateinit var swReminder: MaterialSwitch
    private lateinit var swCalendar: MaterialSwitch
    private lateinit var swHebrewCalendar: MaterialSwitch
    private lateinit var tvLangFrCheck: TextView
    private lateinit var tvLangHeCheck: TextView

    private val calendarPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.all { it }) {
                showCalendarPicker()
            } else {
                Toast.makeText(this, getString(R.string.toast_cal_perm_denied), Toast.LENGTH_SHORT).show()
                render()
            }
        }

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri == null) return@registerForActivityResult
            val (text, count) = CsvBackup.export()
            val ok = runCatching {
                contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            }.isSuccess
            setCsvInfo(if (ok) getString(R.string.csv_export_done, count) else getString(R.string.csv_bad))
        }

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            val text = runCatching {
                contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (text == null) {
                setCsvInfo(getString(R.string.csv_bad))
                return@registerForActivityResult
            }
            val plan = CsvBackup.plan(text)
            if (plan.rows.isEmpty()) {
                setCsvInfo(getString(R.string.csv_bad))
            } else if (plan.conflicts.isEmpty()) {
                applyPlan(plan, false)
            } else {
                showConflicts(plan)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DataStore.init(this)
        setContentView(R.layout.activity_settings)
        settings = DataStore.settings()

        tvS1Start = findViewById(R.id.tvS1Start)
        tvS1End = findViewById(R.id.tvS1End)
        tvS2Start = findViewById(R.id.tvS2Start)
        tvS2End = findViewById(R.id.tvS2End)
        tvReminderTime = findViewById(R.id.tvReminderTime)
        tvReminderInfo = findViewById(R.id.tvReminderInfo)
        tvGraceValue = findViewById(R.id.tvGraceValue)
        tvGraceInfo = findViewById(R.id.tvGraceInfo)
        tvCalendarName = findViewById(R.id.tvCalendarName)
        tvCalendarDesc = findViewById(R.id.tvCalendarDesc)
        swReminder = findViewById(R.id.swReminder)
        swCalendar = findViewById(R.id.swCalendar)
        swHebrewCalendar = findViewById(R.id.swHebrewCalendar)
        tvLangFrCheck = findViewById(R.id.tvLangFrCheck)
        tvLangHeCheck = findViewById(R.id.tvLangHeCheck)

        tvCalendarDesc.text = getString(
            R.string.calendar_desc,
            DataStore.sederName(this, 0),
            DataStore.sederName(this, 1)
        )

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<View>(R.id.rowS1Start).setOnClickListener {
            pickTime(settings.s1Start) { settings = settings.copy(s1Start = it); persist() }
        }
        findViewById<View>(R.id.rowS1End).setOnClickListener {
            pickTime(settings.s1End) { settings = settings.copy(s1End = it); persist() }
        }
        findViewById<View>(R.id.rowS2Start).setOnClickListener {
            pickTime(settings.s2Start) { settings = settings.copy(s2Start = it); persist() }
        }
        findViewById<View>(R.id.rowS2End).setOnClickListener {
            pickTime(settings.s2End) { settings = settings.copy(s2End = it); persist() }
        }
        findViewById<View>(R.id.rowReminderTime).setOnClickListener {
            pickTime(settings.reminderMinute) { settings = settings.copy(reminderMinute = it); persist() }
        }

        findViewById<View>(R.id.rowLangFr).setOnClickListener { changeLanguage("fr") }
        findViewById<View>(R.id.rowLangHe).setOnClickListener { changeLanguage("he") }

        swReminder.setOnCheckedChangeListener { _, checked ->
            if (updating) return@setOnCheckedChangeListener
            settings = settings.copy(reminderEnabled = checked)
            persist()
        }
        swCalendar.setOnCheckedChangeListener { _, checked ->
            if (updating) return@setOnCheckedChangeListener
            if (checked) {
                if (CalendarSync.hasPermission(this)) {
                    showCalendarPicker()
                } else {
                    calendarPermLauncher.launch(
                        arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                    )
                }
            } else {
                settings = settings.copy(calendarEnabled = false)
                persist()
            }
        }
        swHebrewCalendar.setOnCheckedChangeListener { _, checked ->
            if (updating) return@setOnCheckedChangeListener
            settings = settings.copy(hebrewCalendar = checked)
            persist()
        }
        findViewById<View>(R.id.rowCollel).setOnClickListener { editCollelName() }
        findViewById<View>(R.id.rowExport).setOnClickListener {
            exportLauncher.launch("nohehout-" + LocalDate.now() + ".csv")
        }
        findViewById<View>(R.id.rowImport).setOnClickListener { importLauncher.launch(arrayOf("*/*")) }
        findViewById<View>(R.id.rowAuto).setOnClickListener {
            startActivity(android.content.Intent(this, AutomationActivity::class.java))
        }
        findViewById<View>(R.id.rowCalendar).setOnClickListener {
            if (CalendarSync.hasPermission(this)) {
                showCalendarPicker()
            } else {
                calendarPermLauncher.launch(
                    arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                )
            }
        }

        findViewById<View>(R.id.btnGraceMinus).setOnClickListener { changeGrace(-1) }
        findViewById<View>(R.id.btnGracePlus).setOnClickListener { changeGrace(1) }

        render()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun changeLanguage(lang: String) {
        if (DataStore.savedLanguage(this) == lang) return
        DataStore.saveLanguage(this, lang)
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
        Notifications.ensureChannel(this)
    }

    private fun changeGrace(delta: Int) {
        settings = settings.copy(graceMinutes = (settings.graceMinutes + delta).coerceIn(0, 60))
        persist()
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

    private fun persist() {
        DataStore.saveSettings(settings)
        Notifications.scheduleReminder(this, settings)
        render()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun setCsvInfo(text: String) {
        findViewById<TextView>(R.id.tvCsvInfo).text = text
    }

    private fun editCollelName() {
        val input = EditText(this).apply {
            setText(DataStore.collelName())
            setSingleLine()
            setPadding(dp(20), dp(12), dp(20), dp(12))
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.collel_dialog_title)
            .setView(input)
            .setPositiveButton(R.string.collel_save) { _, _ ->
                DataStore.setCollelName(input.text.toString())
                render()
            }
            .setNegativeButton(R.string.csv_cancel, null)
            .show()
    }

    private fun applyPlan(plan: CsvBackup.Plan, replaceAll: Boolean?) {
        val count = CsvBackup.apply(plan, replaceAll)
        setCsvInfo(getString(R.string.csv_import_done, count, plan.skipped))
        render()
    }

    private fun showConflicts(plan: CsvBackup.Plan) {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }
        content.addView(TextView(this).apply {
            text = getString(R.string.csv_conflict_desc)
            textSize = 14f
        })
        val rows = plan.conflicts.map { c ->
            val label = TextView(this).apply {
                val field = getString(if (c.field == "a") R.string.csv_arrival else R.string.csv_departure)
                text = "${c.date} · ${getString(R.string.csv_seder, c.index + 1)} · $field"
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(12), 0, dp(4))
            }
            val current = Button(this).apply { isAllCaps = false }
            val incoming = Button(this).apply { isAllCaps = false }
            val pair = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(current)
                addView(incoming)
            }
            content.addView(label)
            content.addView(pair)
            Triple(c, current, incoming)
        }
        fun refresh() {
            rows.forEach { (c, current, incoming) ->
                val curText = getString(R.string.csv_current) + " : " + DataStore.formatTime(c.current)
                val newText = getString(R.string.csv_incoming) + " : " + DataStore.formatTime(c.incoming)
                current.text = (if (!c.useNew) "● " else "") + curText
                incoming.text = (if (c.useNew) "● " else "") + newText
            }
        }
        rows.forEach { (c, current, incoming) ->
            current.setOnClickListener { c.useNew = false; refresh() }
            incoming.setOnClickListener { c.useNew = true; refresh() }
        }
        content.addView(Button(this).apply {
            isAllCaps = false
            text = getString(R.string.csv_keep_all)
            setOnClickListener { plan.conflicts.forEach { it.useNew = false }; refresh() }
        })
        refresh()
        val scroll = ScrollView(this).apply { addView(content) }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.csv_conflict_title)
            .setView(scroll)
            .setPositiveButton(R.string.csv_apply) { _, _ -> applyPlan(plan, null) }
            .setNeutralButton(R.string.csv_replace_all) { _, _ -> applyPlan(plan, true) }
            .setNegativeButton(R.string.csv_cancel) { _, _ -> setCsvInfo(getString(R.string.csv_import_cancelled)) }
            .show()
    }

    private fun render() {
        updating = true
        findViewById<TextView>(R.id.tvCollelName).text = DataStore.collelName()
        tvS1Start.text = DataStore.formatTime(settings.s1Start)
        tvS1End.text = DataStore.formatTime(settings.s1End)
        tvS2Start.text = DataStore.formatTime(settings.s2Start)
        tvS2End.text = DataStore.formatTime(settings.s2End)
        tvReminderTime.text = DataStore.formatTime(settings.reminderMinute)
        swReminder.isChecked = settings.reminderEnabled
        tvReminderInfo.text = if (settings.reminderEnabled) {
            getString(R.string.reminder_on_info, DataStore.formatTime(settings.reminderMinute))
        } else {
            getString(R.string.reminder_off_info)
        }
        tvGraceValue.text = getString(R.string.min_fmt, settings.graceMinutes)
        tvGraceInfo.text = if (settings.graceMinutes == 0) {
            getString(R.string.grace_zero_info)
        } else {
            getString(R.string.grace_info, settings.graceMinutes)
        }
        val calActive = settings.calendarEnabled && settings.calendarId >= 0
        swCalendar.isChecked = calActive
        tvCalendarName.text = if (calActive) {
            settings.calendarLabel.ifBlank { getString(R.string.calendar_fallback) }
        } else {
            getString(R.string.calendar_none)
        }
        swHebrewCalendar.isChecked = settings.hebrewCalendar
        val autoOn = DataStore.autoEnabled()
        val triggerCount = DataStore.triggers().count { it.enabled }
        findViewById<TextView>(R.id.tvAutoSummary).text =
            if (autoOn) getString(R.string.auto_summary_on, triggerCount) else getString(R.string.auto_summary_off)
        val lang = DataStore.savedLanguage(this)
        tvLangFrCheck.visibility = if (lang == "fr") View.VISIBLE else View.INVISIBLE
        tvLangHeCheck.visibility = if (lang == "he") View.VISIBLE else View.INVISIBLE
        updating = false
    }

    private fun showCalendarPicker() {
        val cals = CalendarSync.calendars(this)
        if (cals.isEmpty()) {
            Toast.makeText(this, getString(R.string.toast_no_calendar), Toast.LENGTH_LONG).show()
            render()
            return
        }
        val labels = cals.map { c ->
            if (c.account.isNotBlank()) "${c.name} (${c.account})" else c.name
        }.toTypedArray()
        val current = cals.indexOfFirst { it.id == settings.calendarId }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_pick_calendar)
            .setSingleChoiceItems(labels, current) { dialog, which ->
                val c = cals[which]
                settings = settings.copy(
                    calendarEnabled = true,
                    calendarId = c.id,
                    calendarLabel = labels[which]
                )
                persist()
                dialog.dismiss()
                Toast.makeText(this, getString(R.string.toast_sync_on), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .setOnDismissListener { render() }
            .show()
    }
}
