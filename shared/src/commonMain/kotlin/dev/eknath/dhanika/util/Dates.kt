package dev.eknath.dhanika.util

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import kotlinx.datetime.todayIn
import kotlinx.datetime.yearMonth
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

fun today(clock: Clock = Clock.System, zone: TimeZone = TimeZone.currentSystemDefault()): LocalDate = clock.todayIn(zone)

/** Today, and each new day as it starts. Checks often, because a long delay drifts while a phone sleeps. */
fun currentDay(clock: Clock = Clock.System, zone: () -> TimeZone = TimeZone::currentSystemDefault): Flow<LocalDate> = flow {
    while (true) {
        emit(today(clock, zone()))
        delay(15.minutes)
    }
}.distinctUntilChanged()

fun currentMonth(): Flow<YearMonth> = currentDay().map { it.yearMonth }.distinctUntilChanged()
