package com.example.starter.feature.expiry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.starter.R

@Composable
fun PaymentExpiryRoute(viewModel: PaymentExpiryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            val message = when (effect) {
                PaymentExpiryEffect.PaymentStarted -> R.string.expiry_payment_started
                PaymentExpiryEffect.HoldExpired -> R.string.expiry_hold_expired
            }
            snackbar.showSnackbar(context.getString(message))
        }
    }
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        PaymentExpiryScreen(state = state, onIntent = viewModel::onIntent, modifier = Modifier.padding(padding))
    }
}

@Composable
fun PaymentExpiryScreen(state: PaymentExpiryState, onIntent: (PaymentExpiryIntent) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(stringResource(R.string.expiry_title), style = MaterialTheme.typography.titleMedium)
        val timeLeft = stringResource(R.string.expiry_time_left, state.label)
        Text(
            text = if (state.isExpired) stringResource(R.string.expiry_expired) else state.label,
            style = MaterialTheme.typography.displayMedium,
            modifier = Modifier.semantics { contentDescription = timeLeft }
        )
        LinearProgressIndicator(progress = { state.fractionLeft }, modifier = Modifier.fillMaxWidth())
        Button(onClick = { onIntent(PaymentExpiryIntent.Pay) }, enabled = state.canPay, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.expiry_pay))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { onIntent(PaymentExpiryIntent.Extend) }, enabled = state.canExtend) {
                Text(stringResource(R.string.expiry_extend, state.extensionsLeft))
            }
            OutlinedButton(onClick = { onIntent(PaymentExpiryIntent.Restart) }) {
                Text(stringResource(R.string.expiry_restart))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PaymentExpiryScreenPreview() {
    PaymentExpiryScreen(state = PaymentExpiryState(label = "1:42", fractionLeft = 0.85f), onIntent = {})
}
