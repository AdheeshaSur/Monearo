package io.github.adheeshasur.monearo.feature.dashboard

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.design.MonearoEmptyStateScreen
import io.github.adheeshasur.monearo.core.design.MonearoTheme
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.feature.transactions.TransactionListItem
import io.github.adheeshasur.monearo.feature.transactions.TransactionRowCard
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onAddTransaction: () -> Unit,
    onEditTransaction: (Long) -> Unit,
    onViewAllTransactions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    DashboardContent(
        uiState = uiState,
        onPreviousMonth = viewModel::goToPreviousMonth,
        onNextMonth = viewModel::goToNextMonth,
        onReturnToCurrentMonth = viewModel::goToCurrentMonth,
        onAddTransaction = onAddTransaction,
        onEditTransaction = onEditTransaction,
        onViewAllTransactions = onViewAllTransactions,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun DashboardContent(
    uiState: DashboardUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onReturnToCurrentMonth: () -> Unit,
    onAddTransaction: () -> Unit,
    onEditTransaction: (Long) -> Unit,
    onViewAllTransactions: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val useTwoColumnLayout = maxWidth >= 600.dp

            when (val content = uiState.contentState) {
                DashboardContentState.Loading -> {
                    val loadingLabel = stringResource(id = R.string.dashboard_loading)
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
                                    contentDescription = loadingLabel
                                },
                            )
                            Text(
                                text = loadingLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                DashboardContentState.EmptyLedger -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        MonearoEmptyStateScreen(
                            title = stringResource(id = R.string.dashboard_empty_title),
                            body = stringResource(id = R.string.dashboard_empty_body),
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .padding(bottom = 80.dp),
                        )
                    }
                }

                DashboardContentState.Error -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        DashboardErrorCard(
                            onRetry = onRetry,
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .padding(20.dp),
                        )
                    }
                }

                is DashboardContentState.EmptyPeriod -> {
                    DashboardPopulatedLayout(
                        uiState = uiState,
                        useTwoColumnLayout = useTwoColumnLayout,
                        currencySections = emptyList(),
                        emptyPeriodMonthLabel = content.formattedMonth,
                        recentTransactions = content.recentTransactions,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        onReturnToCurrentMonth = onReturnToCurrentMonth,
                        onEditTransaction = onEditTransaction,
                        onViewAllTransactions = onViewAllTransactions,
                    )
                }

                is DashboardContentState.Data -> {
                    DashboardPopulatedLayout(
                        uiState = uiState,
                        useTwoColumnLayout = useTwoColumnLayout,
                        currencySections = content.currencySections,
                        emptyPeriodMonthLabel = null,
                        recentTransactions = content.recentTransactions,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        onReturnToCurrentMonth = onReturnToCurrentMonth,
                        onEditTransaction = onEditTransaction,
                        onViewAllTransactions = onViewAllTransactions,
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardPopulatedLayout(
    uiState: DashboardUiState,
    useTwoColumnLayout: Boolean,
    currencySections: List<DashboardCurrencySection>,
    emptyPeriodMonthLabel: String?,
    recentTransactions: List<TransactionListItem>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onReturnToCurrentMonth: () -> Unit,
    onEditTransaction: (Long) -> Unit,
    onViewAllTransactions: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        MonthSelectorHeader(
            formattedMonth = uiState.formattedSelectedMonth,
            canGoToNextMonth = uiState.canGoToNextMonth,
            isCurrentMonth = uiState.isCurrentMonth,
            onPreviousMonth = onPreviousMonth,
            onNextMonth = onNextMonth,
            onReturnToCurrentMonth = onReturnToCurrentMonth,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )

        if (useTwoColumnLayout) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LazyColumn(
                    modifier = Modifier.weight(1.15f),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (emptyPeriodMonthLabel != null) {
                        item(key = "empty_period") {
                            EmptyPeriodCard(monthLabel = emptyPeriodMonthLabel)
                        }
                    } else {
                        items(
                            items = currencySections,
                            key = { it.currencyCode },
                        ) { section ->
                            CurrencySummaryCard(section = section)
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(0.85f),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (recentTransactions.isNotEmpty()) {
                        item(key = "recent_header") {
                            RecentTransactionsHeader(onViewAll = onViewAllTransactions)
                        }
                        items(
                            items = recentTransactions,
                            key = { it.id },
                        ) { item ->
                            TransactionRowCard(
                                item = item,
                                onClick = { onEditTransaction(item.id) },
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (emptyPeriodMonthLabel != null) {
                    item(key = "empty_period") {
                        EmptyPeriodCard(monthLabel = emptyPeriodMonthLabel)
                    }
                } else {
                    items(
                        items = currencySections,
                        key = { it.currencyCode },
                    ) { section ->
                        CurrencySummaryCard(section = section)
                    }
                }

                if (recentTransactions.isNotEmpty()) {
                    item(key = "recent_header") {
                        RecentTransactionsHeader(
                            onViewAll = onViewAllTransactions,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    items(
                        items = recentTransactions,
                        key = { it.id },
                    ) { item ->
                        TransactionRowCard(
                            item = item,
                            onClick = { onEditTransaction(item.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthSelectorHeader(
    formattedMonth: String,
    canGoToNextMonth: Boolean,
    isCurrentMonth: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onReturnToCurrentMonth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onPreviousMonth) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_chevron_left),
                    contentDescription = stringResource(id = R.string.dashboard_previous_month),
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = formattedMonth,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                if (!isCurrentMonth) {
                    TextButton(
                        onClick = onReturnToCurrentMonth,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text = stringResource(id = R.string.dashboard_return_current_month),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            IconButton(
                onClick = onNextMonth,
                enabled = canGoToNextMonth,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_chevron_right),
                    contentDescription = stringResource(id = R.string.dashboard_next_month),
                )
            }
        }
    }
}

@Composable
private fun CurrencySummaryCard(
    section: DashboardCurrencySection,
    modifier: Modifier = Modifier,
) {
    val netBalanceColor = when (section.netBalanceSign) {
        NetBalanceSign.POSITIVE -> MaterialTheme.colorScheme.primary
        NetBalanceSign.NEGATIVE -> MaterialTheme.colorScheme.error
        NetBalanceSign.ZERO -> MaterialTheme.colorScheme.onSurface
    }
    val netStatusLabel = when (section.netBalanceSign) {
        NetBalanceSign.POSITIVE -> stringResource(id = R.string.dashboard_net_status_surplus)
        NetBalanceSign.NEGATIVE -> stringResource(id = R.string.dashboard_net_status_deficit)
        NetBalanceSign.ZERO -> stringResource(id = R.string.dashboard_net_status_balanced)
    }

    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        id = R.string.dashboard_currency_header,
                        section.currencyCode,
                        section.currencyDisplayName,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                        .semantics { heading() },
                )
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = pluralStringResource(
                            id = R.plurals.dashboard_transaction_count,
                            count = section.transactionCount,
                            section.transactionCount,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(id = R.string.dashboard_net_balance_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text(
                                text = netStatusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = netBalanceColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = section.formattedNetBalance,
                        style = MaterialTheme.typography.headlineSmall,
                        color = netBalanceColor,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SummaryMetricTile(
                    label = stringResource(id = R.string.dashboard_income_label),
                    amount = section.formattedIncome,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                SummaryMetricTile(
                    label = stringResource(id = R.string.dashboard_expenses_label),
                    amount = section.formattedExpense,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalDivider()

            Text(
                text = stringResource(id = R.string.dashboard_category_spending_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )

            if (section.categorySpending.isEmpty()) {
                Text(
                    text = stringResource(
                        id = R.string.dashboard_no_expenses_for_currency,
                        section.currencyCode,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    section.categorySpending.forEach { category ->
                        CategorySpendingRow(item = category)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    amount: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = amount,
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun CategorySpendingRow(
    item: DashboardCategorySpendingItem,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.categoryName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.isArchived) {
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
                    id = R.string.dashboard_category_amount_percent,
                    item.formattedAmount,
                    item.percentageText,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LinearProgressIndicator(
            progress = { item.progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
        )
    }
}

@Composable
private fun RecentTransactionsHeader(
    onViewAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(id = R.string.dashboard_recent_transactions_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        TextButton(onClick = onViewAll) {
            Text(text = stringResource(id = R.string.dashboard_view_all))
        }
    }
}

@Composable
private fun EmptyPeriodCard(
    monthLabel: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(id = R.string.dashboard_empty_period_title, monthLabel),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(id = R.string.dashboard_empty_period_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DashboardErrorCard(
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
                text = stringResource(id = R.string.dashboard_error_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = stringResource(id = R.string.dashboard_error_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Button(onClick = onRetry) {
                Text(text = stringResource(id = R.string.cta_retry))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DashboardContentPreview() {
    MonearoTheme {
        DashboardContent(
            uiState = DashboardUiState(
                selectedMonth = YearMonth.of(2026, 5),
                currentMonth = YearMonth.of(2026, 5),
                formattedSelectedMonth = "May 2026",
                contentState = DashboardContentState.Data(
                    currencySections = listOf(
                        DashboardCurrencySection(
                            currencyCode = "USD",
                            currencyDisplayName = "US Dollar",
                            formattedIncome = "$3,200.00",
                            formattedExpense = "$1,150.00",
                            formattedNetBalance = "+$2,050.00",
                            netBalanceSign = NetBalanceSign.POSITIVE,
                            transactionCount = 4,
                            categorySpending = listOf(
                                DashboardCategorySpendingItem(
                                    categoryId = 1L,
                                    categoryName = "Housing & Utilities",
                                    isArchived = false,
                                    formattedAmount = "$850.00",
                                    percentageText = "73.91%",
                                    progressFraction = 0.7391f,
                                ),
                                DashboardCategorySpendingItem(
                                    categoryId = 2L,
                                    categoryName = "Groceries",
                                    isArchived = false,
                                    formattedAmount = "$300.00",
                                    percentageText = "26.09%",
                                    progressFraction = 0.2609f,
                                ),
                            ),
                        ),
                    ),
                    recentTransactions = listOf(
                        TransactionListItem(
                            id = 1L,
                            type = TransactionType.EXPENSE,
                            categoryName = "Groceries",
                            isCategoryArchived = false,
                            transactionDate = LocalDate.of(2026, 5, 19),
                            formattedDate = "May 19, 2026",
                            note = "Market produce",
                            currencyCode = "USD",
                            formattedAmount = "-$85.00",
                        ),
                    ),
                ),
            ),
            onPreviousMonth = {},
            onNextMonth = {},
            onReturnToCurrentMonth = {},
            onAddTransaction = {},
            onEditTransaction = {},
            onViewAllTransactions = {},
            onRetry = {},
        )
    }
}
