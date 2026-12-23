package com.aleph.pointage

import android.Manifest
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import java.util.Locale

class AutomationActivity : AppCompatActivity() {

    private var updating = false
    private var pendingAction: (() -> Unit)? = null

    private lateinit var swAuto: MaterialSwitch
    private lateinit var tvAutoInfo: TextView
    private lateinit var layoutTriggers: LinearLayout
    private lateinit var tvAutoEmpty: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var bleStop: Runnable? = null
    private var bleCallback: ScanCallback? = null

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            val action = pendingAction
            pendingAction = null
            action?.invoke() ?: render()
        }

    private val nfcLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val uid = res.data?.getStringExtra(NfcCaptureActivity.EXTRA_UID)
            if (res.resultCode == RESULT_OK && !uid.isNullOrBlank()) {
                addTrigger(AutoTrigger(DataStore.newTriggerId(), "nfc", uid, getString(R.string.type_nfc)))
                toast(getString(R.string.auto_nfc_added, uid))
            }
        }

    private val qrLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val content = res.data?.getStringExtra(QrScanActivity.EXTRA_CONTENT)
            if (res.resultCode == RESULT_OK && !content.isNullOrBlank()) {
                addTrigger(
                    AutoTrigger(
                        DataStore.newTriggerId(), "qr", content,
                        getString(R.string.type_qr) + " " + content.take(24)
                    )
                )
                toast(getString(R.string.auto_qr_added_trigger))
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DataStore.init(this)
        setContentView(R.layout.activity_automation)

        swAuto = findViewById(R.id.swAuto)
        tvAutoInfo = findViewById(R.id.tvAutoInfo)
        layoutTriggers = findViewById(R.id.layoutTriggers)
        tvAutoEmpty = findViewById(R.id.tvAutoEmpty)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        swAuto.setOnCheckedChangeListener { _, checked ->
            if (updating) return@setOnCheckedChangeListener
            if (checked) requestPermsThen { enableAuto() } else {
                DataStore.setAutoEnabled(false)
                AutoMonitorService.sync(this)
                render()
            }
        }

        findViewById<View>(R.id.rowAutoBattery).setOnClickListener { requestBatteryExemption() }
        findViewById<View>(R.id.rowAutoWifiCurrent).setOnClickListener { addCurrentWifi() }
        findViewById<View>(R.id.rowAutoWifiAdd).setOnClickListener { addWifiDialog() }
        findViewById<View>(R.id.rowAutoBleAdd).setOnClickListener { pickBleDevice() }
        findViewById<View>(R.id.rowAutoNfcAdd).setOnClickListener { captureNfc() }
        findViewById<View>(R.id.rowAutoQrAdd).setOnClickListener {
            qrLauncher.launch(Intent(this, QrScanActivity::class.java))
        }
        findViewById<View>(R.id.rowAutoGeoAdd).setOnClickListener { addGeoTrigger() }

        render()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onDestroy() {
        stopBleScan()
        super.onDestroy()
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    }

    private fun requestPermsThen(action: () -> Unit) {
        val missing = AutoSetup.runtimePermissions().any {
            ContextCompat.checkSelfPermission(this, it) != android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        if (!missing) {
            action()
            return
        }
        pendingAction = action
        permLauncher.launch(AutoSetup.runtimePermissions())
    }

    private fun enableAuto() {
        if (!AutoSetup.hasFineLocation(this)) {
            toast(getString(R.string.auto_perm_needed))
            render()
            return
        }
        DataStore.setAutoEnabled(true)
        AutoMonitorService.sync(this)
        render()
    }

    private fun requestBatteryExemption() {
        val pm = getSystemService(PowerManager::class.java)
        if (pm?.isIgnoringBatteryOptimizations(packageName) == true) {
            toast(getString(R.string.auto_battery_ok))
            return
        }
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
        runCatching { startActivity(intent) }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        }
    }

    // ---------- Ajout de déclencheurs ----------

    private fun addTrigger(t: AutoTrigger) {
        DataStore.addTrigger(t)
        AutoMonitorService.sync(this)
        render()
    }

    private fun addCurrentWifi() {
        requestPermsThen {
            val ssid = AutoSetup.currentSsid(this)
            if (ssid.isNullOrBlank()) {
                toast(getString(R.string.auto_wifi_current_none))
                return@requestPermsThen
            }
            if (DataStore.triggers().none { it.type == "wifi" && it.value.equals(ssid, true) }) {
                addTrigger(AutoTrigger(DataStore.newTriggerId(), "wifi", ssid, ssid))
                toast(getString(R.string.auto_wifi_added, ssid))
            }
            render()
        }
    }

    private fun addWifiDialog() {
        val input = EditText(this).apply {
            hint = getString(R.string.auto_dialog_wifi_hint)
            setSingleLine()
            val cur = AutoSetup.currentSsid(this@AutomationActivity)
            if (!cur.isNullOrBlank()) setText(cur)
            setPadding(dp(18), dp(12), dp(18), dp(12))
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.auto_dialog_wifi_title)
            .setView(input)
            .setPositiveButton(R.string.auto_add) { _, _ ->
                val ssid = input.text.toString().trim().trim('"')
                if (ssid.isNotBlank() && DataStore.triggers().none { it.type == "wifi" && it.value.equals(ssid, true) }) {
                    addTrigger(AutoTrigger(DataStore.newTriggerId(), "wifi", ssid, ssid))
                    toast(getString(R.string.auto_wifi_added, ssid))
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun pickBleDevice() {
        requestPermsThen {
            if (!AutoSetup.hasBlePermission(this)) {
                toast(getString(R.string.auto_perm_needed))
                return@requestPermsThen
            }
            val adapter = runCatching { getSystemService(BluetoothManager::class.java)?.adapter }.getOrNull()
            if (adapter == null || !adapter.isEnabled) {
                toast(getString(R.string.auto_ble_off))
                return@requestPermsThen
            }
            showBleDialog()
        }
    }

    private fun showBleDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_scan_list, null)
        val tvStatus = view.findViewById<TextView>(R.id.tvScanStatus)
        val list = view.findViewById<ListView>(R.id.lvScan)
        val found = LinkedHashMap<String, String>()
        val labels = ArrayList<String>()
        val listAdapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, labels)
        list.adapter = listAdapter
        tvStatus.text = getString(R.string.auto_scan_wait)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.auto_ble_title)
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            .setNeutralButton(R.string.auto_scan_retry, null)
            .create()

        fun startScan() {
            found.clear()
            labels.clear()
            listAdapter.notifyDataSetChanged()
            tvStatus.text = getString(R.string.auto_scan_wait)
            stopBleScan()
            if (!AutoSetup.hasBlePermission(this)) return
            val adapter = runCatching { getSystemService(BluetoothManager::class.java)?.adapter }.getOrNull() ?: return
            if (!adapter.isEnabled) {
                tvStatus.text = getString(R.string.auto_ble_off)
                return
            }
            val scanner = runCatching { adapter.bluetoothLeScanner }.getOrNull() ?: return
            val cb = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    addResult(result)
                }

                override fun onBatchScanResults(results: MutableList<ScanResult>) {
                    results.forEach { addResult(it) }
                }

                private fun addResult(result: ScanResult) {
                    val address = runCatching { result.device.address }.getOrNull()?.uppercase() ?: return
                    val name = runCatching { result.device.name }.getOrNull()
                        ?: result.scanRecord?.deviceName
                    val old = found[address]
                    val label = if (!name.isNullOrBlank()) name else (old ?: getString(R.string.auto_unknown_trigger))
                    found[address] = name ?: old ?: ""
                    if (labels.none { it.endsWith(address) }) {
                        val display = if (!name.isNullOrBlank()) "$name\n$address" else address
                        labels.add(display)
                        found[address] = name ?: ""
                        labels.sortBy { it.lowercase() }
                        listAdapter.notifyDataSetChanged()
                    }
                }
            }
            bleCallback = cb
            val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
            val ok = runCatching { scanner.startScan(null, settings, cb) }.isSuccess
            if (!ok) tvStatus.text = getString(R.string.auto_scan_none)
            val stop = Runnable {
                stopBleScan()
                if (labels.isEmpty()) tvStatus.text = getString(R.string.auto_scan_none) else tvStatus.text = ""
            }
            bleStop = stop
            handler.postDelayed(stop, 9_000L)
        }

        list.setOnItemClickListener { _, _, position, _ ->
            val item = labels[position]
            val address = Regex("[0-9A-F]{2}(:[0-9A-F]{2}){5}").find(item)?.value ?: return@setOnItemClickListener
            val name = found[address]?.takeIf { it.isNotBlank() }
            val label = name ?: getString(R.string.type_ble)
            if (DataStore.triggers().none { it.type == "ble" && it.value.equals(address, true) }) {
                addTrigger(AutoTrigger(DataStore.newTriggerId(), "ble", address, label))
                toast(getString(R.string.auto_ble_added, label))
            }
            dialog.dismiss()
        }
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { startScan() }
        }
        dialog.setOnDismissListener { stopBleScan() }
        dialog.show()
        startScan()
    }

    private fun stopBleScan() {
        bleStop?.let { handler.removeCallbacks(it) }
        bleStop = null
        val cb = bleCallback
        bleCallback = null
        if (cb != null) {
            runCatching {
                getSystemService(BluetoothManager::class.java)?.adapter?.bluetoothLeScanner?.stopScan(cb)
            }
        }
    }

    private fun captureNfc() {
        val adapter = NfcAdapter.getDefaultAdapter(this)
        if (adapter != null && !adapter.isEnabled) {
            toast(getString(R.string.auto_nfc_off))
            return
        }
        nfcLauncher.launch(Intent(this, NfcCaptureActivity::class.java))
    }

    private fun addGeoTrigger() {
        requestPermsThen {
            if (!AutoSetup.hasFineLocation(this)) {
                toast(getString(R.string.auto_perm_needed))
                return@requestPermsThen
            }
            val lm = getSystemService(LocationManager::class.java)
            if (lm == null) {
                toast(getString(R.string.auto_geo_failed))
                return@requestPermsThen
            }
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            val last = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                .filter { System.currentTimeMillis() - it.time < 10 * 60_000L }
                .maxByOrNull { it.time }
            if (last != null) {
                addGeoWith(last)
                return@requestPermsThen
            }
            val enabled = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
            if (enabled.isEmpty()) {
                toast(getString(R.string.auto_geo_failed))
                return@requestPermsThen
            }
            toast(getString(R.string.auto_geo_waiting))
            var delivered = false
            lateinit var listener: LocationListener
            val timeout = Runnable {
                if (!delivered) {
                    delivered = true
                    runCatching { lm.removeUpdates(listener) }
                    toast(getString(R.string.auto_geo_failed))
                }
            }
            listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (delivered) return
                    delivered = true
                    runCatching { lm.removeUpdates(this) }
                    handler.removeCallbacks(timeout)
                    addGeoWith(location)
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

                override fun onProviderEnabled(provider: String) {}

                override fun onProviderDisabled(provider: String) {}
            }
            for (p in enabled) {
                runCatching { lm.requestLocationUpdates(p, 0L, 0f, listener, Looper.getMainLooper()) }
            }
            handler.postDelayed(timeout, 20_000L)
        }
    }

    private fun addGeoWith(location: Location) {
        val lat = String.format(Locale.US, "%.6f", location.latitude).toDouble()
        val lng = String.format(Locale.US, "%.6f", location.longitude).toDouble()
        val trigger = AutoTrigger(
            id = DataStore.newTriggerId(),
            type = "geo",
            value = "",
            label = getString(R.string.auto_geo_title),
            enabled = true,
            radius = 30,
            lat = lat,
            lng = lng
        )
        addTrigger(trigger)
        toast(getString(R.string.auto_geo_added, trigger.radius))
        showRadiusPicker(trigger)
    }

    private fun showRadiusPicker(trigger: AutoTrigger) {
        val options = intArrayOf(10, 20, 30, 50, 100)
        val labels = options.map {
            if (it == 10) getString(R.string.auto_geo_radius_10) else getString(R.string.auto_geo_radius_n, it)
        }.toTypedArray()
        val current = options.indexOf(trigger.radius).let { if (it < 0) 1 else it }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.auto_geo_edit_radius)
            .setSingleChoiceItems(labels, current) { d, which ->
                DataStore.updateTrigger(trigger.copy(radius = options[which]))
                d.dismiss()
                AutoMonitorService.sync(this)
                render()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // ---------- Affichage ----------

    private fun render() {
        updating = true
        val enabled = DataStore.autoEnabled()
        swAuto.isChecked = enabled
        tvAutoInfo.text = getString(if (enabled) R.string.auto_on_info else R.string.auto_desc)
        updating = false

        layoutTriggers.removeAllViews()
        val triggers = DataStore.triggers()
        tvAutoEmpty.visibility = if (triggers.isEmpty()) View.VISIBLE else View.GONE

        for (t in triggers) {
            val row = layoutInflater.inflate(R.layout.item_auto_trigger, layoutTriggers, false)
            val tvTitle = row.findViewById<TextView>(R.id.tvTriggerTitle)
            val tvSub = row.findViewById<TextView>(R.id.tvTriggerSub)
            val sw = row.findViewById<MaterialSwitch>(R.id.swTrigger)
            val delete = row.findViewById<TextView>(R.id.btnDeleteTrigger)

            val typeLabel = AutoEngine.sourceLabel(this, t.type)
            val detail = when (t.type) {
                "geo" -> getString(R.string.auto_geo_radius, t.radius) + " · " +
                    String.format(Locale.US, "%.5f, %.5f", t.lat, t.lng)
                "qr" -> t.value.take(36)
                else -> t.value
            }
            tvTitle.text = t.label.ifBlank { typeLabel }
            tvSub.text = getString(R.string.auto_trigger_sub, typeLabel, detail)

            sw.isChecked = t.enabled
            sw.setOnCheckedChangeListener { _, checked ->
                DataStore.updateTrigger(t.copy(enabled = checked))
                AutoMonitorService.sync(this)
            }
            delete.setOnClickListener { confirmDelete(t) }
            row.setOnClickListener {
                if (t.type == "geo") showRadiusPicker(t)
            }
            layoutTriggers.addView(row)
        }
    }

    private fun confirmDelete(t: AutoTrigger) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.auto_remove)
            .setMessage(t.label.ifBlank { AutoEngine.sourceLabel(this, t.type) } + "\n" + t.value)
            .setPositiveButton(R.string.auto_remove) { _, _ ->
                DataStore.removeTrigger(t.id)
                AutoMonitorService.sync(this)
                toast(getString(R.string.auto_removed))
                render()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
