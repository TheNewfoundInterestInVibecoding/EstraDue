package app.phosphor.tracker.notif

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.phosphor.tracker.MainActivity
import app.phosphor.tracker.PhosphorApp
import app.phosphor.tracker.R
import app.phosphor.tracker.data.InjectionEntity
import app.phosphor.tracker.pk.ScheduleEngine
import app.phosphor.tracker.widget.PhosphorWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NotificationScheduler.createChannels(context)
        val kind = intent.getStringExtra(NotificationScheduler.EXTRA_KIND) ?: NotificationScheduler.KIND_SHOT
        val title = intent.getStringExtra(NotificationScheduler.EXTRA_TITLE) ?: "Phosphor"
        val body = intent.getStringExtra(NotificationScheduler.EXTRA_BODY) ?: "Check-in due."
        val itemId = intent.getLongExtra(NotificationScheduler.EXTRA_ID, 0L)
        val isShot = kind == NotificationScheduler.KIND_SHOT

        val openAppPi = PendingIntent.getActivity(
            context, if (isShot) 9001 else 9002 + (itemId.toInt() and 0x7FF),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_checkin", isShot)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(
            context,
            if (isShot) NotificationScheduler.CHANNEL_SHOT else NotificationScheduler.CHANNEL_CUSTOM
        )
            .setSmallIcon(R.drawable.ic_notif_phosphor)
            .setContentTitle(title)
            .setContentText(body)
            .setColor(0xFF3DFF8F.toInt())
            .setPriority(if (isShot) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openAppPi)

        if (isShot) {
            val donePi = PendingIntent.getBroadcast(
                context, 9101,
                Intent(context, NotificationActionReceiver::class.java).apply {
                    action = NotificationActionReceiver.ACTION_SHOT_DONE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val snoozePi = PendingIntent.getBroadcast(
                context, 9102,
                Intent(context, NotificationActionReceiver::class.java).apply {
                    action = NotificationActionReceiver.ACTION_SHOT_SNOOZE
                    putExtra(NotificationScheduler.EXTRA_TITLE, title)
                    putExtra(NotificationScheduler.EXTRA_BODY, body)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val skipPi = PendingIntent.getBroadcast(
                context, 9103,
                Intent(context, NotificationActionReceiver::class.java).apply {
                    action = NotificationActionReceiver.ACTION_SHOT_SKIP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "✓ Done", donePi)
            builder.addAction(0, "Snooze 1h", snoozePi)
            builder.addAction(0, "Skip", skipPi)
        } else {
            val donePi = PendingIntent.getBroadcast(
                context, 9200 + (itemId.toInt() and 0x7FF),
                Intent(context, NotificationActionReceiver::class.java).apply {
                    action = NotificationActionReceiver.ACTION_CUSTOM_DONE
                    putExtra(NotificationScheduler.EXTRA_ID, itemId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val snoozePi = PendingIntent.getBroadcast(
                context, 9300 + (itemId.toInt() and 0x7FF),
                Intent(context, NotificationActionReceiver::class.java).apply {
                    action = NotificationActionReceiver.ACTION_CUSTOM_SNOOZE
                    putExtra(NotificationScheduler.EXTRA_ID, itemId)
                    putExtra(NotificationScheduler.EXTRA_TITLE, title)
                    putExtra(NotificationScheduler.EXTRA_BODY, body)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "✓ Done", donePi)
            builder.addAction(0, "Snooze 1h", snoozePi)
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notifId = if (isShot) 5001 else 6000 + (itemId.toInt() and 0x7FF)
        nm.notify(notifId, builder.build())

        // Schedule next occurrence for custom reminders automatically
        if (!isShot) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { NotificationScheduler.rescheduleAll(context) }
                pending.finish()
            }
        }
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_SHOT_DONE = "app.phosphor.ACTION_SHOT_DONE"
        const val ACTION_SHOT_SNOOZE = "app.phosphor.ACTION_SHOT_SNOOZE"
        const val ACTION_SHOT_SKIP = "app.phosphor.ACTION_SHOT_SKIP"
        const val ACTION_CUSTOM_DONE = "app.phosphor.ACTION_CUSTOM_DONE"
        const val ACTION_CUSTOM_SNOOZE = "app.phosphor.ACTION_CUSTOM_SNOOZE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as PhosphorApp
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                when (intent.action) {
                    ACTION_SHOT_DONE -> {
                        val prefs = app.store.current()
                        val blocks = app.db.dao().getBlocks()
                        val actuals = app.db.dao().getInjections()
                        val startMs = ScheduleEngine.startEpochMs(prefs.startDateIso, prefs.defaultHour, prefs.defaultMinute)
                        val tl = ScheduleEngine.buildTimeline(blocks, actuals, startMs, anchorMode = prefs.anchorMode)
                        val vial = app.db.dao().getVials().firstOrNull { it.isActive }
                        val vol = vial?.let { if (it.concentrationMgMl > 0) tl.primaryDoseMg / it.concentrationMgMl else null }
                        app.repo.logInjectionAndUpdateInventory(
                            InjectionEntity(
                                timestampMs = System.currentTimeMillis(),
                                esterName = tl.primaryEster.name,
                                doseMg = tl.primaryDoseMg,
                                volumeMl = vol,
                                route = tl.primaryEster.route,
                                status = "LOGGED",
                                reanchorFromHere = true,
                                vialId = vial?.id,
                                notes = "Logged from notification"
                            ),
                            prefs.autoDecrementVial,
                            prefs.autoDecrementSupplies
                        )
                        app.store.update { it.copy(snoozedUntilMs = 0L) }
                        nm.cancel(5001)
                        NotificationScheduler.rescheduleAll(context)
                        PhosphorWidgets.updateAll(context)
                    }
                    ACTION_SHOT_SNOOZE -> {
                        val until = System.currentTimeMillis() + 3_600_000L
                        app.store.update { it.copy(snoozedUntilMs = until) }
                        NotificationScheduler.scheduleSnooze(
                            context, NotificationScheduler.KIND_SHOT, 0L,
                            intent.getStringExtra(NotificationScheduler.EXTRA_TITLE) ?: "Routine check-in",
                            intent.getStringExtra(NotificationScheduler.EXTRA_BODY) ?: "Reminder snoozed 1h",
                            3_600_000L
                        )
                        nm.cancel(5001)
                    }
                    ACTION_SHOT_SKIP -> {
                        val prefs = app.store.current()
                        val blocks = app.db.dao().getBlocks()
                        val actuals = app.db.dao().getInjections()
                        val startMs = ScheduleEngine.startEpochMs(prefs.startDateIso, prefs.defaultHour, prefs.defaultMinute)
                        val tl = ScheduleEngine.buildTimeline(blocks, actuals, startMs, anchorMode = prefs.anchorMode)
                        app.db.dao().upsertInjection(
                            InjectionEntity(
                                timestampMs = System.currentTimeMillis(),
                                esterName = tl.primaryEster.name,
                                doseMg = tl.primaryDoseMg,
                                route = tl.primaryEster.route,
                                status = "SKIPPED",
                                reanchorFromHere = false,
                                notes = "Skipped from notification"
                            )
                        )
                        nm.cancel(5001)
                        NotificationScheduler.rescheduleAll(context)
                        PhosphorWidgets.updateAll(context)
                    }
                    ACTION_CUSTOM_DONE -> {
                        val id = intent.getLongExtra(NotificationScheduler.EXTRA_ID, 0L)
                        val r = app.db.dao().getReminders().firstOrNull { it.id == id }
                        if (r != null) {
                            app.db.dao().upsertReminder(r.copy(lastCompletedDateIso = LocalDate.now().toString()))
                        }
                        nm.cancel(6000 + (id.toInt() and 0x7FF))
                        NotificationScheduler.rescheduleAll(context)
                    }
                    ACTION_CUSTOM_SNOOZE -> {
                        val id = intent.getLongExtra(NotificationScheduler.EXTRA_ID, 0L)
                        NotificationScheduler.scheduleSnooze(
                            context, NotificationScheduler.KIND_CUSTOM, id,
                            intent.getStringExtra(NotificationScheduler.EXTRA_TITLE) ?: "Reminder",
                            intent.getStringExtra(NotificationScheduler.EXTRA_BODY) ?: "",
                            3_600_000L
                        )
                        nm.cancel(6000 + (id.toInt() and 0x7FF))
                    }
                }
            }
            pending.finish()
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> Unit
            else -> return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                NotificationScheduler.rescheduleAll(context)
                PhosphorWidgets.updateAll(context)
            }
            pending.finish()
        }
    }
}
