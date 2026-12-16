package com.aacroche.polenalert.data.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.aacroche.polenalert.MainActivity
import com.aacroche.polenalert.R
import com.aacroche.polenalert.data.notifications.NotificationConstants.POLLEN_ALERTS_CHANNEL_ID
import com.aacroche.polenalert.data.notifications.NotificationConstants.POLLEN_ALERT_ID
import com.aacroche.polenalert.domain.model.PollenAlert
import com.aacroche.polenalert.domain.model.PollenNotifier
import com.aacroche.polenalert.ui.theme.labelRes
import com.aacroche.polenalert.ui.theme.nameRes
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject

class AndroidPollenNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
): PollenNotifier {

    @SuppressLint("MissingPermission")   // el permiso se comprueba en canNotify(), al principio de la función
    override fun showPollenAlert(alert: PollenAlert) {
        if (!canNotify()) return

        val dominant = alert.readings.maxByOrNull { it.level.ordinal } ?: return
        val levelText = context.getString(dominant.level.labelRes()).lowercase()

        val title = alert.placeName
            ?.let { context.getString(R.string.notification_title_place, levelText, it) }
            ?: context.getString(R.string.notification_title, levelText)

        val text = alert.readings.joinToString(separator = ", ") { reading ->
            "${context.getString(reading.type.nameRes())}: ${context.getString(reading.level.labelRes())}"
        }

        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            ),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(context, POLLEN_ALERTS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notifications)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(POLLEN_ALERT_ID, notification)
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
}
