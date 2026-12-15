package com.khoryz666.waypoint.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.domain.Lang

/** Posts and cancels the evening check-in notification (no usage or overlay permission). */
object CheckInNotifications {
    const val CHANNEL_ID = "evening_check_in"
    const val NOTIFICATION_ID = 9

    fun post(context: Context, title: String, stepTitle: String, stepId: Long, lang: Lang) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                lang.t("Evening check-in", "晚间提醒"),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(stepTitle)
            .setContentIntent(CheckInIntents.openPause(context, stepId))
            .addAction(0, lang.t("Start", "开始"), CheckInIntents.action(context, CheckInIntents.ACTION_START, stepId, 201))
            .addAction(0, lang.t("Tomorrow", "明天"), CheckInIntents.action(context, CheckInIntents.ACTION_TOMORROW, stepId, 202))
            .addAction(0, lang.t("Not tonight", "今晚不用"), CheckInIntents.action(context, CheckInIntents.ACTION_NOT_TONIGHT, stepId, 203))
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
    }
}
