package com.example.starter.feature.expiry

import androidx.lifecycle.viewModelScope
import com.example.starter.core.mvi.MviState
import com.example.starter.core.mvi.MviViewModel
import com.example.starter.core.mvi.UiEffect
import com.example.starter.core.mvi.UiIntent
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A payment hold (UPI collect request, card 3-DS window, reserved seat) that expires.
 * The screen shows a live countdown and disables "Pay" when time is up.
 */
data class PaymentExpiryState(
    val label: String = "",
    val fractionLeft: Float = 1f,
    val isExpired: Boolean = false,
    val extensionsLeft: Int = PaymentExpiryViewModel.MAX_EXTENSIONS
) : MviState {
    val canPay: Boolean get() = !isExpired
    val canExtend: Boolean get() = !isExpired && extensionsLeft > 0
}

sealed interface PaymentExpiryIntent : UiIntent {
    data object Extend : PaymentExpiryIntent
    data object Restart : PaymentExpiryIntent
    data object Pay : PaymentExpiryIntent
}

sealed interface PaymentExpiryEffect : UiEffect {
    data object PaymentStarted : PaymentExpiryEffect
    data object HoldExpired : PaymentExpiryEffect
}

@HiltViewModel
class PaymentExpiryViewModel @Inject constructor(private val clock: Clock) :
    MviViewModel<PaymentExpiryIntent, PaymentExpiryState, PaymentExpiryEffect>(PaymentExpiryState()) {

    private var window: Duration = HOLD_WINDOW
    private var countdown = ExpiryCountdown.startingNow(clock, window)
    private var ticker: Job? = null

    init {
        startTicking()
    }

    override fun handleIntent(intent: PaymentExpiryIntent) {
        when (intent) {
            PaymentExpiryIntent.Extend -> extend()
            PaymentExpiryIntent.Restart -> restart()
            PaymentExpiryIntent.Pay -> if (currentState.canPay) sendEffect(PaymentExpiryEffect.PaymentStarted)
        }
    }

    private fun extend() {
        if (!currentState.canExtend) return
        // Instant + Duration: typed arithmetic, no "is this millis or seconds?" bugs.
        countdown = ExpiryCountdown(clock, countdown.expiresAt + EXTENSION)
        window += EXTENSION
        setState { copy(extensionsLeft = extensionsLeft - 1) }
        render()
    }

    private fun restart() {
        window = HOLD_WINDOW
        countdown = ExpiryCountdown.startingNow(clock, window)
        setState { PaymentExpiryState() }
        startTicking()
    }

    private fun startTicking() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (true) {
                render()
                if (countdown.isExpired()) {
                    sendEffect(PaymentExpiryEffect.HoldExpired)
                    break
                }
                // Wake up on the next whole second boundary so the label never skips a number.
                val untilNextSecond = countdown.remaining().let { left ->
                    val sub = left - left.inWholeSeconds.seconds
                    if (sub == Duration.ZERO) 1.seconds else sub
                }
                delay(untilNextSecond)
            }
        }
    }

    // The label and progress are always derived from the clock, never from counting ticks,
    // so a delayed or skipped tick (process in background, slow device) cannot drift the timer.
    private fun render() = setState {
        copy(
            label = countdown.remaining().toCountdownLabel(),
            fractionLeft = countdown.fractionLeft(window),
            isExpired = countdown.isExpired()
        )
    }

    companion object {
        val HOLD_WINDOW: Duration = 2.minutes
        val EXTENSION: Duration = 30.seconds
        const val MAX_EXTENSIONS = 2
    }
}
