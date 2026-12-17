package com.aleph.pointage

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        DataStore.init(context)
        Notifications.showReminder(context)
    }
}
