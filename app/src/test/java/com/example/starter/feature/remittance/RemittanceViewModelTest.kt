package com.example.starter.feature.remittance

import com.example.starter.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

class RemittanceViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val audit = RecordingAuditLog()
    private val viewModel = RemittanceViewModel(StaticFxRates(), audit)

    @Test
    fun `typing an amount produces a quote for the selected currency`() {
        viewModel.onIntent(RemittanceIntent.AmountChanged("10,000"))

        val result = viewModel.state.value.result as QuoteResult.Ok
        assertThat(result.quote.receive).isEqualTo(Money(11_732, Currency.USD))
        assertThat(audit.events).hasSize(1)
    }

    @Test
    fun `changing the payout currency requotes`() {
        viewModel.onIntent(RemittanceIntent.AmountChanged("10,000"))
        viewModel.onIntent(RemittanceIntent.PayoutChanged(Currency.EUR))

        val result = viewModel.state.value.result as QuoteResult.Ok
        assertThat(result.quote.receive.currency).isEqualTo(Currency.EUR)
        assertThat(audit.events).hasSize(2)
    }

    @Test
    fun `invalid input shows an error and is not quoted or audited`() {
        viewModel.onIntent(RemittanceIntent.AmountChanged("12.345"))

        assertThat(viewModel.state.value.invalidAmount).isTrue()
        assertThat(viewModel.state.value.result).isNull()
        assertThat(audit.events).isEmpty()
    }

    @Test
    fun `clearing the amount clears the quote`() {
        viewModel.onIntent(RemittanceIntent.AmountChanged("5,000"))
        viewModel.onIntent(RemittanceIntent.AmountChanged(""))

        assertThat(viewModel.state.value.result).isNull()
        assertThat(viewModel.state.value.invalidAmount).isFalse()
    }
}
