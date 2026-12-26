package com.vehiclemanager.app.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.vehiclemanager.app.MainActivity
import com.vehiclemanager.app.R
import com.vehiclemanager.app.ui.format.label
import com.vehiclemanager.domain.logic.Reminder
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class ReminderNotifier @Inject constructor(@ApplicationContext private val context: Context) {

    /** Returns false if notifications are blocked. */
    @android.annotation.SuppressLint("MissingPermission")
    fun show(reminder: Reminder): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        val open = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_VEHICLE_ID, reminder.vehicleId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(
            context, reminder.key.hashCode(), open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF2DD4BF.toInt())
            .setContentTitle(ReminderText.title(reminder.docType.label(), reminder.daysLeft))
            .setContentText(ReminderText.body(reminder.vehicleName, reminder.regNumber, reminder.validUntil))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        manager.notify(reminder.key.hashCode(), notification)
        return true
    }

    companion object {
        const val CHANNEL_ID = "expiry_reminders"

        fun createChannel(context: Context) {
            val channel = NotificationChannel(CHANNEL_ID, "Document expiry reminders", NotificationManager.IMPORTANCE_DEFAULT)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
