package io.github.adheeshasur.monearo.feature.transactions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.design.MonearoEmptyStateScreen
import io.github.adheeshasur.monearo.core.design.MonearoTheme
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.CurrencySpec
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun TransactionsScreen(
    viewModel: TransactionsViewModel,
    onAddTransaction: () -> Unit,
    onEditTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    TransactionsContent(
        uiState = uiState,
        onAddTransaction = onAddTransaction,
        onEditTransaction = onEditTransaction,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onClearSearch = viewModel::clearSearch,
        onSelectType = viewModel::selectType,
        onSelectCategory = viewModel::selectCategory,
        onSelectCurrency = viewModel::selectCurrency,
        onSelectMonth = viewModel::selectMonth,
        onClearAllFilters = viewModel::clearAllFilters,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@Composable
fun TransactionsContent(
    uiState: TransactionsUiState,
    onAddTransaction: () -> Unit,
    onEditTransaction: (Long) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectType: (TransactionType?) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onSelectCurrency: (String?) -> Unit,
    onSelectMonth: (YearMonth?) -> Unit,
    onClearAllFilters: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var showCurrencyDialog by rememberSaveable { mutableStateOf(false) }
    var showMonthDialog by rememberSaveable { mutableStateOf(false) }

    if (showCategoryDialog) {
        CategoryFilterDialog(
            categories = uiState.availableCategories,
            selectedCategoryId = uiState.selectedCategoryId,
            onCategorySelected = { categoryId ->
                onSelectCategory(categoryId)
                showCategoryDialog = false
            },
            onDismiss = { showCategoryDialog = false },
        )
    }

    if (showCurrencyDialog) {
        CurrencyFilterDialog(
            currencies = uiState.usedCurrencies,
            selectedCurrencyCode = uiState.selectedCurrencyCode,
            onCurrencySelected = { currencyCode ->
                onSelectCurrency(currencyCode)
                showCurrencyDialog = false
            },
            onDismiss = { showCurrencyDialog = false },
        )
    }

    if (showMonthDialog) {
        MonthFilterDialog(
            initialMonth = uiState.selectedMonth ?: uiState.currentYearMonth,
            selectedMonth = uiState.selectedMonth,
            currentYearMonth = uiState.currentYearMonth,
            onMonthSelected = { month ->
                onSelectMonth(month)
                showMonthDialog = false
            },
            onDismiss = { showMonthDialog = false },
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddTransaction,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_add),
                        contentDescription = null,
                    )
                    Text(text = stringResource(id = R.string.cta_add_transaction))
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (uiState.showSearchAndFilters) {
                SearchAndFilterHeader(
                    uiState = uiState,
                    onSearchQueryChanged = onSearchQueryChanged,
                    onClearSearch = onClearSearch,
                    onSelectType = onSelectType,
                    onOpenCategoryDialog = { showCategoryDialog = true },
                    onOpenCurrencyDialog = { showCurrencyDialog = true },
                    onOpenMonthDialog = { showMonthDialog = true },
                    onResetFilters = onClearAllFilters,
                )
            }

            when (val content = uiState.contentState) {
                TransactionsContentState.Loading -> {
                    val loadingDescription = stringResource(id = R.string.transactions_loading)
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.semantics {
                                    contentDescription = loadingDescription
                                },
                            )
                            Text(
                                text = loadingDescription,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                TransactionsContentState.EmptyLedger -> {
                    MonearoEmptyStateScreen(
                        title = stringResource(id = R.string.transactions_empty_title),
                        body = stringResource(id = R.string.transactions_empty_body),
                        modifier = Modifier.padding(bottom = 80.dp),
                    )
                }

                TransactionsContentState.NoFilterMatches -> {
                    NoMatchesCard(
                        onClearAllFilters = onClearAllFilters,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }

                TransactionsContentState.Error -> {
                    ErrorStateCard(
                        onRetry = onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                    )
                }

                is TransactionsContentState.Data -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 96.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = content.items,
                            key = { it.id },
                        ) { item ->
                            TransactionHistoryRow(
                                item = item,
                                onClick = { onEditTransaction(item.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchAndFilterHeader(
    uiState: TransactionsUiState,
    onSearchQueryChanged: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectType: (TransactionType?) -> Unit,
    onOpenCategoryDialog: () -> Unit,
    onOpenCurrencyDialog: () -> Unit,
    onOpenMonthDialog: () -> Unit,
    onResetFilters: () -> Unit,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val locale = LocalLocale.current.platformLocale

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchQueryChanged,
            singleLine = true,
            label = {
                Text(text = stringResource(id = R.string.transactions_search_label))
            },
            placeholder = {
                Text(text = stringResource(id = R.string.transactions_search_hint))
            },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = onClearSearch) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close),
                            contentDescription = stringResource(id = R.string.transactions_clear_search),
                        )
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = { keyboardController?.hide() },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FilterChip(
                selected = uiState.selectedType == null,
                onClick = { onSelectType(null) },
                label = {
                    Text(text = stringResource(id = R.string.transactions_filter_type_all))
                },
            )
            FilterChip(
                selected = uiState.selectedType == TransactionType.EXPENSE,
                onClick = {
                    val next = if (uiState.selectedType == TransactionType.EXPENSE) {
                        null
                    } else {
                        TransactionType.EXPENSE
                    }
                    onSelectType(next)
                },
                label = {
                    Text(text = stringResource(id = R.string.transactions_filter_type_expense))
                },
            )
            FilterChip(
                selected = uiState.selectedType == TransactionType.INCOME,
                onClick = {
                    val next = if (uiState.selectedType == TransactionType.INCOME) {
                        null
                    } else {
                        TransactionType.INCOME
                    }
                    onSelectType(next)
                },
                label = {
                    Text(text = stringResource(id = R.string.transactions_filter_type_income))
                },
            )

            val selectedCategory = uiState.selectedCategory
            FilterChip(
                selected = selectedCategory != null,
                onClick = onOpenCategoryDialog,
                label = {
                    Text(
                        text = if (selectedCategory != null) {
                            stringResource(
                                id = R.string.transactions_filter_category_selected,
                                selectedCategory.name,
                            )
                        } else {
                            stringResource(id = R.string.transactions_filter_category)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )

            FilterChip(
                selected = uiState.selectedCurrencyCode != null,
                onClick = onOpenCurrencyDialog,
                label = {
                    Text(
                        text = uiState.selectedCurrencyCode
                            ?: stringResource(id = R.string.transactions_filter_currency),
                    )
                },
            )

            val selectedMonth = uiState.selectedMonth
            val monthLabel = remember(selectedMonth, locale) {
                selectedMonth?.let { formatYearMonthShort(it, locale) }
            }
            FilterChip(
                selected = selectedMonth != null,
                onClick = onOpenMonthDialog,
                label = {
                    Text(
                        text = monthLabel
                            ?: stringResource(id = R.string.transactions_filter_month),
                    )
                },
            )

            if (uiState.hasActiveFilters) {
                AssistChip(
                    onClick = onResetFilters,
                    label = {
                        Text(text = stringResource(id = R.string.transactions_reset_filters))
                    },
                )
            }
        }
    }
}

@Composable
private fun TransactionHistoryRow(
    item: TransactionListItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val editActionLabel = stringResource(id = R.string.transactions_edit_action_description)
    val typeLabel = when (item.type) {
        TransactionType.EXPENSE -> stringResource(id = R.string.transaction_type_expense)
        TransactionType.INCOME -> stringResource(id = R.string.transaction_type_income)
    }
    val amountColor = when (item.type) {
        TransactionType.INCOME -> MaterialTheme.colorScheme.primary
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
    }

    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(
                role = Role.Button,
                onClickLabel = editActionLabel,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = item.categoryName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.isCategoryArchived) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text(
                                text = stringResource(id = R.string.transaction_category_archived_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(
                        id = R.string.transactions_row_type_date,
                        typeLabel,
                        item.formattedDate,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (item.note != null) {
                    Text(
                        text = item.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.formattedAmount,
                    style = MaterialTheme.typography.titleMedium,
                    color = amountColor,
                )
                Text(
                    text = item.currencyCode,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun NoMatchesCard(
    onClearAllFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(id = R.string.transactions_no_matches_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(id = R.string.transactions_no_matches_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onClearAllFilters) {
                Text(text = stringResource(id = R.string.transactions_clear_all_filters))
            }
        }
    }
}

@Composable
private fun ErrorStateCard(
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
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(id = R.string.transactions_error_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = stringResource(id = R.string.transactions_error_body),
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
private fun CategoryFilterDialog(
    categories: List<Category>,
    selectedCategoryId: Long?,
    onCategorySelected: (Long?) -> Unit,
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
                    text = stringResource(id = R.string.transactions_filter_category_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    item(key = "all_categories") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    role = Role.RadioButton,
                                    onClick = { onCategorySelected(null) },
                                )
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selectedCategoryId == null,
                                onClick = null,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(id = R.string.transactions_filter_category_all),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                        HorizontalDivider()
                    }

                    if (categories.isEmpty()) {
                        item(key = "empty_categories") {
                            Text(
                                text = stringResource(id = R.string.transactions_filter_category_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                        }
                    } else {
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
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                if (category.isArchived) {
                                    Text(
                                        text = stringResource(id = R.string.transaction_category_archived_badge),
                                        style = MaterialTheme.typography.labelMedium,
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
                        Text(text = stringResource(id = R.string.cta_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrencyFilterDialog(
    currencies: List<CurrencySpec>,
    selectedCurrencyCode: String?,
    onCurrencySelected: (String?) -> Unit,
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
                    text = stringResource(id = R.string.transactions_filter_currency_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    item(key = "all_currencies") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    role = Role.RadioButton,
                                    onClick = { onCurrencySelected(null) },
                                )
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selectedCurrencyCode == null,
                                onClick = null,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(id = R.string.transactions_filter_currency_all),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                        HorizontalDivider()
                    }

                    if (currencies.isEmpty()) {
                        item(key = "empty_currencies") {
                            Text(
                                text = stringResource(id = R.string.transactions_filter_currency_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                        }
                    } else {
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
                                        onClick = { onCurrencySelected(spec.code) },
                                    )
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(
                                        id = R.string.transactions_currency_option_label,
                                        spec.code,
                                        spec.displayName,
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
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
                        Text(text = stringResource(id = R.string.cta_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthFilterDialog(
    initialMonth: YearMonth,
    selectedMonth: YearMonth?,
    currentYearMonth: YearMonth,
    onMonthSelected: (YearMonth?) -> Unit,
    onDismiss: () -> Unit,
) {
    var displayedYear by rememberSaveable(initialMonth) {
        mutableIntStateOf(initialMonth.year)
    }
    val locale = LocalLocale.current.platformLocale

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
                    text = stringResource(id = R.string.transactions_filter_month_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )

                val previousYearLabel = stringResource(id = R.string.transactions_filter_previous_year)
                val nextYearLabel = stringResource(id = R.string.transactions_filter_next_year)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { displayedYear -= 1 },
                        modifier = Modifier.semantics {
                            contentDescription = "$previousYearLabel (${displayedYear - 1})"
                        },
                    ) {
                        Text(text = "< ${displayedYear - 1}")
                    }
                    Text(
                        text = displayedYear.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(
                        onClick = { displayedYear += 1 },
                        enabled = displayedYear < currentYearMonth.year,
                        modifier = Modifier.semantics {
                            contentDescription = "$nextYearLabel (${displayedYear + 1})"
                        },
                    ) {
                        Text(text = "${displayedYear + 1} >")
                    }
                }

                val monthRows = remember { Month.entries.chunked(3) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    monthRows.forEach { rowMonths ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowMonths.forEach { month ->
                                val candidate = YearMonth.of(displayedYear, month)
                                val isSelected = candidate == selectedMonth
                                val label = month.getDisplayName(TextStyle.SHORT, locale)
                                if (isSelected) {
                                    FilledTonalButton(
                                        onClick = { onMonthSelected(candidate) },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                    ) {
                                        Text(text = label, maxLines = 1)
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { onMonthSelected(candidate) },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                    ) {
                                        Text(text = label, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(onClick = { onMonthSelected(null) }) {
                        Text(text = stringResource(id = R.string.transactions_filter_month_all))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onMonthSelected(currentYearMonth) }) {
                            Text(text = stringResource(id = R.string.transactions_filter_month_current))
                        }
                        TextButton(onClick = onDismiss) {
                            Text(text = stringResource(id = R.string.cta_close))
                        }
                    }
                }
            }
        }
    }
}

private fun formatYearMonthShort(
    yearMonth: YearMonth,
    locale: Locale,
): String {
    val monthName = yearMonth.month.getDisplayName(TextStyle.SHORT, locale)
    return "$monthName ${yearMonth.year}"
}

@Preview(showBackground = true)
@Composable
private fun TransactionsContentPreview() {
    MonearoTheme {
        TransactionsContent(
            uiState = TransactionsUiState(
                currentYearMonth = YearMonth.of(2026, 5),
                contentState = TransactionsContentState.Data(
                    items = listOf(
                        TransactionListItem(
                            id = 1L,
                            type = TransactionType.EXPENSE,
                            categoryName = "Groceries",
                            isCategoryArchived = false,
                            transactionDate = LocalDate.of(2026, 5, 14),
                            formattedDate = "May 14, 2026",
                            note = "Weekly market produce",
                            currencyCode = "USD",
                            formattedAmount = "-$42.50",
                        ),
                        TransactionListItem(
                            id = 2L,
                            type = TransactionType.INCOME,
                            categoryName = "Legacy Stipend",
                            isCategoryArchived = true,
                            transactionDate = LocalDate.of(2026, 5, 10),
                            formattedDate = "May 10, 2026",
                            note = null,
                            currencyCode = "JPY",
                            formattedAmount = "+¥50,000",
                        ),
                    ),
                ),
            ),
            onAddTransaction = {},
            onEditTransaction = {},
            onSearchQueryChanged = {},
            onClearSearch = {},
            onSelectType = {},
            onSelectCategory = {},
            onSelectCurrency = {},
            onSelectMonth = {},
            onClearAllFilters = {},
            onRetry = {},
        )
    }
}
