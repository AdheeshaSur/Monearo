package io.github.adheeshasur.monearo.feature.transactions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.design.CurrencyPickerDialog
import io.github.adheeshasur.monearo.core.design.MonearoTheme
import io.github.adheeshasur.monearo.core.design.formatCurrencyFractionDigitsLabel
import io.github.adheeshasur.monearo.core.formatting.DateFormatter
import io.github.adheeshasur.monearo.core.time.DatePickerUtcConverter
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.CurrencySpec
import java.time.LocalDate

@Composable
fun TransactionEditorScreen(
    viewModel: TransactionEditorViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                TransactionEditorEvent.Saved,
                TransactionEditorEvent.Deleted,
                -> onNavigateBack()
            }
        }
    }

    TransactionEditorContent(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onTypeSelected = viewModel::onTypeSelected,
        onAmountChanged = viewModel::onAmountChanged,
        onCurrencySearchQueryChanged = viewModel::onCurrencySearchQueryChanged,
        onCurrencySelected = viewModel::onCurrencySelected,
        onCategorySelected = viewModel::onCategorySelected,
        onDateSelected = viewModel::onDateSelected,
        onNoteChanged = viewModel::onNoteChanged,
        onSaveClick = viewModel::save,
        onDeleteClick = viewModel::requestDelete,
        onDismissDeleteDialog = viewModel::dismissDeleteConfirmation,
        onConfirmDelete = viewModel::confirmDelete,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorContent(
    uiState: TransactionEditorUiState,
    onNavigateBack: () -> Unit,
    onTypeSelected: (TransactionType) -> Unit,
    onAmountChanged: (String) -> Unit,
    onCurrencySearchQueryChanged: (String) -> Unit,
    onCurrencySelected: (CurrencySpec) -> Unit,
    onCategorySelected: (Long) -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    onNoteChanged: (String) -> Unit,
    onSaveClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onDismissDeleteDialog: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCurrencyPicker by rememberSaveable { mutableStateOf(false) }
    var showCategoryPicker by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            windowInsets = WindowInsets(0),
            title = {
                Text(
                    text = stringResource(
                        id = if (uiState.isEditMode) {
                            R.string.transaction_editor_edit_title
                        } else {
                            R.string.transaction_editor_add_title
                        },
                    ),
                )
            },
            navigationIcon = {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_arrow_back),
                        contentDescription = stringResource(id = R.string.nav_back),
                    )
                }
            },
            actions = {
                if (uiState.isEditMode && !uiState.isLoading && !uiState.isMissingTransaction) {
                    IconButton(
                        onClick = onDeleteClick,
                        enabled = !uiState.isBusy,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_delete),
                            contentDescription = stringResource(id = R.string.transaction_delete_cd),
                        )
                    }
                }
            },
        )

        when {
            uiState.isLoading -> {
                val loadingDesc = stringResource(id = R.string.transaction_editor_loading)
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.semantics { contentDescription = loadingDesc },
                    )
                }
            }

            uiState.isMissingTransaction -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(id = R.string.transaction_missing_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(id = R.string.transaction_missing_body),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Button(
                        onClick = onNavigateBack,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = stringResource(id = R.string.transaction_missing_back))
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = stringResource(id = R.string.transaction_type_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    val types = TransactionType.entries
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        types.forEachIndexed { index, type ->
                            val label = when (type) {
                                TransactionType.EXPENSE -> stringResource(id = R.string.transaction_type_expense)
                                TransactionType.INCOME -> stringResource(id = R.string.transaction_type_income)
                            }
                            SegmentedButton(
                                selected = uiState.type == type,
                                onClick = { onTypeSelected(type) },
                                enabled = !uiState.isBusy,
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = types.size,
                                ),
                            ) {
                                Text(text = label)
                            }
                        }
                    }

                    SelectorFieldCard(
                        label = stringResource(id = R.string.transaction_currency_label),
                        value = "${uiState.selectedCurrency.code} — ${uiState.selectedCurrency.displayName}",
                        supportingText = formatCurrencyFractionDigitsLabel(uiState.selectedCurrency.fractionDigits),
                        enabled = !uiState.isBusy,
                        isError = false,
                        onClick = { showCurrencyPicker = true },
                    )

                    val amountErrorText = uiState.amountError?.let { error ->
                        when (error) {
                            TransactionAmountError.Empty ->
                                stringResource(id = R.string.transaction_error_amount_empty)
                            TransactionAmountError.InvalidFormat ->
                                stringResource(id = R.string.transaction_error_amount_format)
                            TransactionAmountError.NonPositive ->
                                stringResource(id = R.string.transaction_error_amount_non_positive)
                            is TransactionAmountError.ExcessPrecision ->
                                if (error.allowedScale == 0) {
                                    stringResource(
                                        id = R.string.transaction_error_amount_zero_decimals,
                                        error.actualScale,
                                    )
                                } else {
                                    stringResource(
                                        id = R.string.transaction_error_amount_precision,
                                        error.allowedScale,
                                        error.actualScale,
                                    )
                                }
                            TransactionAmountError.Overflow ->
                                stringResource(id = R.string.transaction_error_amount_overflow)
                        }
                    }

                    OutlinedTextField(
                        value = uiState.amountInput,
                        onValueChange = onAmountChanged,
                        enabled = !uiState.isBusy,
                        singleLine = true,
                        label = { Text(text = stringResource(id = R.string.transaction_amount_label)) },
                        prefix = { Text(text = "${uiState.selectedCurrency.code} ") },
                        isError = amountErrorText != null,
                        supportingText = amountErrorText?.let { msg ->
                            { Text(text = msg) }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    val categoryErrorText = uiState.categoryError?.let { error ->
                        when (error) {
                            TransactionCategoryError.REQUIRED ->
                                stringResource(id = R.string.transaction_error_category_required)
                            TransactionCategoryError.INVALID_FOR_TYPE ->
                                stringResource(id = R.string.transaction_error_category_type)
                        }
                    }
                    val selectedCategoryLabel = uiState.selectedCategory?.let { cat ->
                        if (cat.isArchived) {
                            "${cat.name} (${stringResource(id = R.string.transaction_category_archived_badge)})"
                        } else {
                            cat.name
                        }
                    } ?: stringResource(id = R.string.transaction_category_placeholder)

                    SelectorFieldCard(
                        label = stringResource(id = R.string.transaction_category_label),
                        value = selectedCategoryLabel,
                        supportingText = categoryErrorText,
                        enabled = !uiState.isBusy,
                        isError = categoryErrorText != null,
                        onClick = { showCategoryPicker = true },
                    )

                    val dateErrorText = uiState.dateError?.let { error ->
                        when (error) {
                            TransactionDateError.FUTURE_DATE ->
                                stringResource(id = R.string.transaction_error_future_date)
                        }
                    }

                    SelectorFieldCard(
                        label = stringResource(id = R.string.transaction_date_label),
                        value = DateFormatter.formatMedium(uiState.selectedDate),
                        supportingText = dateErrorText,
                        enabled = !uiState.isBusy,
                        isError = dateErrorText != null,
                        onClick = { showDatePicker = true },
                    )

                    OutlinedTextField(
                        value = uiState.note,
                        onValueChange = onNoteChanged,
                        enabled = !uiState.isBusy,
                        maxLines = 3,
                        label = { Text(text = stringResource(id = R.string.transaction_note_label)) },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    uiState.submitError?.let { error ->
                        val errorText = when (error) {
                            TransactionSubmitError.VALIDATION_FAILED ->
                                stringResource(id = R.string.transaction_error_submit_validation)
                            TransactionSubmitError.SAVE_FAILED ->
                                stringResource(id = R.string.transaction_error_submit_save)
                            TransactionSubmitError.DELETE_FAILED ->
                                stringResource(id = R.string.transaction_error_submit_delete)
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

                    Button(
                        onClick = onSaveClick,
                        enabled = !uiState.isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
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
                            } else if (uiState.isDeleting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(id = R.string.transaction_deleting),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            } else {
                                Text(
                                    text = stringResource(
                                        id = if (uiState.isEditMode) {
                                            R.string.transaction_save_changes
                                        } else {
                                            R.string.transaction_save
                                        },
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            searchQuery = uiState.currencySearchQuery,
            currencies = uiState.filteredCurrencies,
            selectedCurrencyCode = uiState.selectedCurrency.code,
            onSearchQueryChanged = onCurrencySearchQueryChanged,
            onCurrencySelected = { currency ->
                onCurrencySelected(currency)
                showCurrencyPicker = false
            },
            onDismiss = {
                onCurrencySearchQueryChanged("")
                showCurrencyPicker = false
            },
        )
    }

    if (showCategoryPicker) {
        CategoryPickerDialog(
            categories = uiState.availableCategories,
            selectedCategoryId = uiState.selectedCategoryId,
            onCategorySelected = { categoryId ->
                onCategorySelected(categoryId)
                showCategoryPicker = false
            },
            onDismiss = { showCategoryPicker = false },
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DatePickerUtcConverter.toUtcEpochMillis(uiState.selectedDate),
            yearRange = 1970..uiState.maxAllowedDate.year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    !DatePickerUtcConverter.toLocalDate(utcTimeMillis).isAfter(uiState.maxAllowedDate)

                override fun isSelectableYear(year: Int): Boolean =
                    year <= uiState.maxAllowedDate.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onDateSelected(DatePickerUtcConverter.toLocalDate(millis))
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(text = stringResource(id = R.string.transaction_date_picker_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(text = stringResource(id = R.string.transaction_date_picker_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (uiState.showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = onDismissDeleteDialog,
            title = {
                Text(text = stringResource(id = R.string.transaction_delete_dialog_title))
            },
            text = {
                Text(text = stringResource(id = R.string.transaction_delete_dialog_body))
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(text = stringResource(id = R.string.transaction_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDeleteDialog) {
                    Text(text = stringResource(id = R.string.transaction_delete_cancel))
                }
            },
        )
    }
}

@Composable
private fun SelectorFieldCard(
    label: String,
    value: String,
    supportingText: String?,
    enabled: Boolean,
    isError: Boolean,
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
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
                Text(
                    text = stringResource(id = R.string.onboarding_currency_change),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (supportingText != null) {
                Text(
                    text = supportingText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun CategoryPickerDialog(
    categories: List<Category>,
    selectedCategoryId: Long?,
    onCategorySelected: (Long) -> Unit,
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
                    text = stringResource(id = R.string.transaction_category_picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )

                if (categories.isEmpty()) {
                    Text(
                        text = stringResource(id = R.string.transaction_category_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                    ) {
                        items(
                            items = categories,
                            key = { it.id },
                        ) { category ->
                            val isSelected = category.id == selectedCategoryId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        role = Role.RadioButton,
                                        onClick = { onCategorySelected(category.id) },
                                    )
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                if (category.isArchived) {
                                    Text(
                                        text = stringResource(id = R.string.transaction_category_archived_badge),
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

@Preview(showBackground = true)
@Composable
private fun TransactionEditorLightPreview() {
    val usd = CurrencySpec("USD", 2, "US Dollar")
    MonearoTheme(darkTheme = false) {
        Surface {
            TransactionEditorContent(
                uiState = TransactionEditorUiState(
                    isLoading = false,
                    availableCurrencies = listOf(usd),
                    selectedCurrency = usd,
                    selectedDate = LocalDate.of(2026, 12, 3),
                    maxAllowedDate = LocalDate.of(2026, 12, 3),
                ),
                onNavigateBack = {},
                onTypeSelected = {},
                onAmountChanged = {},
                onCurrencySearchQueryChanged = {},
                onCurrencySelected = {},
                onCategorySelected = {},
                onDateSelected = {},
                onNoteChanged = {},
                onSaveClick = {},
                onDeleteClick = {},
                onDismissDeleteDialog = {},
                onConfirmDelete = {},
            )
        }
    }
}
