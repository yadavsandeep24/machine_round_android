package com.example.starter.testutil

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler

/** A clock you move by hand. */
class FakeClock(var now: Instant = Instant.parse("2026-11-27T10:00:00Z")) : Clock {
    override fun now(): Instant = now
    fun advanceBy(duration: Duration) {
        now += duration
    }
}

/**
 * A clock that follows the coroutine test scheduler's virtual time, so `advanceTimeBy(30.seconds)`
 * moves both `delay()` and `clock.now()` together.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SchedulerClock(private val scheduler: TestCoroutineScheduler, private val origin: Instant = Instant.parse("2026-11-27T10:00:00Z")) :
    Clock {
    override fun now(): Instant = origin + scheduler.currentTime.milliseconds
}
