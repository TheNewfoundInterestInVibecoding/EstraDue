package app.phosphor.tracker.notif

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.phosphor.tracker.data.AppDatabase
import app.phosphor.tracker.data.CustomReminderEntity
import app.phosphor.tracker.data.SettingsStore
import app.phosphor.tracker.pk.CustomReminderRule
import app.phosphor.tracker.pk.ReminderEngine
import app.phosphor.tracker.pk.ReminderRuleType
import app.phosphor.tracker.pk.ScheduleEngine
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.ZoneId

object NotificationScheduler {
    const val CHANNEL_SHOT = "phosphor_shot_channel"
    const val CHANNEL_CUSTOM = "phosphor_custom_channel"

    const val EXTRA_KIND = "kind"
    const val EXTRA_TITLE = "title"
    const val EXTRA_BODY = "body"
    const val EXTRA_ID = "item_id"
    const val EXTRA_DISCREET = "discreet"
    const val KIND_SHOT = "SHOT"
    const val KIND_CUSTOM = "CUSTOM"

    private const val REQ_SHOT = 70001
    private const val REQ_CUSTOM_BASE = 80000

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shot = NotificationChannel(
            CHANNEL_SHOT,
            "Injection Check-Ins",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Scheduled check-in prompts asking if you completed your dose."
            enableVibration(true)
        }
        val custom = NotificationChannel(
            CHANNEL_CUSTOM,
            "Custom Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Custom recurring and specific-date reminders."
            enableVibration(true)
        }
        nm.createNotificationChannel(shot)
        nm.createNotificationChannel(custom)
    }

    fun CustomReminderEntity.toRule(): CustomReminderRule = CustomReminderRule(
        id = id,
        title = title,
        note = note,
        category = category,
        ruleType = runCatching { ReminderRuleType.valueOf(ruleType) }.getOrDefault(ReminderRuleType.ONCE),
        hour = hour,
        minute = minute,
        startDate = runCatching { LocalDate.parse(startDateIso) }.getOrElse { LocalDate.now() },
        endDate = endDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        intervalDays = intervalDays,
        weekdaysCsv = weekdaysCsv,
        monthDay = monthDay,
        nthWeek = nthWeek,
        nthWeekday = nthWeekday,
        specificDatesCsv = specificDatesCsv,
        relativeOffsetDays = relativeOffsetDays,
        isEnabled = isEnabled,
        isDiscreet = isDiscreet,
        lastCompletedDate = lastCompletedDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    )

    suspend fun rescheduleAll(context: Context) {
        val db = AppDatabase.get(context)
        val store = SettingsStore(context)
        val prefs = store.current()
        val blocks = db.dao().getBlocks()
        val actuals = db.dao().getInjections()
        val startMs = ScheduleEngine.startEpochMs(prefs.startDateIso, prefs.defaultHour, prefs.defaultMinute)
        val now = System.currentTimeMillis()
        val timeline = ScheduleEngine.buildTimeline(
            blocks = blocks,
            actuals = actuals,
            startMs = startMs,
            horizonDays = 400.0,
            anchorMode = prefs.anchorMode,
            nowMs = now
        )

        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        // 1. Schedule next HRT shot notification
        cancelAlarm(context, am, REQ_SHOT)
        if (prefs.shotRemindersEnabled && timeline.nextScheduledEvent != null) {
            val next = timeline.nextScheduledEvent
            val triggerMs = maxOf(
                if (prefs.snoozedUntilMs > now) prefs.snoozedUntilMs else next.timestampMs,
                now + 5_000L
            )
            if (next.timestampMs <= now + 30 * 86_400_000L) {
                val title = if (prefs.discreetNotifications) "Routine check-in" else "Injection check-in due"
                val body = if (prefs.discreetNotifications) {
                    "Did you complete your scheduled routine?"
                } else {
                    "Did you do your ${next.doseMg} mg ${next.ester.shortCode} (${next.ester.route})?"
                }
                scheduleExact(
                    context, am, REQ_SHOT, triggerMs,
                    Intent(context, AlarmReceiver::class.java).apply {
                        putExtra(EXTRA_KIND, KIND_SHOT)
                        putExtra(EXTRA_TITLE, title)
                        putExtra(EXTRA_BODY, body)
                        putExtra(EXTRA_ID, next.id)
                        putExtra(EXTRA_DISCREET, prefs.discreetNotifications)
                    }
                )
            }
        }

        // 2. Schedule all enabled custom reminders
        val shotDates = timeline.allEvents
            .filter { !it.isSkipped }
            .map { ScheduleEngine.localDateOf(it.timestampMs, ZoneId.systemDefault()) }
            .toSet()

        val reminders = db.dao().getReminders()
        // Clear old slots up to 200 ids defensively
        for (r in reminders) {
            val req = REQ_CUSTOM_BASE + (r.id.toInt() and 0x7FFF)
            cancelAlarm(context, am, req)
            if (!r.isEnabled) continue
            val nextTs = ReminderEngine.nextTriggerAfter(r.toRule(), now, ZoneId.systemDefault(), shotDates)
                ?: continue
            val title = if (prefs.discreetNotifications || r.isDiscreet) "Scheduled reminder" else r.title
            val body = if (prefs.discreetNotifications || r.isDiscreet) {
                "Tap to view your scheduled item."
            } else {
                r.note.ifBlank { ReminderEngine.summarizeRule(r.toRule()) }
            }
            scheduleExact(
                context, am, req, nextTs,
                Intent(context, AlarmReceiver::class.java).apply {
                    putExtra(EXTRA_KIND, KIND_CUSTOM)
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_BODY, body)
                    putExtra(EXTRA_ID, r.id)
                    putExtra(EXTRA_DISCREET, prefs.discreetNotifications || r.isDiscreet)
                }
            )
        }
    }

    fun scheduleSnooze(context: Context, kind: String, itemId: Long, title: String, body: String, delayMs: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerMs = System.currentTimeMillis() + delayMs
        val req = if (kind == KIND_SHOT) REQ_SHOT else REQ_CUSTOM_BASE + (itemId.toInt() and 0x7FFF)
        scheduleExact(
            context, am, req, triggerMs,
            Intent(context, AlarmReceiver::class.java).apply {
                putExtra(EXTRA_KIND, kind)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_BODY, body)
                putExtra(EXTRA_ID, itemId)
            }
        )
    }

    private fun scheduleExact(context: Context, am: AlarmManager, reqCode: Int, triggerMs: Long, intent: Intent) {
        val pi = PendingIntent.getBroadcast(
            context, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else true
        runCatching {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            }
        }
    }

    private fun cancelAlarm(context: Context, am: AlarmManager, reqCode: Int) {
        val pi = PendingIntent.getBroadcast(
            context, reqCode, Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        am.cancel(pi)
        pi.cancel()
    }

    fun rescheduleBlocking(context: Context) = runBlocking { rescheduleAll(context) }
}
