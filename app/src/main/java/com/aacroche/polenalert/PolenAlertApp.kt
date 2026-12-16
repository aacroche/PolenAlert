package com.aacroche.polenalert


import android.R.attr.description
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.aacroche.polenalert.data.notifications.NotificationConstants.POLLEN_ALERTS_CHANNEL_ID
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class PolenAlertApp : Application() {

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            POLLEN_ALERTS_CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = getString(R.string.notification_channel_description) }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}