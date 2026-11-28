package com.example.starter.feature.splitbill

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.starter.R

@Composable
fun SplitBillRoute(viewModel: SplitBillViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SplitBillEffect.ShareSummary -> {
                    val send = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, effect.lines.joinToString("\n"))
                    context.startActivity(Intent.createChooser(send, null))
                }
            }
        }
    }
    SplitBillScreen(state = state, onIntent = viewModel::onIntent)
}

@Composable
fun SplitBillScreen(state: SplitBillState, onIntent: (SplitBillIntent) -> Unit) {
    Scaffold { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.split_title), style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = state.totalInput,
                onValueChange = { onIntent(SplitBillIntent.TotalChanged(it)) },
                label = { Text(stringResource(R.string.split_total_label)) },
                isError = state.error == SplitBillError.InvalidAmount,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.nameInput,
                    onValueChange = { onIntent(SplitBillIntent.NameChanged(it)) },
                    label = { Text(stringResource(R.string.split_name_label)) },
                    isError = state.error == SplitBillError.DuplicateName,
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { onIntent(SplitBillIntent.AddParticipant) }, enabled = state.canAdd) {
                    Text(stringResource(R.string.split_add))
                }
            }
            state.error?.let { error ->
                val message = when (error) {
                    SplitBillError.InvalidAmount -> R.string.split_error_amount
                    SplitBillError.DuplicateName -> R.string.split_error_duplicate
                }
                Text(stringResource(message), color = MaterialTheme.colorScheme.error)
            }
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(state.rows, key = { it.name }) { row ->
                    ListItem(
                        headlineContent = { Text(row.name) },
                        supportingContent = { Text(SplitBillViewModel.formatMinor(row.amountMinor)) },
                        trailingContent = {
                            IconButton(onClick = { onIntent(SplitBillIntent.RemoveParticipant(row.name)) }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.split_remove))
                            }
                        }
                    )
                }
            }
            Button(
                onClick = { onIntent(SplitBillIntent.Share) },
                enabled = state.rows.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.split_share))
            }
        }
    }
}
