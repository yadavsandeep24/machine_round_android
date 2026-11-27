package com.example.starter.feature.expiry

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * NEW WAY (Kotlin 2.3): `kotlin.time.Clock` and `kotlin.time.Instant` are stable in the standard library.
 *
 * - Pure Kotlin: no `java.time`, so no core library desugaring on minSdk 24 and it works in KMP `commonMain`.
 * - The clock is injected, so tests control "now" instead of sleeping.
 */
class ExpiryCountdown(private val clock: Clock, val expiresAt: Instant) {

    /** Time left, never negative. */
    fun remaining(): Duration = (expiresAt - clock.now()).coerceAtLeast(Duration.ZERO)

    fun isExpired(): Boolean = clock.now() >= expiresAt

    /** Fraction of [window] still left (1.0 = just started, 0.0 = expired). For a progress bar. */
    fun fractionLeft(window: Duration): Float = if (window <= Duration.ZERO) {
        0f
    } else {
        (remaining() / window).toFloat().coerceIn(0f, 1f)
    }

    companion object {
        /** Starts a countdown that ends [window] from now. */
        fun startingNow(clock: Clock, window: Duration): ExpiryCountdown = ExpiryCountdown(clock, clock.now() + window)
    }
}

/** "4:05" style label. Rounds UP so the UI shows 0:01 until the very last moment, then 0:00. */
fun Duration.toCountdownLabel(): String {
    val whole = inWholeSeconds.seconds
    val rounded = if (this > whole) whole + 1.seconds else whole
    return rounded.toComponents { minutes, seconds, _ -> "$minutes:${seconds.toString().padStart(2, '0')}" }
}

/**
 * OLD WAY, kept for comparison: epoch millis as a raw `Long` and a `() -> Long` time source.
 * Units are implicit (millis? seconds?), arithmetic is manual and every caller must remember to clamp.
 */
class LegacyExpiryCountdown(private val nowMillis: () -> Long = System::currentTimeMillis, val expiresAtMillis: Long) {
    fun remainingMillis(): Long = maxOf(0L, expiresAtMillis - nowMillis())
    fun isExpired(): Boolean = nowMillis() >= expiresAtMillis
}
