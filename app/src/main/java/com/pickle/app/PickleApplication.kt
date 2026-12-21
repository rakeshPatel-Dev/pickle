package com.pickle.app

import android.app.Application
import com.pickle.app.notifications.NotificationHelper
import com.pickle.app.util.AppPreferences
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class PickleApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppPreferences.init(this)
        NotificationHelper.createChannels(this)
    }
}
