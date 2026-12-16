package dev.eknath.reminders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.datetime.number
import platform.Foundation.NSDateComponents
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

private const val MOST = 60 // iOS keeps 64 and drops the rest

/** Leaves out nothing but the past: iOS never shows a day that is over. */
public class IosReminders : Reminders {
    override fun publish(reminders: List<Reminder>) {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.removeAllPendingNotificationRequests()
        reminders.sortedBy { it.day }.take(MOST).forEach { reminder ->
            val content = UNMutableNotificationContent().apply {
                setTitle(reminder.title)
                setBody(reminder.text)
                setThreadIdentifier(reminder.topic)
                setSound(UNNotificationSound.defaultSound)
            }
            val morning = NSDateComponents().apply {
                year = reminder.day.year.toLong(); month = reminder.day.month.number.toLong(); day = reminder.day.day.toLong(); hour = reminder.hour.toLong()
            }
            center.addNotificationRequest(UNNotificationRequest.requestWithIdentifier(reminder.id, content, UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(morning, repeats = false)), null)
        }
    }
}

@Composable
public actual fun rememberReminderPermission(onAnswer: (Boolean) -> Unit): () -> Unit {
    val answer by rememberUpdatedState(onAnswer)
    return {
        UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { allowed, _ ->
            dispatch_async(dispatch_get_main_queue()) { answer(allowed) }
        }
    }
}
