package com.aleph.pointage

import android.Manifest
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.TimePicker
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity() {

    private lateinit var tvGreeting: TextView
    private lateinit var tvCollel: TextView
    private lateinit var tvLiveClock: TextView
    private lateinit var tvDate: TextView
    private lateinit var tvHeroStatus: TextView
    private lateinit var tvHeroDetail: TextView
    private lateinit var chipS1: TextView
    private lateinit var chipS2: TextView
    private lateinit var btnArrive: MaterialButton
    private lateinit var rowActions: LinearLayout
    private lateinit var btnFix: MaterialButton
    private lateinit var btnLeave: MaterialButton
    private lateinit var tvSessionClosed: TextView
    private lateinit var cardMonth: MaterialCardView
    private lateinit var tvMonthTotal: TextView
    private lateinit var tvMonthSub: TextView
    private lateinit var listRecent: LinearLayout

    private var selectedSession = 0
    private var sessionChosenByUser = false

    private val handler = Handler(Looper.getMainLooper())
    private val clockFormat = DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.FRANCE)

    private val ticker = object : Runnable {
        override fun run() {
            tvLiveClock.text = LocalTime.now().format(clockFormat)
            handler.postDelayed(this, 15_000)
        }
    }

    private val notifPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val qrLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val content = res.data?.getStringExtra(QrScanActivity.EXTRA_CONTENT)
            if (res.resultCode == RESULT_OK && !content.isNullOrBlank()) {
                val action = AutoEngine.handleScan(this, "qr", content, true)
                toastAutoAction(action, "qr")
                refresh()
            }
        }

    private var nfcAdapter: NfcAdapter? = null

    private val recordedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refresh()
        }
    }

    private fun locale() = DataStore.uiLocale(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DataStore.init(this)
        setContentView(R.layout.activity_main)

        Notifications.ensureChannel(this)
        Notifications.scheduleReminder(this, DataStore.settings())
        askNotificationPermission()

        tvGreeting = findViewById(R.id.tvGreeting)
        tvCollel = findViewById(R.id.tvCollel)
        tvLiveClock = findViewById(R.id.tvLiveClock)
        tvDate = findViewById(R.id.tvDate)
        tvHeroStatus = findViewById(R.id.tvHeroStatus)
        tvHeroDetail = findViewById(R.id.tvHeroDetail)
        chipS1 = findViewById(R.id.chipS1)
        chipS2 = findViewById(R.id.chipS2)
        btnArrive = findViewById(R.id.btnArrive)
        rowActions = findViewById(R.id.rowActions)
        btnFix = findViewById(R.id.btnFix)
        btnLeave = findViewById(R.id.btnLeave)
        tvSessionClosed = findViewById(R.id.tvSessionClosed)
        cardMonth = findViewById(R.id.cardMonth)
        tvMonthTotal = findViewById(R.id.tvMonthTotal)
        tvMonthSub = findViewById(R.id.tvMonthSub)
        listRecent = findViewById(R.id.listRecent)

        selectedSession = DataStore.activeSession(DataStore.currentMinutes(), DataStore.settings())

        chipS1.setOnClickListener { selectSession(0) }
        chipS2.setOnClickListener { selectSession(1) }

        btnArrive.setOnClickListener { recordArrival() }
        btnFix.setOnClickListener { correctArrival() }
        btnLeave.setOnClickListener { recordEarlyDeparture() }

        cardMonth.setOnClickListener {
            startActivity(Intent(this, MonthActivity::class.java))
        }
        findViewById<TextView>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<TextView>(R.id.btnQr).setOnClickListener {
            qrLauncher.launch(Intent(this, QrScanActivity::class.java))
        }

        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        handleNfcIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        if (!sessionChosenByUser) {
            selectedSession = DataStore.activeSession(DataStore.currentMinutes(), DataStore.settings())
        }
        refresh()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
        runCatching {
            ContextCompat.registerReceiver(
                this, recordedReceiver, IntentFilter(AutoEngine.ACTION_RECORDED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        enableNfcDispatch(true)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
        runCatching { unregisterReceiver(recordedReceiver) }
        enableNfcDispatch(false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNfcIntent(intent)
    }

    private fun enableNfcDispatch(enable: Boolean) {
        val adapter = nfcAdapter ?: return
        if (enable) {
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            val pi = PendingIntent.getActivity(
                this, 0,
                Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                flags
            )
            runCatching { adapter.enableForegroundDispatch(this, pi, null, null) }
        } else {
            runCatching { adapter.disableForegroundDispatch(this) }
        }
    }

    private fun handleNfcIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action != NfcAdapter.ACTION_TECH_DISCOVERED &&
            intent.action != NfcAdapter.ACTION_TAG_DISCOVERED &&
            intent.action != NfcAdapter.ACTION_NDEF_DISCOVERED
        ) return
        val tag: Tag = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java) ?: return
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG) ?: return
        }
        val uid = tag.id.joinToString("") { "%02X".format(it) }
        val action = AutoEngine.handleScan(this, "nfc", uid, true)
        toastAutoAction(action, "nfc")
        refresh()
    }

    private fun toastAutoAction(action: AutoAction, type: String) {
        val text = when (action) {
            AutoAction.ARRIVED, AutoAction.DEPARTED -> getString(R.string.auto_recorded_toast)
            AutoAction.UNKNOWN -> getString(R.string.auto_toast_unknown, AutoEngine.sourceLabel(this, type))
            AutoAction.NONE -> getString(R.string.auto_no_action, AutoEngine.sourceLabel(this, type))
        }
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun selectSession(index: Int) {
        selectedSession = index
        sessionChosenByUser = true
        refresh()
    }

    private fun updateChips() {
        val activeBg = R.drawable.bg_chip_selected
        val inactiveBg = R.drawable.bg_chip_unselected
        chipS1.setBackgroundResource(if (selectedSession == 0) activeBg else inactiveBg)
        chipS2.setBackgroundResource(if (selectedSession == 1) activeBg else inactiveBg)
        chipS1.setTextColor(ContextCompat.getColor(this, if (selectedSession == 0) R.color.primary else R.color.white))
        chipS2.setTextColor(ContextCompat.getColor(this, if (selectedSession == 1) R.color.primary else R.color.white))
    }

    private fun refresh() {
        val locale = locale()
        val settings = DataStore.settings()
        val now = DataStore.currentMinutes()
        val today = LocalDate.now()
        val schoolDay = DataStore.isSchoolDay(today)
        val day = DataStore.loadDay(today)
        val rec = day.session(selectedSession)
        val start = settings.startOf(selectedSession)
        val end = settings.endOf(selectedSession)
        val late = DataStore.sessionLate(rec, selectedSession, settings)
        val sederName = DataStore.sederName(this, selectedSession)
        val range = DataStore.timeRange(start, end)

        tvLiveClock.text = LocalTime.now().format(clockFormat)
        val dateFormat = DateTimeFormatter.ofPattern(getString(R.string.date_pattern_full), locale)
        val gregorianDate = today.format(dateFormat).replaceFirstChar { it.uppercase(locale) }
        tvDate.text = if (settings.hebrewCalendar) {
            gregorianDate + "\n" + HebrewDates.fullLabel(today, locale)
        } else {
            gregorianDate
        }
        tvGreeting.text = if (now < 12 * 60) getString(R.string.greet_morning) else getString(R.string.greet_afternoon)
        tvCollel.text = DataStore.collelName()

        updateChips()
        btnFix.text = getString(if (rec.departure == null) R.string.btn_fix else R.string.btn_edit)

        var showArrive = false
        var showActions = false
        var showLeave = false
        var closedText: CharSequence? = null

        if (!schoolDay) {
            // Vendredi / samedi : les horaires ne comptent pas.
            tvHeroStatus.text = getString(R.string.rest_day)
            tvHeroDetail.text = getString(R.string.hero_rest_detail)
        } else {
            when {
                rec.arrival == null -> {
                    tvHeroStatus.text = sederName
                    when {
                        now > end -> {
                            tvHeroDetail.text = getString(R.string.session_ended, DataStore.formatTime(end))
                        }
                        DataStore.canRecordArrival(now, selectedSession, settings) -> {
                            showArrive = true
                            tvHeroDetail.text = getString(
                                R.string.hero_waiting_detail,
                                sederName,
                                range,
                                getString(R.string.btn_arrive)
                            )
                        }
                        else -> {
                            tvHeroDetail.text = "$sederName · $range"
                        }
                    }
                }
                else -> {
                    // Arrivée pointée : l'heure d'arrivée en grand, sans mention « en retard ».
                    tvHeroStatus.text = DataStore.formatTime(rec.arrival)
                    val detail = if (late > 0) {
                        getString(
                            R.string.hero_late_detail,
                            late,
                            DataStore.formatTime(rec.arrival),
                            DataStore.formatTime(end)
                        )
                    } else {
                        getString(
                            R.string.hero_ontime_detail,
                            DataStore.formatTime(rec.arrival),
                            DataStore.formatTime(end)
                        )
                    }
                    tvHeroDetail.text = buildString {
                        append(sederName).append(" · ").append(range).append(" · ").append(detail)
                        rec.departure?.let {
                            append(getString(R.string.detail_departed_suffix, DataStore.formatTime(it)))
                        }
                    }
                    showActions = true
                    showLeave = rec.departure == null &&
                        DataStore.canRecordDeparture(now, selectedSession, settings)
                    if (rec.departure != null) {
                        closedText = getString(
                            R.string.session_closed,
                            DataStore.formatTime(rec.departure),
                            DataStore.formatTime(end)
                        )
                    } else if (now > end) {
                        closedText = getString(R.string.session_ended, DataStore.formatTime(end))
                    }
                }
            }
        }

        btnArrive.visibility = if (showArrive) View.VISIBLE else View.GONE
        rowActions.visibility = if (showActions) View.VISIBLE else View.GONE
        btnLeave.visibility = if (showLeave) View.VISIBLE else View.GONE

        if (closedText != null) {
            tvSessionClosed.visibility = View.VISIBLE
            tvSessionClosed.text = closedText
        } else {
            tvSessionClosed.visibility = View.GONE
        }

        // Résumé du mois en cours : mois hébraïque (1er → 29/30) ou mois grégorien selon le réglage
        if (settings.hebrewCalendar) {
            val hebrewMonth = HebrewDates.currentMonth()
            val stats = DataStore.hebrewMonthStats(hebrewMonth)
            tvMonthTotal.text = DataStore.formatDuration(this, stats.total)
            val monthName = HebrewDates.monthName(hebrewMonth, locale).lowercase(locale)
            tvMonthSub.text = getString(
                R.string.month_total_sub,
                monthName,
                HebrewDates.yearLabel(hebrewMonth.year, locale)
            )
        } else {
            val ym = java.time.YearMonth.now()
            val stats = DataStore.monthStats(ym.atDay(1), ym.atEndOfMonth())
            tvMonthTotal.text = DataStore.formatDuration(this, stats.total)
            tvMonthSub.text = getString(
                R.string.month_total_sub,
                HebrewDates.gregorianMonthName(ym, locale),
                ym.year.toString()
            )
        }

        bindRecentDays(today, settings)
    }

    private fun bindRecentDays(today: LocalDate, settings: AppSettings) {
        listRecent.removeAllViews()
        val inflater = LayoutInflater.from(this)
        val locale = locale()
        val weekdayFormat = DateTimeFormatter.ofPattern(getString(R.string.date_pattern_full), locale)
        for (offset in 0 until 5) {
            val date = today.minusDays(offset.toLong())
            val rec = DataStore.loadDay(date)
            val schoolDay = DataStore.isSchoolDay(date)
            val row = inflater.inflate(R.layout.item_recent, listRecent, false)
            val badge = row.findViewById<TextView>(R.id.tvDayBadge)
            val title = row.findViewById<TextView>(R.id.tvDayTitle)
            val sub = row.findViewById<TextView>(R.id.tvDaySub)
            val pills = row.findViewById<LinearLayout>(R.id.recentPills)
            val pillS1 = row.findViewById<TextView>(R.id.tvPillS1)
            val pillS2 = row.findViewById<TextView>(R.id.tvPillS2)
            val lateView = row.findViewById<TextView>(R.id.tvDayLate)

            badge.text = date.dayOfMonth.toString()
            title.text = when (offset) {
                0 -> getString(R.string.today)
                1 -> getString(R.string.yesterday)
                else -> date.format(weekdayFormat).replaceFirstChar { it.uppercase(locale) }
            }
            row.isClickable = true
            row.setOnClickListener {
                startActivity(
                    Intent(this, MonthActivity::class.java)
                        .putExtra(MonthActivity.EXTRA_DATE, date.toString())
                )
            }

            if (!schoolDay) {
                sub.text = getString(R.string.rest_day)
                pills.visibility = View.GONE
                lateView.visibility = View.VISIBLE
                lateView.text = "–"
                lateView.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
                lateView.setBackgroundResource(R.drawable.bg_pill_neutral)
            } else if (!rec.isPointed()) {
                sub.text = (if (rec.note.isNotBlank()) "✎ " else "") + getString(R.string.day_present_tap)
                pills.visibility = View.GONE
                lateView.visibility = View.VISIBLE
                lateView.text = "✓"
                lateView.setTextColor(ContextCompat.getColor(this, R.color.success))
                lateView.setBackgroundResource(R.drawable.bg_pill_success)
            } else {
                sub.text = (if (rec.note.isNotBlank()) "✎ " else "") + daySubtitle(rec)
                pills.visibility = View.VISIBLE
                lateView.visibility = View.GONE
                // Deux bulles : Seder א (ambre) et Seder ב (rose), avec les minutes de retard de chacun.
                bindPill(pillS1, rec.s1, 0, settings, R.drawable.bg_pill_warning, R.color.warning)
                bindPill(pillS2, rec.s2, 1, settings, R.drawable.bg_pill_rose, R.color.rose)
            }
            listRecent.addView(row)
        }
    }

    private fun bindPill(pill: TextView, rec: SessionRecord, index: Int, settings: AppSettings, bg: Int, color: Int) {
        val letter = DataStore.sederLetter(index)
        val late = DataStore.sessionLate(rec, index, settings)
        when {
            rec.arrival == null -> {
                pill.text = "$letter –"
                pill.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
                pill.setBackgroundResource(R.drawable.bg_pill_neutral)
            }
            late > 0 -> {
                pill.text = "$letter -$late"
                pill.setTextColor(ContextCompat.getColor(this, color))
                pill.setBackgroundResource(bg)
            }
            else -> {
                pill.text = "$letter ✓"
                pill.setTextColor(ContextCompat.getColor(this, R.color.success))
                pill.setBackgroundResource(R.drawable.bg_pill_success)
            }
        }
    }

    private fun daySubtitle(rec: DayRecord): String {
        val parts = ArrayList<String>()
        for (i in 0..1) {
            val s = rec.session(i)
            if (s.arrival != null) {
                parts.add("${DataStore.sederLetter(i)} ${DataStore.formatTime(s.arrival)}")
            }
        }
        return parts.joinToString("  ")
    }

    // ---------- Actions ----------

    private fun recordArrival() {
        val settings = DataStore.settings()
        val date = LocalDate.now()
        val now = DataStore.currentMinutes()
        val index = selectedSession
        if (!DataStore.isSchoolDay(date)) {
            Toast.makeText(this, getString(R.string.rest_day_toast), Toast.LENGTH_LONG).show()
            refresh()
            return
        }
        if (!DataStore.canRecordArrival(now, index, settings)) {
            refresh()
            return
        }
        var day = DataStore.loadDay(date)
        var rec = day.session(index)
        if (rec.arrival != null) return

        rec = rec.copy(arrival = now)
        val late = DataStore.sessionLate(rec, index, settings)
        rec = rec.copy(late = late)
        day = day.withSession(index, rec)
        DataStore.saveDay(date, day)

        val eventId = CalendarSync.sync(this, date, index, rec, settings)
        if (eventId != null) {
            rec = rec.copy(eventId = eventId)
            day = day.withSession(index, rec)
            DataStore.saveDay(date, day)
        }

        val suffix = if (late > 0) getString(R.string.toast_late_suffix, late) else getString(R.string.toast_ontime_suffix)
        Toast.makeText(
            this,
            getString(R.string.toast_arrival, DataStore.formatTime(now), suffix),
            Toast.LENGTH_LONG
        ).show()
        refresh()
    }

    private fun correctArrival() {
        val settings = DataStore.settings()
        val date = LocalDate.now()
        val index = selectedSession
        val rec = DataStore.loadDay(date).session(index)
        val initial = rec.arrival ?: settings.startOf(index)
        TimePickerDialog(
            this,
            { _: TimePicker, h: Int, m: Int ->
                val minute = h * 60 + m
                var day = DataStore.loadDay(date)
                var updated = day.session(index)
                updated = updated.copy(arrival = minute)
                if (updated.departure != null && updated.departure!! < minute) {
                    updated = updated.copy(departure = null)
                }
                updated = updated.copy(late = DataStore.sessionLate(updated, index, settings))
                day = day.withSession(index, updated)
                DataStore.saveDay(date, day)
                val eventId = CalendarSync.sync(this, date, index, updated, settings)
                if (eventId != null) {
                    updated = updated.copy(eventId = eventId)
                    day = day.withSession(index, updated)
                    DataStore.saveDay(date, day)
                }
                refresh()
            },
            initial / 60,
            initial % 60,
            true
        ).show()
    }

    private fun recordEarlyDeparture() {
        val settings = DataStore.settings()
        val date = LocalDate.now()
        val index = selectedSession
        val now = DataStore.currentMinutes()
        val end = settings.endOf(index)
        val rec = DataStore.loadDay(date).session(index)
        if (rec.arrival == null || rec.departure != null) return
        if (!DataStore.isSchoolDay(date) || !DataStore.canRecordDeparture(now, index, settings)) {
            refresh()
            return
        }

        val earlyMinutes = maxOf(0, end - now)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_departure_title)
            .setMessage(
                if (earlyMinutes > 0) {
                    getString(
                        R.string.dialog_departure_msg_early,
                        DataStore.formatTime(now),
                        DataStore.sederName(this, index),
                        DataStore.formatTime(end),
                        earlyMinutes
                    )
                } else {
                    getString(
                        R.string.dialog_departure_msg,
                        DataStore.formatTime(now),
                        DataStore.sederName(this, index),
                        DataStore.formatTime(end)
                    )
                }
            )
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.dialog_departure_yes) { _, _ ->
                var day = DataStore.loadDay(date)
                var updated = day.session(index).copy(departure = now)
                updated = updated.copy(late = DataStore.sessionLate(updated, index, settings))
                day = day.withSession(index, updated)
                DataStore.saveDay(date, day)
                val eventId = CalendarSync.sync(this, date, index, updated, settings)
                if (eventId != null) {
                    updated = updated.copy(eventId = eventId)
                    day = day.withSession(index, updated)
                    DataStore.saveDay(date, day)
                }
                val late = updated.late ?: 0
                val suffix = if (late > 0) getString(R.string.toast_late_suffix, late) else ""
                Toast.makeText(
                    this,
                    getString(R.string.toast_departure, DataStore.formatTime(now)) + suffix,
                    Toast.LENGTH_SHORT
                ).show()
                refresh()
            }
            .show()
    }
}
