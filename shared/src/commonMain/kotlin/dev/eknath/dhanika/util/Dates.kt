package dev.eknath.dhanika.util

import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

fun today(clock: Clock = Clock.System, zone: TimeZone = TimeZone.currentSystemDefault()): LocalDate = clock.todayIn(zone)

fun timeNow(clock: Clock = Clock.System, zone: TimeZone = TimeZone.currentSystemDefault()): LocalTime = clock.now().toLocalDateTime(zone).let { LocalTime(it.hour, it.minute) }

/** Today, and each new day as it starts. Checks often, because a long delay drifts while a phone sleeps. */
fun currentDay(clock: Clock = Clock.System, zone: () -> TimeZone = TimeZone::currentSystemDefault): Flow<LocalDate> = flow {
    while (true) {
        emit(today(clock, zone()))
        delay(15.minutes)
    }
}.distinctUntilChanged()
