package com.example.starter.feature.remittance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.starter.R

@Composable
fun RemittanceRoute(viewModel: RemittanceViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    RemittanceScreen(state = state, onIntent = viewModel::onIntent)
}

@Composable
fun RemittanceScreen(state: RemittanceState, onIntent: (RemittanceIntent) -> Unit) {
    Scaffold { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.remit_title), style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = state.amountInput,
                onValueChange = { onIntent(RemittanceIntent.AmountChanged(it)) },
                label = { Text(stringResource(R.string.remit_amount_label)) },
                isError = state.invalidAmount,
                supportingText = if (state.invalidAmount) {
                    { Text(stringResource(R.string.remit_error_amount)) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.payoutOptions.forEach { currency ->
                    FilterChip(
                        selected = currency == state.payout,
                        onClick = { onIntent(RemittanceIntent.PayoutChanged(currency)) },
                        label = { Text(currency.name) }
                    )
                }
            }
            QuoteCard(state.result)
        }
    }
}

@Composable
private fun QuoteCard(result: QuoteResult?) {
    val text = when (result) {
        null -> return

        is QuoteResult.Ok -> stringResource(
            R.string.remit_quote,
            result.quote.fee.format(),
            result.quote.rate.toPlainString(),
            result.quote.receive.format()
        )

        is QuoteResult.BelowMinimum -> stringResource(R.string.remit_below_minimum, result.minimum.format())

        is QuoteResult.Unsupported -> stringResource(R.string.remit_unsupported, result.from.name, result.to.name)
    }
    Card(Modifier.fillMaxWidth()) {
        Text(text, modifier = Modifier.padding(16.dp))
    }
}
