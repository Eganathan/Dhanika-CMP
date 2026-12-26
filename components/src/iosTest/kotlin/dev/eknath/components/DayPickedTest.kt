package dev.eknath.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSTimeZone
import platform.Foundation.timeZoneWithName
import platform.UIKit.UICalendarSelectionSingleDate

/** A day goes to the system's calendar and comes back as the same day, wherever the device is. Run by `:components:iosSimulatorArm64Test`. */
class DayPickedTest {
    @Test fun noTimeZoneMovesADay() {
        val zones = listOf("Pacific/Kiritimati", "Pacific/Pago_Pago", "Asia/Kolkata", "America/Santiago", "UTC")
        val days = listOf(LocalDate(2026, 1, 1), LocalDate(2026, 12, 31), LocalDate(2028, 2, 29), LocalDate(2026, 4, 5), LocalDate(2026, 9, 6))
        for (zone in zones) {
            val calendar = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian)
            calendar.timeZone = NSTimeZone.timeZoneWithName(zone)!!
            for (day in days) {
                var picked: LocalDate? = null
                val delegate = DayPicked(calendar, { null }, { picked = it })
                delegate.dateSelection(UICalendarSelectionSingleDate(delegate = delegate), didSelectDate = day.components(calendar))
                assertEquals(day, picked, "$day in $zone")
            }
        }
    }

    @Test fun pressingTheChosenDayAgainPicksItAgain() {
        val calendar = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian)
        val picked = mutableListOf<LocalDate>()
        var chosen: LocalDate? = LocalDate(2026, 12, 26)
        val delegate = DayPicked(calendar, { chosen }, { picked += it })
        val selection = UICalendarSelectionSingleDate(delegate = delegate)
        delegate.dateSelection(selection, didSelectDate = null)
        chosen = null
        delegate.dateSelection(selection, didSelectDate = null)
        assertEquals(listOf(LocalDate(2026, 12, 26)), picked)
    }
}
