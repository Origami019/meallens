package io.github.origami019.meallens.data.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.origami019.meallens.domain.reminder.ReminderSettings
import io.github.origami019.meallens.domain.reminder.ReminderTime
import io.github.origami019.meallens.domain.reminder.ReminderType
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val alarmManager: AlarmManager =
        requireNotNull(context.getSystemService(AlarmManager::class.java))

    fun scheduleAll(settings: ReminderSettings) {
        ReminderType.entries.forEach { type ->
            cancel(type)
            val entry = settings.entry(type)
            if (entry.enabled) schedule(type, entry.time)
        }
    }

    fun schedule(type: ReminderType, time: ReminderTime) {
        alarmManager.setWindow(
            AlarmManager.RTC_WAKEUP,
            nextTriggerMillis(time),
            WINDOW_MILLIS,
            pendingIntent(type),
        )
    }

    fun cancel(type: ReminderType) {
        val intent = pendingIntent(type)
        alarmManager.cancel(intent)
        intent.cancel()
    }

    fun cancelAll() {
        ReminderType.entries.forEach(::cancel)
    }

    internal fun nextTriggerMillis(
        time: ReminderTime,
        now: ZonedDateTime = ZonedDateTime.now(),
    ): Long {
        var next = now
            .withHour(time.hour)
            .withMinute(time.minute)
            .withSecond(0)
            .withNano(0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return next.toInstant().toEpochMilli()
    }

    private fun pendingIntent(type: ReminderType): PendingIntent {
        val intent = Intent(context, MealReminderReceiver::class.java).apply {
            putExtra(MealReminderReceiver.EXTRA_REMINDER_TYPE, type.name)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_BASE + type.ordinal,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        const val REQUEST_CODE_BASE = 4100
        const val WINDOW_MILLIS = 10 * 60 * 1000L
    }
}
