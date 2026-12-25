package com.tingke.listening

import android.app.Application
import com.tingke.listening.data.TingkeStore
import com.tingke.listening.service.TrackingService
import com.tingke.listening.service.WeeklyReminder

class TingkeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        TingkeStore.init(this)
        TrackingService.ensureChannel(this)
        WeeklyReminder.ensureChannel(this)
    }
}
