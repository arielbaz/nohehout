package com.aleph.pointage

import android.Manifest
import android.app.Service
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import java.time.LocalDate

/**
 * Surveillance locale (aucun accès réseau) qui déclenche le pointage automatique :
 *  - Wi-Fi : connexion au réseau choisi → arrivée, déconnexion → départ ;
 *  - Bluetooth : boîtier vu → arrivée, absent ~45 s → départ ;
 *  - Position : entrée dans le rayon → arrivée, sortie → départ.
 * La surveillance ne tourne que pendant les fenêtres horaires des sedarims,
 * du dimanche au jeudi. NFC et QR sont gérés par AutoEngine.handleScan().
 */
class AutoMonitorService : Service() {

    private val handler = Handler(Looper.getMainLooper())

    private var monitoring = false
    private var activeSignature = ""

    // Wi-Fi
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private val connectedWifi = HashSet<String>()
    private var wifiDepartPending = false

    // Bluetooth
    private val bleSeen = HashMap<String, Long>()
    private val blePresent = HashSet<String>()
    private var bleScanning = false
    private var bleCallback: ScanCallback? = null

    // Position
    private var locationListener: LocationListener? = null
    private val geoInside = HashSet<String>()

    private val ticker = object : Runnable {
        override fun run() {
            tick()
            handler.postDelayed(this, 15_000L)
        }
    }

    private val wifiCheckRunnable = Runnable {
        wifiDepartPending = false
        if (!monitoring) return@Runnable
        val ssid = AutoSetup.currentSsid(this)
        val gone = connectedWifi.filter { it != ssid }
        if (gone.isNotEmpty()) {
            connectedWifi.removeAll(gone.toSet())
            AutoEngine.depart(this, "wifi")
        }
    }

    private val bleStartRunnable = Runnable { startBleScan() }

    private val bleStopRunnable = Runnable { stopBleScan() }

