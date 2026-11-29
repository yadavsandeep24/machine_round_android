package com.example.starter.feature.remittance

import com.example.starter.core.mvi.MviState
import com.example.starter.core.mvi.MviViewModel
import com.example.starter.core.mvi.UiEffect
import com.example.starter.core.mvi.UiIntent
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

data class RemittanceState(
    val amountInput: String = "",
    val payout: Currency = Currency.USD,
    val result: QuoteResult? = null,
    val invalidAmount: Boolean = false
) : MviState {
    val payoutOptions: List<Currency> get() = listOf(Currency.USD, Currency.EUR, Currency.GBP, Currency.AED)
}

sealed interface RemittanceIntent : UiIntent {
    data class AmountChanged(val text: String) : RemittanceIntent
    data class PayoutChanged(val currency: Currency) : RemittanceIntent
}

sealed interface RemittanceEffect : UiEffect

/**
 * The ViewModel owns the dependencies (injected by Hilt) and brings them into scope ONCE
 * with `with(rates) { with(audit) { ... } }`. Everything below that line receives them as
 * context parameters: no drilling, and the domain code stays free of DI annotations.
 */
@HiltViewModel
class RemittanceViewModel @Inject constructor(private val rates: FxRates, private val audit: AuditLog) :
    MviViewModel<RemittanceIntent, RemittanceState, RemittanceEffect>(RemittanceState()) {

    override fun handleIntent(intent: RemittanceIntent) {
        when (intent) {
            is RemittanceIntent.AmountChanged -> setState { copy(amountInput = intent.text) }
            is RemittanceIntent.PayoutChanged -> setState { copy(payout = intent.currency) }
        }
        requote()
    }

    private fun requote() {
        val state = currentState
        if (state.amountInput.isBlank()) {
            setState { copy(result = null, invalidAmount = false) }
            return
        }
        val send = Money.parse(state.amountInput, Currency.INR)
        if (send == null) {
            setState { copy(result = null, invalidAmount = true) }
            return
        }
        val result = with(rates) { with(audit) { quoteTransfer(send, state.payout) } }
        setState { copy(result = result, invalidAmount = false) }
    }
}
