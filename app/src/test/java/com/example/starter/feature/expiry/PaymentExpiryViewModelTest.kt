package com.example.starter.feature.expiry

import app.cash.turbine.test
import com.example.starter.testutil.MainDispatcherRule
import com.example.starter.testutil.SchedulerClock
import com.google.common.truth.Truth.assertThat
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PaymentExpiryViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule(StandardTestDispatcher())

    private fun schedulerClock() = SchedulerClock(mainRule.dispatcher.scheduler)

    @Test
    fun `counts down using virtual time`() = runTest(mainRule.dispatcher) {
        val viewModel = PaymentExpiryViewModel(schedulerClock())
        runCurrent()
        assertThat(viewModel.state.value.label).isEqualTo("2:00")

        advanceTimeBy(30.seconds)
        runCurrent()

        assertThat(viewModel.state.value.label).isEqualTo("1:30")
        assertThat(viewModel.state.value.fractionLeft).isWithin(0.001f).of(0.75f)
        assertThat(viewModel.state.value.canPay).isTrue()
    }

    @Test
    fun `expires after the hold window and emits one effect`() = runTest(mainRule.dispatcher) {
        val viewModel = PaymentExpiryViewModel(schedulerClock())
        viewModel.effects.test {
            advanceTimeBy(2.minutes)
            runCurrent()

            assertThat(awaitItem()).isEqualTo(PaymentExpiryEffect.HoldExpired)
            assertThat(viewModel.state.value.isExpired).isTrue()
            assertThat(viewModel.state.value.canPay).isFalse()
            assertThat(viewModel.state.value.label).isEqualTo("0:00")
        }
    }

    @Test
    fun `extend moves the deadline and is capped`() = runTest(mainRule.dispatcher) {
        val viewModel = PaymentExpiryViewModel(schedulerClock())
        runCurrent()

        repeat(3) { viewModel.onIntent(PaymentExpiryIntent.Extend) }

        assertThat(viewModel.state.value.label).isEqualTo("3:00") // 2:00 + 2 x 30s, third extend ignored
        assertThat(viewModel.state.value.extensionsLeft).isEqualTo(0)
        assertThat(viewModel.state.value.canExtend).isFalse()
    }

    @Test
    fun `pay is ignored after expiry and restart starts a fresh hold`() = runTest(mainRule.dispatcher) {
        val viewModel = PaymentExpiryViewModel(schedulerClock())
        viewModel.effects.test {
            advanceTimeBy(2.minutes + 1.seconds)
            runCurrent()
            assertThat(awaitItem()).isEqualTo(PaymentExpiryEffect.HoldExpired)

            viewModel.onIntent(PaymentExpiryIntent.Pay)
            runCurrent()
            expectNoEvents()

            viewModel.onIntent(PaymentExpiryIntent.Restart)
            runCurrent()
            assertThat(viewModel.state.value.label).isEqualTo("2:00")
            viewModel.onIntent(PaymentExpiryIntent.Pay)
            runCurrent()
            assertThat(awaitItem()).isEqualTo(PaymentExpiryEffect.PaymentStarted)
        }
    }
}
