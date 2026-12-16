package dev.eknath.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.json.JSONArray
import org.json.JSONObject

private const val CHANNEL = "reminders"
private const val LIST = "list"
private const val NAME = "name"
private const val ICON = "icon"

/**
 * Keeps the list on the phone and sets one alarm, for the first of them. Android forgets alarms when it restarts,
 * and [ReminderReceiver] sets it again from that list. [channelName] is what the phone's settings call these messages.
 */
public class AndroidReminders(private val context: Context, private val channelName: String, private val icon: Int) : Reminders {
    override fun publish(reminders: List<Reminder>) {
        val store = context.store()
        val fresh = reminders.filter { it.millis() > System.currentTimeMillis() }.toJson()
        store.edit().putString(LIST, fresh).putString(NAME, channelName).putInt(ICON, icon).apply()
        context.setAlarm()
    }
}

/** Shows what is due, and sets the alarm for what comes next. Also runs after a restart, an update or a new time zone. */
public class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val (due, waiting) = context.waiting().partition { it.millis() <= System.currentTimeMillis() }
        context.store().edit().putString(LIST, waiting.toJson()).apply()
        due.forEach(context::show)
        context.setAlarm()
    }
}

private fun Context.store() = getSharedPreferences("dev.eknath.reminders", Context.MODE_PRIVATE)

private fun Reminder.millis(): Long = LocalDateTime(day, LocalTime(hour, 0)).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

/** Not to the minute: that would need a permission, and a reminder for a day doesn't. */
private fun Context.setAlarm() {
    val alarms = getSystemService(AlarmManager::class.java)
    val ring = PendingIntent.getBroadcast(this, 0, Intent(this, ReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val first = waiting().minOfOrNull { it.millis() }
    if (first == null) alarms.cancel(ring) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, first, ring)
}

@SuppressLint("MissingPermission") // asked for on the line before
private fun Context.show(reminder: Reminder) {
    val manager = NotificationManagerCompat.from(this)
    if (!manager.areNotificationsEnabled()) return
    manager.createNotificationChannel(NotificationChannel(CHANNEL, store().getString(NAME, null) ?: CHANNEL, NotificationManager.IMPORTANCE_DEFAULT))
    val open = packageManager.getLaunchIntentForPackage(packageName)?.let { PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE) }
    manager.notify(
        reminder.topic, 0,
        NotificationCompat.Builder(this, CHANNEL).setSmallIcon(store().getInt(ICON, android.R.drawable.ic_dialog_info))
            .setContentTitle(reminder.title).setContentText(reminder.text).setContentIntent(open).setAutoCancel(true).build(),
    )
}

private fun Context.waiting(): List<Reminder> {
    val all = JSONArray(store().getString(LIST, null) ?: return emptyList())
    return List(all.length()) { all.getJSONObject(it) }
        .map { Reminder(it.getString("id"), it.getString("title"), it.getString("text"), LocalDate.parse(it.getString("day")), it.optInt("hour", MORNING), it.optString("topic", it.getString("id"))) }
}

private fun List<Reminder>.toJson(): String =
    JSONArray(map { JSONObject().put("id", it.id).put("title", it.title).put("text", it.text).put("day", it.day.toString()).put("hour", it.hour).put("topic", it.topic) }).toString()

@Composable
public actual fun rememberReminderPermission(onAnswer: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val answer by rememberUpdatedState(onAnswer)
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { answer(it) }
    return {
        val allowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (allowed || Build.VERSION.SDK_INT < 33) answer(allowed) else ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
