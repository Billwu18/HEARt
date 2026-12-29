package com.tingke.listening

import android.app.Application
import com.tingke.listening.data.DiagnosticsLog
import com.tingke.listening.data.TingkeStore
import com.tingke.listening.service.TrackingService
import com.tingke.listening.service.WeeklyReminder

class TingkeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DiagnosticsLog.init(this)
        TingkeStore.init(this)
        TrackingService.ensureChannel(this)
        WeeklyReminder.ensureChannel(this)
    }
}
