package com.aleph.pointage

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.TextView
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

    private fun render() {
        updating = true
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
