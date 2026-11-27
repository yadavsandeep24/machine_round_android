# Latest feature: `kotlin.time.Clock` and `Instant` in the standard library (Android / Kotlin, Kotlin 2.3.0, 16 Dec 2025)

Branch: `latest/2026-11-27-kotlin-time-clock` (built on `01-minimal`).

## What's new

Kotlin 2.3.0 makes `kotlin.time.Clock` and `kotlin.time.Instant` stable and available by default. They were added in Kotlin 2.1.20 behind `@ExperimentalTime`. You no longer need an opt-in, and you no longer need the separate `kotlinx-datetime` library just to read "now" and do time maths.

- `Clock` is an interface with one function: `now(): Instant`. `Clock.System` is the real wall clock.
- `Instant` is a point in time. `Instant - Instant` gives a `Duration`. `Instant + Duration` gives an `Instant`.
- It is pure Kotlin. It works on every Android API level and in Kotlin Multiplatform `commonMain`.

Official sources:
- [What's new in Kotlin 2.3.0](https://kotlinlang.org/docs/whatsnew23.html) (kotlinlang.org, 16 Dec 2025)
- [Kotlin 2.3.0 released](https://blog.jetbrains.com/kotlin/2025/12/kotlin-2-3-0-released/) (JetBrains Kotlin blog, Dec 2025)
- [Kotlin 2.3 compatibility guide](https://kotlinlang.org/docs/compatibility-guide-23.html) (kotlinlang.org; covers the removed `kotlinOptions.jvmTarget`)

## Why it matters

Time-based UI is everywhere in payments: OTP resend timers, UPI collect requests, 3-DS windows, seat holds, session expiry. The usual bugs are:

- Calling `System.currentTimeMillis()` deep inside a ViewModel, so tests have to sleep or cannot run at all.
- Passing raw `Long` values, so nobody knows if a number is millis or seconds.
- Counting ticks (`seconds--` every `delay(1000)`), which drifts when the app is paused or a tick is late.

An injected `Clock` fixes all three. Time is typed (`Instant`, `Duration`), tests replace the clock, and the UI is always derived from `expiresAt - clock.now()`.

Use it when you need wall-clock time (deadlines, timestamps from a server). Do not use it to measure elapsed time for performance; use `TimeSource.Monotonic` (`markNow()`) for that, because the wall clock can jump when the user changes the device time. If you need calendars, time zones or `LocalDate`, you still need `kotlinx-datetime` (or `java.time`).

## Before vs after

```kotlin
// Before: untyped Long millis, hidden global time source, java.time needs desugaring on minSdk < 26
class LegacyExpiryCountdown(
    private val nowMillis: () -> Long = System::currentTimeMillis,
    val expiresAtMillis: Long,
) {
    fun remainingMillis(): Long = maxOf(0L, expiresAtMillis - nowMillis())
}

// After (Kotlin 2.3): stable stdlib Clock + Instant, typed Duration maths, no opt-in
class ExpiryCountdown(private val clock: Clock, val expiresAt: Instant) {
    fun remaining(): Duration = (expiresAt - clock.now()).coerceAtLeast(Duration.ZERO)
    fun isExpired(): Boolean = clock.now() >= expiresAt
}

// Tests: a clock that follows coroutine virtual time
class SchedulerClock(private val scheduler: TestCoroutineScheduler, private val origin: Instant) : Clock {
    override fun now(): Instant = origin + scheduler.currentTime.milliseconds
}
```

## How this branch uses it

The home screen is a "complete payment before the hold expires" screen with a live countdown, a progress bar, Pay, +30s extend (max 2) and New hold.

- `app/src/main/java/com/example/starter/feature/expiry/ExpiryCountdown.kt`: the new `Clock`/`Instant` countdown, the `m:ss` label, and the old `Long`-millis version for comparison.
- `app/src/main/java/com/example/starter/feature/expiry/PaymentExpiryViewModel.kt`: MVI ViewModel; ticks on whole-second boundaries but always derives the label from the clock, so it cannot drift.
- `app/src/main/java/com/example/starter/feature/expiry/PaymentExpiryScreen.kt`: Compose UI and effect handling (snackbar).
- `app/src/main/java/com/example/starter/core/di/CommonModule.kt`: provides `Clock.System` through Hilt.
- `app/src/main/java/com/example/starter/navigation/AppNavHost.kt`: the home route now shows the countdown.
- `app/src/test/java/com/example/starter/testutil/TestClock.kt`: `FakeClock` (move by hand) and `SchedulerClock` (follows `runTest` virtual time).
- `app/src/test/java/com/example/starter/feature/expiry/ExpiryCountdownTest.kt`: countdown maths, clamping, label rounding, and old-vs-new parity.
- `app/src/test/java/com/example/starter/feature/expiry/PaymentExpiryViewModelTest.kt`: countdown, expiry effect, extend cap, pay after expiry, restart; all in virtual time.

## Interview talking points

- "I never call `Clock.System.now()` or `System.currentTimeMillis()` inside business logic. I inject a `Clock`, the same way I inject a dispatcher."
- "The UI value is derived from `expiresAt - now`, not from counting ticks. If a tick is late or the app was in the background, the next render is still correct."
- "In tests I tie the fake clock to the `TestCoroutineScheduler`, so `advanceTimeBy(2.minutes)` moves both `delay()` and `now()`. The test runs in milliseconds with no sleeps."
- "Since Kotlin 2.3, `Clock` and `Instant` are stable in the stdlib, so this works on minSdk 24 without core library desugaring and is ready for KMP `commonMain`."
- "The client timer is for UX. The server still decides whether a payment hold is valid."
- "For measuring elapsed time I use `TimeSource.Monotonic`, because wall-clock time can jump."

Likely follow-ups:
- **Why not `java.time.Clock`?** It needs API 26 or desugaring on Android, and it is JVM only. `kotlin.time.Clock` is pure Kotlin and easier to fake (one function).
- **What if the user changes the device time?** The wall clock jumps, so the countdown jumps. For security decisions, trust the server's expiry; for local elapsed time, use a monotonic time source.
- **How do you keep the timer across rotation and process death?** The ViewModel owns `expiresAt`, so rotation does not reset it. For process death, save `expiresAt.toEpochMilliseconds()` in `SavedStateHandle` and rebuild the countdown from it.

## Gotchas and compatibility

- Needs Kotlin 2.3.0+ for the stable, no-opt-in API. On Kotlin 2.1.20 to 2.2.x the same API exists but needs `@OptIn(ExperimentalTime::class)`.
- If you used `kotlinx.datetime.Instant`/`Clock` before: `kotlinx-datetime` 0.7+ uses the stdlib types, so old code may need import changes.
- Works on all Android API levels (this app's minSdk is 24).
- Dependency bumps made in this branch (`gradle/libs.versions.toml`):
  - Kotlin `2.1.0` to `2.3.21` (the Compose compiler and serialization plugins follow the Kotlin version)
  - KSP `2.1.0-1.0.29` to `2.3.7` (KSP2; versions are no longer tied to the Kotlin version)
  - Hilt `2.54` to `2.58` (2.57.x fails with "Metadata version 2.3.0, maximum supported 2.2.0")
- Build script change: Kotlin 2.3 makes `kotlinOptions { jvmTarget = "17" }` an error. `app/build.gradle.kts` now uses `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }`.
- Kotlin 2.3 warns about annotations on constructor `val`s. `core/ui/UiText.kt` now uses `@param:StringRes` to keep the build warning-free.

## Run it

```bash
git checkout latest/2026-11-27-kotlin-time-clock
./gradlew testDebugUnitTest
./gradlew ktlintCheck detekt
./gradlew installDebug      # with a device or emulator attached
```
