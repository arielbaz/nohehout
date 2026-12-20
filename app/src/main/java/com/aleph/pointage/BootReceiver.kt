package com.aleph.pointage

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        DataStore.init(context)
        Notifications.ensureChannel(context)
        Notifications.scheduleReminder(context, DataStore.settings())
        AutoMonitorService.sync(context)
    }
}
