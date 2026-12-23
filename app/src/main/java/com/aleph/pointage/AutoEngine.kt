package com.aleph.pointage

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.time.LocalDate

/** Résultat d'une tentative de pointage automatique. */
enum class AutoAction { ARRIVED, DEPARTED, NONE, UNKNOWN }

/**
 * Enregistre une arrivée ou un départ automatique exactement comme le font
 * les boutons de l'écran d'accueil (mêmes fenêtres horaires, mêmes règles,
 * même synchronisation calendrier). Rien n'est envoyé sur le réseau.
 */
object AutoEngine {

    fun sourceLabel(context: Context, type: String): String = context.getString(
        when (type) {
            "wifi" -> R.string.type_wifi
            "ble" -> R.string.type_ble
            "nfc" -> R.string.type_nfc
            "qr" -> R.string.type_qr
            "geo" -> R.string.type_geo
            else -> R.string.auto_unknown_trigger
        }
    )

    private fun hasEnabled(type: String? = null): Boolean =
        DataStore.triggers().any { it.enabled && (type == null || it.type == type) }

    private fun inWindow(now: Int, s: AppSettings): Boolean =
        DataStore.canRecordArrival(now, 0, s) || DataStore.canRecordArrival(now, 1, s)

    @Synchronized
    fun arrive(rawContext: Context, type: String): AutoAction {
        DataStore.init(rawContext)
        val context = DataStore.localizedContext(rawContext)
        val settings = DataStore.settings()
        val now = DataStore.currentMinutes()
        val date = LocalDate.now()
        if (!DataStore.isSchoolDay(date)) return AutoAction.NONE
        val index = DataStore.activeSession(now, settings)
        if (!DataStore.canRecordArrival(now, index, settings)) return AutoAction.NONE
        var day = DataStore.loadDay(date)
        var rec = day.session(index)
        if (rec.arrival != null) return AutoAction.NONE

        val late = DataStore.lateMinutes(now, settings.startOf(index), settings.graceMinutes)
        rec = rec.copy(arrival = now, late = late)
        day = day.withSession(index, rec)
        DataStore.saveDay(date, day)

        val eventId = CalendarSync.sync(context, date, index, rec, settings)
        if (eventId != null) {
            rec = rec.copy(eventId = eventId)
            day = day.withSession(index, rec)
            DataStore.saveDay(date, day)
        }

        val suffix = if (late > 0) context.getString(R.string.toast_late_suffix, late)
        else context.getString(R.string.toast_ontime_suffix)
        val text = context.getString(
            R.string.auto_arrived,
            sourceLabel(context, type),
            DataStore.formatTime(now),
            suffix
        )
        Notifications.showConfirm(context, text)
        runCatching { context.sendBroadcast(Intent(ACTION_RECORDED).setPackage(context.packageName)) }
        return AutoAction.ARRIVED
    }

    @Synchronized
    fun depart(rawContext: Context, type: String): AutoAction {
        DataStore.init(rawContext)
        val context = DataStore.localizedContext(rawContext)
        val settings = DataStore.settings()
        val now = DataStore.currentMinutes()
        val date = LocalDate.now()
        if (!DataStore.isSchoolDay(date)) return AutoAction.NONE
        val day0 = DataStore.loadDay(date)
        val active = DataStore.activeSession(now, settings)
        var index = -1
        for (candidate in intArrayOf(active, 1 - active)) {
            val r = day0.session(candidate)
            if (r.arrival != null && r.departure == null &&
                DataStore.canRecordDeparture(now, candidate, settings)
            ) {
                index = candidate
                break
            }
        }
        if (index < 0) return AutoAction.NONE

        var day = day0
        var rec = day.session(index).copy(departure = now)
        rec = rec.copy(late = DataStore.sessionLate(rec, index, settings))
        day = day.withSession(index, rec)
        DataStore.saveDay(date, day)

        val eventId = CalendarSync.sync(context, date, index, rec, settings)
        if (eventId != null) {
            rec = rec.copy(eventId = eventId)
            day = day.withSession(index, rec)
            DataStore.saveDay(date, day)
        }

        val late = rec.late ?: 0
        val suffix = if (late > 0) context.getString(R.string.toast_late_suffix, late) else ""
        val text = context.getString(R.string.auto_departed, sourceLabel(context, type), DataStore.formatTime(now)) + suffix
        Notifications.showConfirm(context, text)
        runCatching { context.sendBroadcast(Intent(ACTION_RECORDED).setPackage(context.packageName)) }
        return AutoAction.DEPARTED
    }

