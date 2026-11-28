package com.example.starter.feature.splitbill

import com.example.starter.core.mvi.MviState
import com.example.starter.core.mvi.MviViewModel
import com.example.starter.core.mvi.UiEffect
import com.example.starter.core.mvi.UiIntent
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

data class ShareRow(val name: String, val amountMinor: Long)

data class SplitBillState(
    val totalInput: String = "",
    val nameInput: String = "",
    val rows: List<ShareRow> = emptyList(),
    val totalMinor: Long = 0L,
    val error: SplitBillError? = null
) : MviState {
    val canAdd: Boolean get() = nameInput.isNotBlank()
    val sumOfShares: Long get() = rows.sumOf { it.amountMinor }
}

enum class SplitBillError { InvalidAmount, DuplicateName }

sealed interface SplitBillIntent : UiIntent {
    data class TotalChanged(val text: String) : SplitBillIntent
    data class NameChanged(val text: String) : SplitBillIntent
    data object AddParticipant : SplitBillIntent
    data class RemoveParticipant(val name: String) : SplitBillIntent
    data object Share : SplitBillIntent
}

sealed interface SplitBillEffect : UiEffect {
    data class ShareSummary(val lines: List<String>) : SplitBillEffect
}

/**
 * The ViewModel never touches a `_state` field: the base [MviViewModel] now declares
 * `val state: StateFlow<S> field = MutableStateFlow(...)` (explicit backing field).
 */
@HiltViewModel
class SplitBillViewModel @Inject constructor() : MviViewModel<SplitBillIntent, SplitBillState, SplitBillEffect>(SplitBillState()) {

    private val ledger: SplitLedger = ExplicitFieldLedger()

    override fun handleIntent(intent: SplitBillIntent) {
        when (intent) {
            is SplitBillIntent.TotalChanged -> onTotalChanged(intent.text)
            is SplitBillIntent.NameChanged -> setState { copy(nameInput = intent.text, error = null) }
            SplitBillIntent.AddParticipant -> addParticipant()
            is SplitBillIntent.RemoveParticipant -> {
                ledger.remove(intent.name)
                publish()
            }
            SplitBillIntent.Share -> sendEffect(
                SplitBillEffect.ShareSummary(currentState.rows.map { "${it.name}: ${formatMinor(it.amountMinor)}" })
            )
        }
    }

    private fun onTotalChanged(text: String) {
        val minor = parseMinor(text)
        if (minor == null) {
            setState { copy(totalInput = text, error = SplitBillError.InvalidAmount) }
            return
        }
        ledger.setTotal(minor)
        setState { copy(totalInput = text, totalMinor = minor, error = null) }
        publish()
    }

    private fun addParticipant() {
        if (!currentState.canAdd) return
        if (ledger.add(currentState.nameInput)) {
            setState { copy(nameInput = "", error = null) }
            publish()
        } else {
            setState { copy(error = SplitBillError.DuplicateName) }
        }
    }

    private fun publish() {
        // Copy out of the ledger: state must be immutable, the ledger's view is live.
        val rows = ledger.shares.map { (name, amount) -> ShareRow(name, amount) }
        setState { copy(rows = rows) }
    }

    companion object {
        private const val MINOR_PER_MAJOR = 100

        /** "123.45" -> 12345. Rejects negatives and more than two decimals. */
        fun parseMinor(text: String): Long? {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return 0L
            val decimal = trimmed.toBigDecimalOrNull() ?: return null
            if (decimal.signum() < 0 || decimal.scale() > 2) return null
            return decimal.movePointRight(2).toLong()
        }

        fun formatMinor(minor: Long): String = "%d.%02d".format(minor / MINOR_PER_MAJOR, minor % MINOR_PER_MAJOR)
    }
}
