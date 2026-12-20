package com.aleph.pointage

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        DataStore.init(this)
        // Applique la langue enregistrée (fr / he) à toute l'application.
        val tag = DataStore.savedLanguage(this)
        val current = AppCompatDelegate.getApplicationLocales().toLanguageTags().let { if (it == "iw") "he" else it }
        if (current != tag) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
        Notifications.ensureChannel(this)
        Notifications.scheduleReminder(this, DataStore.settings())
        // Redémarre la surveillance automatique si elle était activée.
        AutoMonitorService.sync(this)
    }
}
