package com.autoclip.studio

import android.app.Application
import com.autoclip.studio.core.AppSettings
import com.autoclip.studio.core.JobStore
import com.autoclip.studio.work.Notifications

class AutoClipApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        JobStore.init(this)
        AppSettings.init(this)
        Notifications.createChannel(this)
    }

    companion object {
        lateinit var instance: AutoClipApp
            private set
    }
}
