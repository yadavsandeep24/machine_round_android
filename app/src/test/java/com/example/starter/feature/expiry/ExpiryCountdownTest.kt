package com.example.starter.feature.expiry

import com.example.starter.testutil.FakeClock
import com.google.common.truth.Truth.assertThat
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Test

class ExpiryCountdownTest {

    private val clock = FakeClock()

    @Test
    fun `remaining time follows the injected clock`() {
        val countdown = ExpiryCountdown.startingNow(clock, 2.minutes)
        assertThat(countdown.remaining()).isEqualTo(2.minutes)

        clock.advanceBy(45.seconds)

        assertThat(countdown.remaining()).isEqualTo(75.seconds)
        assertThat(countdown.isExpired()).isFalse()
    }

    @Test
    fun `remaining never goes negative and expiry is inclusive`() {
        val countdown = ExpiryCountdown.startingNow(clock, 10.seconds)

        clock.advanceBy(10.seconds)
        assertThat(countdown.isExpired()).isTrue()
        assertThat(countdown.remaining()).isEqualTo(Duration.ZERO)

        clock.advanceBy(1.minutes)
        assertThat(countdown.remaining()).isEqualTo(Duration.ZERO)
    }

    @Test
    fun `fraction left drives the progress bar`() {
        val countdown = ExpiryCountdown.startingNow(clock, 100.seconds)
        clock.advanceBy(25.seconds)
        assertThat(countdown.fractionLeft(100.seconds)).isWithin(0.001f).of(0.75f)
        assertThat(countdown.fractionLeft(Duration.ZERO)).isEqualTo(0f)
    }

    @Test
    fun `label rounds partial seconds up`() {
        assertThat(125.seconds.toCountdownLabel()).isEqualTo("2:05")
        assertThat(1.milliseconds.toCountdownLabel()).isEqualTo("0:01")
        assertThat(59_001.milliseconds.toCountdownLabel()).isEqualTo("1:00")
        assertThat(Duration.ZERO.toCountdownLabel()).isEqualTo("0:00")
    }

    @Test
    fun `legacy Long-millis version gives the same answer but with untyped units`() {
        var nowMillis = clock.now().toEpochMilliseconds()
        val legacy = LegacyExpiryCountdown(nowMillis = { nowMillis }, expiresAtMillis = nowMillis + 120_000L)
        val modern = ExpiryCountdown.startingNow(clock, 2.minutes)

        nowMillis += 45_000L
        clock.advanceBy(45.seconds)

        assertThat(legacy.remainingMillis()).isEqualTo(modern.remaining().inWholeMilliseconds)
        assertThat(legacy.isExpired()).isEqualTo(modern.isExpired())
    }
}
