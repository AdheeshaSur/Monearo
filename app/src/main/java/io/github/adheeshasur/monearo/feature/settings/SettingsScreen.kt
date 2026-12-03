package io.github.adheeshasur.monearo.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.design.CurrencyPickerDialog
import io.github.adheeshasur.monearo.core.design.MonearoTheme
import io.github.adheeshasur.monearo.core.design.formatCurrencyFractionDigitsLabel
import io.github.adheeshasur.monearo.domain.model.ThemePreference
import io.github.adheeshasur.monearo.domain.money.CurrencySpec

/**
 * Settings screen hosting General Preferences (Preferred Currency, Appearance),
 * Category Management navigation, and local Data & Privacy information.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onManageCategories: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SettingsContent(
        uiState = uiState,
        onOpenCurrencyPicker = viewModel::openCurrencyPicker,
        onDismissCurrencyPicker = viewModel::dismissCurrencyPicker,
        onCurrencySearchQueryChanged = viewModel::onCurrencySearchQueryChanged,
        onCurrencySelected = viewModel::selectCurrency,
        onThemeSelected = viewModel::selectTheme,
        onManageCategories = onManageCategories,
        onDismissFeedback = viewModel::dismissFeedback,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@Composable
fun SettingsContent(
    uiState: SettingsUiState,
    onOpenCurrencyPicker: () -> Unit,
    onDismissCurrencyPicker: () -> Unit,
    onCurrencySearchQueryChanged: (String) -> Unit,
    onCurrencySelected: (CurrencySpec) -> Unit,
    onThemeSelected: (ThemePreference) -> Unit,
    onManageCategories: () -> Unit,
    onDismissFeedback: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dataState = uiState.contentState as? SettingsContentState.Data

    if (uiState.isCurrencyPickerVisible && dataState != null) {
        CurrencyPickerDialog(
            searchQuery = uiState.currencySearchQuery,
            currencies = uiState.filteredCurrencies,
            selectedCurrencyCode = dataState.selectedCurrency.code,
            onSearchQueryChanged = onCurrencySearchQueryChanged,
            onCurrencySelected = onCurrencySelected,
            onDismiss = onDismissCurrencyPicker,
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val feedback = uiState.feedback
            if (feedback != null) {
                SettingsFeedbackBanner(
                    feedback = feedback,
                    onDismiss = onDismissFeedback,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SettingsSectionHeading(
                text = stringResource(id = R.string.settings_section_general),
            )

            when (val content = uiState.contentState) {
                SettingsContentState.Loading -> {
                    val loadingLabel = stringResource(id = R.string.settings_loading_preferences)
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .size(22.dp)
                                    .semantics { contentDescription = loadingLabel },
                                strokeWidth = 2.5.dp,
                            )
                            Text(
                                text = loadingLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                SettingsContentState.Error -> {
                    SettingsErrorCard(
                        onRetry = onRetry,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                is SettingsContentState.Data -> {
                    PreferredCurrencyCard(
                        selectedCurrency = content.selectedCurrency,
                        enabled = !uiState.isSaving,
                        onClick = onOpenCurrencyPicker,
                    )

                    AppearancePreferenceCard(
                        selectedTheme = content.themePreference,
                        enabled = !uiState.isSaving,
                        onThemeSelected = onThemeSelected,
                    )
                }
            }

            SettingsSectionHeading(
                text = stringResource(id = R.string.settings_section_categories),
                modifier = Modifier.padding(top = 4.dp),
            )

            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clickable(
                        role = Role.Button,
                        onClick = onManageCategories,
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = stringResource(id = R.string.settings_manage_categories_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(id = R.string.settings_manage_categories_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        painter = painterResource(id = R.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SettingsSectionHeading(
                text = stringResource(id = R.string.settings_section_data_privacy),
                modifier = Modifier.padding(top = 4.dp),
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_shield_lock),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(id = R.string.settings_privacy_card_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = stringResource(id = R.string.settings_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeading(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun PreferredCurrencyCard(
    selectedCurrency: CurrencySpec,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(id = R.string.settings_preferred_currency_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(id = R.string.onboarding_currency_change),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = stringResource(
                    id = R.string.settings_preferred_currency_summary,
                    selectedCurrency.code,
                    selectedCurrency.displayName,
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = formatCurrencyFractionDigitsLabel(selectedCurrency.fractionDigits),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(id = R.string.settings_preferred_currency_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AppearancePreferenceCard(
    selectedTheme: ThemePreference,
    enabled: Boolean,
    onThemeSelected: (ThemePreference) -> Unit,
) {
    val options = ThemePreference.entries
    val hintText = when (selectedTheme) {
        ThemePreference.SYSTEM -> stringResource(id = R.string.settings_theme_system_hint)
        ThemePreference.LIGHT -> stringResource(id = R.string.settings_theme_light_hint)
        ThemePreference.DARK -> stringResource(id = R.string.settings_theme_dark_hint)
    }

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(id = R.string.settings_theme_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = selectedTheme == option,
                        onClick = { onThemeSelected(option) },
                        enabled = enabled,
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = options.size,
                        ),
                        label = {
                            Text(text = themeLabel(option))
                        },
                    )
                }
            }

            Text(
                text = hintText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsFeedbackBanner(
    feedback: SettingsFeedback,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = when (feedback) {
        is SettingsFeedback.CurrencyUpdated -> stringResource(
            id = R.string.settings_feedback_currency_updated,
            feedback.currencyCode,
            feedback.currencyDisplayName,
        )
        is SettingsFeedback.ThemeUpdated -> stringResource(
            id = R.string.settings_feedback_theme_updated,
            themeLabel(feedback.themePreference),
        )
        SettingsFeedback.CurrencySaveFailed ->
            stringResource(id = R.string.settings_feedback_currency_save_error)
        SettingsFeedback.ThemeSaveFailed ->
            stringResource(id = R.string.settings_feedback_theme_save_error)
    }

    val containerColor = if (feedback.isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = if (feedback.isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_close),
                    contentDescription = stringResource(id = R.string.categories_feedback_dismiss),
                    tint = contentColor,
                )
            }
        }
    }
}

@Composable
private fun SettingsErrorCard(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(id = R.string.settings_error_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = stringResource(id = R.string.settings_error_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Button(onClick = onRetry) {
                Text(text = stringResource(id = R.string.cta_retry))
            }
        }
    }
}

@Composable
private fun themeLabel(themePreference: ThemePreference): String = when (themePreference) {
    ThemePreference.SYSTEM -> stringResource(id = R.string.settings_theme_system)
    ThemePreference.LIGHT -> stringResource(id = R.string.settings_theme_light)
    ThemePreference.DARK -> stringResource(id = R.string.settings_theme_dark)
}

@Preview(showBackground = true)
@Composable
private fun SettingsContentPreview() {
    val usd = CurrencySpec("USD", 2, "US Dollar")
    MonearoTheme {
        SettingsContent(
            uiState = SettingsUiState(
                contentState = SettingsContentState.Data(
                    selectedCurrency = usd,
                    themePreference = ThemePreference.SYSTEM,
                ),
                availableCurrencies = listOf(usd),
            ),
            onOpenCurrencyPicker = {},
            onDismissCurrencyPicker = {},
            onCurrencySearchQueryChanged = {},
            onCurrencySelected = {},
            onThemeSelected = {},
            onManageCategories = {},
            onDismissFeedback = {},
            onRetry = {},
        )
    }
}
