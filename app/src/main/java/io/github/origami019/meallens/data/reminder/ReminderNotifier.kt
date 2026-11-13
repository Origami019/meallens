package io.github.origami019.meallens.data.reminder

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.origami019.meallens.MainActivity
import io.github.origami019.meallens.R
import io.github.origami019.meallens.domain.reminder.ReminderType
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderNotifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    fun ensureChannel() {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "三餐提醒",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "每天按设定时间提醒记录早餐、午餐和晚餐"
        }
        manager.createNotificationChannel(channel)
    }

    fun show(type: ReminderType) {
        if (!canNotify()) return
        ensureChannel()

        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_BASE + type.ordinal,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("${type.label}时间到了")
            .setContentText(type.notificationText)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        context.getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID_BASE + type.ordinal, notification)
    }

    fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private companion object {
        const val CHANNEL_ID = "meal_reminders"
        const val NOTIFICATION_ID_BASE = 5100
    }
}
