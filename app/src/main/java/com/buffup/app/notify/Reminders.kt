package com.buffup.app.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.buffup.app.MainActivity
import com.buffup.app.R
import com.buffup.app.data.SaveRepository
import com.buffup.app.game.Daily.currentStreak
import com.buffup.app.game.Daily.goalMet
import com.buffup.app.game.Daily.goalProgress
import com.buffup.app.game.Daily.raidBoss
import com.buffup.app.game.Daily.raidProgress
import com.buffup.app.game.Daily.setsOn
import com.buffup.app.game.GameSave
import com.buffup.app.game.Progression.rolledToDay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Schedules the daily reminders and keeps the home-screen widget current. */
object Reminders {
    private const val CHANNEL = "daily"
    private const val EXTRA_KIND = "kind"

    fun today(): Long = LocalDate.now().toEpochDay()

    /** Sets the next alarm for each reminder kind from [save], replacing any earlier one. */
    fun schedule(context: Context, save: GameSave) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        for (kind in Nudges.Kind.entries) {
            val pending = pendingFor(context, kind)
            alarms.cancel(pending)
            if (!save.remindersOn || !save.onboarded) continue
            val minutes = Nudges.minutes(save, kind) ?: continue
            val now = LocalDateTime.now()
            var at = now.toLocalDate().atTime(minutes / 60, minutes % 60)
            if (!at.isAfter(now)) at = at.plusDays(1)
            val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            // An inexact alarm within a quarter of an hour is plenty and needs no special permission.
            alarms.setWindow(AlarmManager.RTC_WAKEUP, millis, 15 * 60_000L, pending)
        }
    }

    private fun pendingFor(context: Context, kind: Nudges.Kind): PendingIntent = PendingIntent.getBroadcast(
        context, kind.ordinal,
        Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_KIND, kind.name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    internal fun fire(context: Context, kindName: String?, save: GameSave) {
        val kind = Nudges.Kind.entries.firstOrNull { it.name == kindName } ?: return
        val nudge = Nudges.nudge(save, today(), kind) ?: return
        if (!canNotify(context)) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Daily reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A nudge when today's goal is still open, and a last call while a streak is at stake."
            }
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(0xFFC8F542.toInt())
            .setContentTitle(nudge.title)
            .setContentText(nudge.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(nudge.text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(kind.ordinal, notification)
        } catch (_: SecurityException) {
            // Permission was revoked between the check and the call.
        }
    }

    /** Redraws every BuffUp widget on the home screen from [save]. */
    fun updateWidgets(context: Context, save: GameSave) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(context, StreakWidget::class.java))
        if (ids.isEmpty()) return
        val views = widgetViews(context, save.rolledToDay(today()))
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    private fun widgetViews(context: Context, save: GameSave): RemoteViews {
        val today = today()
        val streak = save.currentStreak(today)
        val done = save.goalMet(today)
        val sets = save.setsOn(today)
        return RemoteViews(context.packageName, R.layout.widget_streak).apply {
            setTextViewText(R.id.widget_streak, "$streak")
            setTextViewText(R.id.widget_streak_label, if (streak == 1) "day streak" else "day streak")
            setTextViewText(
                R.id.widget_goal,
                if (done) "Goal done. Loot waiting." else "%.0f of %d sets today".format(sets.toDouble(), save.goalSets),
            )
            setProgressBar(R.id.widget_progress, 100, (save.goalProgress(today) * 100).toInt(), false)
            setTextViewText(R.id.widget_raid, "${raidBoss(today).name}: ${(100 - save.raidProgress(today) * 100).toInt()}% HP")
            setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
            )
        }
    }

    /** Loads the save off the main thread and runs [block] with it, keeping a receiver alive meanwhile. */
    internal fun withSave(receiver: BroadcastReceiver, context: Context, block: (GameSave) -> Unit) {
        val pending = receiver.goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                block(SaveRepository(context.applicationContext).load())
            } finally {
                pending.finish()
            }
        }
    }

    const val KIND = EXTRA_KIND
}

/** Fires a reminder, then books the next one. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.withSave(this, context) { save ->
            Reminders.fire(context, intent.getStringExtra(Reminders.KIND), save)
            Reminders.schedule(context, save)
            Reminders.updateWidgets(context, save)
        }
    }
}

/** Alarms do not survive a reboot or an app update; this books them again. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.withSave(this, context) { save ->
            Reminders.schedule(context, save)
            Reminders.updateWidgets(context, save)
        }
    }
}

/** The home-screen widget: streak, today's goal and the raid boss. */
class StreakWidget : android.appwidget.AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        Reminders.withSave(this, context) { Reminders.updateWidgets(context, it) }
    }
}
