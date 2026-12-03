package io.github.adheeshasur.monearo.feature.welcome

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.design.MonearoTheme
import io.github.adheeshasur.monearo.domain.money.CurrencySpec

/**
 * First-run privacy-first welcome and preferred currency selection screen.
 */
@Composable
fun WelcomeScreen(
    viewModel: WelcomeViewModel,
    onContinueToDashboard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.navigateToDashboard.collect {
            onContinueToDashboard()
        }
    }

    WelcomeScreenContent(
        uiState = uiState,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onCurrencySelected = viewModel::onCurrencySelected,
        onContinueClick = viewModel::completeOnboarding,
        modifier = modifier,
    )
}

@Composable
fun WelcomeScreenContent(
    uiState: WelcomeUiState,
    onSearchQueryChanged: (String) -> Unit,
    onCurrencySelected: (CurrencySpec) -> Unit,
    onContinueClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCurrencyPicker by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_shield_lock),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .padding(14.dp)
                    .size(28.dp),
            )
        }

        Text(
            text = stringResource(id = R.string.app_name),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )

        Text(
            text = stringResource(id = R.string.app_tagline),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            text = stringResource(id = R.string.welcome_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )

        Text(
            text = stringResource(id = R.string.welcome_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(4.dp))

        TrustHighlightCard(
            title = stringResource(id = R.string.trust_offline_title),
            body = stringResource(id = R.string.trust_offline_body),
        )
        TrustHighlightCard(
            title = stringResource(id = R.string.trust_accuracy_title),
            body = stringResource(id = R.string.trust_accuracy_body),
        )
        TrustHighlightCard(
            title = stringResource(id = R.string.trust_ownership_title),
            body = stringResource(id = R.string.trust_ownership_body),
        )

        CurrencySelectionCard(
            selectedCurrency = uiState.selectedCurrency,
            enabled = !uiState.isSaving,
            onOpenPicker = { showCurrencyPicker = true },
        )

        uiState.error?.let { error ->
            val errorText = when (error) {
                WelcomeError.INVALID_CURRENCY -> stringResource(id = R.string.onboarding_invalid_currency_error)
                WelcomeError.SAVE_FAILED -> stringResource(id = R.string.onboarding_save_error)
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                ),
            ) {
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f, fill = false))

        Button(
            onClick = onContinueClick,
            enabled = !uiState.isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(vertical = 6.dp),
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(id = R.string.onboarding_saving),
                        style = MaterialTheme.typography.labelLarge,
                    )
                } else {
                    Text(
                        text = stringResource(id = R.string.cta_get_started),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            searchQuery = uiState.searchQuery,
            currencies = uiState.filteredCurrencies,
            selectedCurrencyCode = uiState.selectedCurrency.code,
            onSearchQueryChanged = onSearchQueryChanged,
            onCurrencySelected = { currency ->
                onCurrencySelected(currency)
                showCurrencyPicker = false
            },
            onDismiss = {
                onSearchQueryChanged("")
                showCurrencyPicker = false
            },
        )
    }
}

@Composable
private fun CurrencySelectionCard(
    selectedCurrency: CurrencySpec,
    enabled: Boolean,
    onOpenPicker: () -> Unit,
) {
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onOpenPicker,
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(id = R.string.onboarding_currency_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onOpenPicker,
                    enabled = enabled,
                ) {
                    Text(text = stringResource(id = R.string.onboarding_currency_change))
                }
            }

            Text(
                text = "${selectedCurrency.code} — ${selectedCurrency.displayName}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text(
                text = formatFractionDigitsLabel(selectedCurrency.fractionDigits),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = stringResource(id = R.string.onboarding_currency_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CurrencyPickerDialog(
    searchQuery: String,
    currencies: List<CurrencySpec>,
    selectedCurrencyCode: String,
    onSearchQueryChanged: (String) -> Unit,
    onCurrencySelected: (CurrencySpec) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(id = R.string.onboarding_currency_picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChanged,
                    singleLine = true,
                    label = {
                        Text(text = stringResource(id = R.string.onboarding_currency_search_label))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                if (currencies.isEmpty()) {
                    Text(
                        text = stringResource(id = R.string.onboarding_currency_no_matches),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                    ) {
                        items(
                            items = currencies,
                            key = { it.code },
                        ) { spec ->
                            val isSelected = spec.code == selectedCurrencyCode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        role = Role.RadioButton,
                                        onClick = { onCurrencySelected(spec) },
                                    )
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${spec.code} — ${spec.displayName}",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = formatFractionDigitsLabel(spec.fractionDigits),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(text = stringResource(id = R.string.onboarding_currency_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun formatFractionDigitsLabel(fractionDigits: Int): String =
    if (fractionDigits == 0) {
        stringResource(id = R.string.onboarding_currency_zero_decimals)
    } else {
        stringResource(id = R.string.onboarding_currency_fraction_digits, fractionDigits)
    }

@Composable
private fun TrustHighlightCard(
    title: String,
    body: String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WelcomeScreenLightPreview() {
    val usd = CurrencySpec("USD", 2, "US Dollar")
    MonearoTheme(darkTheme = false) {
        Surface {
            WelcomeScreenContent(
                uiState = WelcomeUiState(
                    availableCurrencies = listOf(usd),
                    selectedCurrency = usd,
                ),
                onSearchQueryChanged = {},
                onCurrencySelected = {},
                onContinueClick = {},
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WelcomeScreenDarkPreview() {
    val lkr = CurrencySpec("LKR", 2, "Sri Lankan Rupee")
    MonearoTheme(darkTheme = true) {
        Surface {
            WelcomeScreenContent(
                uiState = WelcomeUiState(
                    availableCurrencies = listOf(lkr),
                    selectedCurrency = lkr,
                ),
                onSearchQueryChanged = {},
                onCurrencySelected = {},
                onContinueClick = {},
            )
        }
    }
}