    override fun onCreate() {
        super.onCreate()
        DataStore.init(this)
        running = true
        Notifications.ensureAutoChannel(this)
        ServiceCompat.startForeground(
            this,
            Notifications.ID_SERVICE,
            Notifications.serviceNotification(this),
            if (android.os.Build.VERSION.SDK_INT >= 34) android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        )
        handler.post(ticker)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        DataStore.init(this)
        if (!DataStore.autoEnabled()) {
            stopSelf()
            return START_NOT_STICKY
        }
        tick()
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        stopMonitoring()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ---------- Boucle principale ----------

    private fun tick() {
        if (!DataStore.autoEnabled()) {
            stopSelf()
            return
        }
        val settings = DataStore.settings()
        val now = DataStore.currentMinutes()
        val today = LocalDate.now()
        val enabled = DataStore.triggers().filter { it.enabled }
        val signature = enabled.joinToString("|") { "${it.id}:${it.type}:${it.value}:${it.radius}:${it.lat}:${it.lng}" }
        val windowOpen = DataStore.isSchoolDay(today) &&
            (DataStore.canRecordArrival(now, 0, settings) || DataStore.canRecordArrival(now, 1, settings)) &&
            enabled.isNotEmpty()

        if (!windowOpen) {
            if (monitoring) stopMonitoring()
            return
        }
        if (!monitoring || signature != activeSignature) {
            if (monitoring) stopMonitoring()
            startMonitoring(enabled, signature)
        }
        checkWifi()
        checkBleAbsence()
    }

    private fun startMonitoring(enabled: List<AutoTrigger>, signature: String) {
        monitoring = true
        activeSignature = signature
        connectedWifi.clear()
        bleSeen.clear()
        blePresent.clear()
        geoInside.clear()
        wifiDepartPending = false
        if (enabled.any { it.type == "wifi" }) startWifi()
        if (enabled.any { it.type == "ble" }) {
            handler.removeCallbacks(bleStartRunnable)
            handler.removeCallbacks(bleStopRunnable)
            handler.post(bleStartRunnable)
        }
        if (enabled.any { it.type == "geo" }) startLocation()
    }

    private fun stopMonitoring() {
        monitoring = false
        activeSignature = ""
        stopWifi()
        handler.removeCallbacks(bleStartRunnable)
        handler.removeCallbacks(bleStopRunnable)
        if (bleScanning) stopBleScan()
        bleSeen.clear()
        blePresent.clear()
        stopLocation()
        connectedWifi.clear()
        geoInside.clear()
        wifiDepartPending = false
    }

    // ---------- Wi-Fi ----------

    private fun wifiTriggers(): List<AutoTrigger> =
        DataStore.triggers().filter { it.enabled && it.type == "wifi" && it.value.isNotBlank() }

    private fun startWifi() {
        if (!AutoSetup.hasFineLocation(this)) return
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                handleWifiCapabilities(cm.getNetworkCapabilities(network))
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                handleWifiCapabilities(caps)
            }

            override fun onLost(network: Network) {
                // Laisse 15 s au téléphone pour se reconnecter avant de conclure au départ.
                handler.removeCallbacks(wifiCheckRunnable)
                handler.postDelayed(wifiCheckRunnable, 15_000L)
            }
        }
        networkCallback = cb
        runCatching { cm.registerDefaultNetworkCallback(cb) }
    }

    private fun stopWifi() {
        handler.removeCallbacks(wifiCheckRunnable)
        val cb = networkCallback
        networkCallback = null
        if (cb != null) runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb) }
    }

    private fun handleWifiCapabilities(caps: NetworkCapabilities?) {
        if (!monitoring) return
        val ssid = AutoSetup.ssidFromCaps(caps) ?: AutoSetup.currentSsid(this) ?: return
        val match = wifiTriggers().firstOrNull { it.value.trim() == ssid }
        if (match != null) {
            connectedWifi.add(match.value.trim())
            handler.removeCallbacks(wifiCheckRunnable)
            AutoEngine.arrive(this, "wifi")
        }
    }

    /** Vérifie le réseau Wi-Fi courant (au démarrage de la fenêtre et périodiquement). */
    private fun checkWifi() {
        val triggers = wifiTriggers()
        if (triggers.isEmpty()) return
        val ssid = AutoSetup.currentSsid(this)
        if (ssid != null) {
            val match = triggers.firstOrNull { it.value.trim() == ssid }
            if (match != null) {
                connectedWifi.add(match.value.trim())
            }
        }
        if (connectedWifi.any { it != ssid } && !wifiDepartPending) {
            wifiDepartPending = true
            handler.removeCallbacks(wifiCheckRunnable)
            handler.postDelayed(wifiCheckRunnable, 20_000L)
        }
    }

    // ---------- Bluetooth ----------

    private fun bleTriggers(): List<AutoTrigger> =
        DataStore.triggers().filter { it.enabled && it.type == "ble" && it.value.isNotBlank() }

    private fun startBleScan() {
        if (!monitoring || bleScanning) return
        if (!AutoSetup.hasBlePermission(this)) return
        val triggers = bleTriggers()
        if (triggers.isEmpty()) return
        val adapter = runCatching { getSystemService(BluetoothManager::class.java)?.adapter }.getOrNull() ?: return
        if (!adapter.isEnabled) {
            handler.removeCallbacks(bleStartRunnable)
            handler.postDelayed(bleStartRunnable, 20_000L)
            return
        }
        val scanner = runCatching { adapter.bluetoothLeScanner }.getOrNull() ?: return
        val filters = triggers.mapNotNull { t ->
            runCatching { ScanFilter.Builder().setDeviceAddress(t.value.trim().uppercase()).build() }.getOrNull()
        }
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                onBleSeen(result)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { onBleSeen(it) }
            }

            override fun onScanFailed(errorCode: Int) {
                bleScanning = false
            }
        }
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        val ok = runCatching {
            scanner.startScan(if (filters.isNotEmpty()) filters else null, settings, cb)
        }.isSuccess
        if (!ok) return
        bleCallback = cb
        bleScanning = true
        handler.removeCallbacks(bleStopRunnable)
        handler.postDelayed(bleStopRunnable, BLE_SCAN_ON_MS)
    }

    private fun stopBleScan() {
        handler.removeCallbacks(bleStopRunnable)
        val cb = bleCallback
        bleCallback = null
        if (bleScanning) {
            bleScanning = false
            runCatching {
                getSystemService(BluetoothManager::class.java)?.adapter?.bluetoothLeScanner?.stopScan(cb)
            }
        }
        if (monitoring) {
            handler.removeCallbacks(bleStartRunnable)
            handler.postDelayed(bleStartRunnable, BLE_SCAN_OFF_MS)
        }
    }

    private fun onBleSeen(result: ScanResult) {
        if (!monitoring) return
        val address = runCatching { result.device.address }.getOrNull()?.trim()?.uppercase() ?: return
        val match = bleTriggers().filter { it.value.trim().equals(address, ignoreCase = true) }
        if (match.isEmpty()) return
        val now = SystemClock.elapsedRealtime()
        for (t in match) {
            bleSeen[t.id] = now
            if (blePresent.add(t.id)) {
                AutoEngine.arrive(this, "ble")
            }
        }
    }

    private fun checkBleAbsence() {
        if (!monitoring) return
        val now = SystemClock.elapsedRealtime()
        val validIds = bleTriggers().map { it.id }.toSet()
        bleSeen.keys.retainAll(validIds)
        blePresent.retainAll(validIds)
        for (id in blePresent.toList()) {
            val last = bleSeen[id] ?: 0L
            if (now - last > BLE_ABSENT_MS) {
                blePresent.remove(id)
                bleSeen.remove(id)
                AutoEngine.depart(this, "ble")
            }
        }
    }

    // ---------- Position ----------

    private fun geoTriggers(): List<AutoTrigger> =
        DataStore.triggers().filter { it.enabled && it.type == "geo" }

    private fun startLocation() {
        val triggers = geoTriggers()
        if (triggers.isEmpty() || !AutoSetup.hasFineLocation(this)) return
        val lm = getSystemService(LocationManager::class.java) ?: return
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                onLocation(location)
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

            override fun onProviderEnabled(provider: String) {}

            override fun onProviderDisabled(provider: String) {}
        }
        locationListener = listener
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        for (p in providers) {
            runCatching { lm.requestLocationUpdates(p, 10_000L, 0f, listener, Looper.getMainLooper()) }
        }
        val last = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .filter { System.currentTimeMillis() - it.time < 5 * 60_000L }
            .maxByOrNull { it.time }
        if (last != null) onLocation(last)
    }

    private fun stopLocation() {
        val listener = locationListener
        locationListener = null
        if (listener != null) {
            runCatching { getSystemService(LocationManager::class.java)?.removeUpdates(listener) }
        }
    }

    private fun onLocation(location: Location) {
        if (!monitoring) return
        val results = FloatArray(1)
        for (t in geoTriggers()) {
            Location.distanceBetween(location.latitude, location.longitude, t.lat, t.lng, results)
            val dist = results[0].toDouble()
            val radius = t.radius.coerceAtLeast(10).toDouble()
            val exitRadius = maxOf(radius + 15.0, radius * 1.5)
            if (dist <= radius) {
                if (geoInside.add(t.id)) {
                    AutoEngine.arrive(this, "geo")
                }
            } else if (dist > exitRadius) {
                if (geoInside.remove(t.id)) {
                    AutoEngine.depart(this, "geo")
                }
            }
        }
    }

    companion object {
        @Volatile
        var running = false

        private const val BLE_SCAN_ON_MS = 10_000L
        private const val BLE_SCAN_OFF_MS = 10_000L
        private const val BLE_ABSENT_MS = 45_000L

        fun start(context: Context) {
            val app = context.applicationContext
            DataStore.init(app)
            if (!DataStore.autoEnabled()) return
            runCatching {
                ContextCompat.startForegroundService(app, Intent(app, AutoMonitorService::class.java))
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.applicationContext.stopService(Intent(context.applicationContext, AutoMonitorService::class.java))
            }
        }

        fun sync(context: Context) {
            DataStore.init(context)
            if (DataStore.autoEnabled()) start(context) else stop(context)
        }

        /** Met à jour le texte de la notification persistante (langue, état). */
        fun refreshNotification(context: Context) {
            if (!running) return
            val app = context.applicationContext
            if (!Notifications.canPost(app)) return
            runCatching {
                Notifications.ensureAutoChannel(app)
                NotificationManagerCompat.from(app).notify(Notifications.ID_SERVICE, Notifications.serviceNotification(app))
            }
        }

        fun hasPermission(context: Context, permission: String): Boolean =
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
}