    /**
     * Présence détectée (Wi-Fi connecté, boîtier Bluetooth vu, entrée dans la zone,
     * puce NFC lue, QR code scanné) : on tente d'abord l'arrivée, puis le départ
     * si l'arrivée n'est pas possible (déjà arrivé).
     */
    @Synchronized
    fun handlePresence(context: Context, type: String): AutoAction {
        val a = arrive(context, type)
        if (a != AutoAction.NONE) return a
        return depart(context, type)
    }

    /** Puce NFC ou QR code : le contenu doit correspondre à un déclencheur actif. */
    fun handleScan(rawContext: Context, type: String, value: String, notifyUnknown: Boolean): AutoAction {
        DataStore.init(rawContext)
        val context = DataStore.localizedContext(rawContext)
        val target = value.trim()
        val match = DataStore.triggers().any {
            it.enabled && it.type == type && it.value.trim().equals(target, ignoreCase = true)
        }
        if (!match) {
            if (notifyUnknown) {
                val msg = context.getString(R.string.auto_toast_unknown, sourceLabel(context, type))
                Notifications.showConfirm(context, msg)
            }
            return AutoAction.UNKNOWN
        }
        val action = handlePresence(context, type)
        if (action == AutoAction.NONE) {
            Notifications.showConfirm(context, context.getString(R.string.auto_no_action, sourceLabel(context, type)))
        }
        return action
    }

    const val ACTION_RECORDED = "com.aleph.pointage.AUTO_RECORDED"
}

/** Aides de configuration (permissions, SSID courant, libellés). */
object AutoSetup {

    fun hasFineLocation(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun hasBlePermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 31) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            hasFineLocation(context)
        }

    /** Permissions nécessaires pour la surveillance en arrière-plan. */
    fun runtimePermissions(): Array<String> {
        val list = ArrayList<String>()
        list.add(Manifest.permission.ACCESS_FINE_LOCATION)
        list.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 31) {
            list.add(Manifest.permission.BLUETOOTH_SCAN)
            list.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            list.add(Manifest.permission.NEARBY_WIFI_DEVICES)
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return list.toTypedArray()
    }

    /** SSID du Wi-Fi actuellement connecté, ou null si inconnu / non autorisé. */
    @Suppress("DEPRECATION")
    fun currentSsid(context: Context): String? {
        if (!hasFineLocation(context)) return null
        return runCatching {
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return null
            if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return null
            val info: WifiInfo? = if (Build.VERSION.SDK_INT >= 29) {
                caps.transportInfo as? WifiInfo
            } else {
                context.getSystemService(WifiManager::class.java)?.connectionInfo
            }
            val raw = info?.ssid ?: return null
            if (raw.isBlank() || raw.startsWith("<")) return null
            raw.trim('"')
        }.getOrNull()
    }

    fun ssidFromCaps(caps: NetworkCapabilities?): String? {
        if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return null
        if (Build.VERSION.SDK_INT < 29) return null
        val raw = (caps.transportInfo as? WifiInfo)?.ssid ?: return null
        if (raw.isBlank() || raw.startsWith("<")) return null
        return raw.trim('"')
    }

    fun bluetoothEnabled(context: Context): Boolean = runCatching {
        context.getSystemService(BluetoothAdapter::class.java)?.isEnabled == true
    }.getOrDefault(false)

    fun locationEnabled(context: Context): Boolean = runCatching {
        val lm = context.getSystemService(LocationManager::class.java) ?: return false
        lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }.getOrDefault(false)
}
