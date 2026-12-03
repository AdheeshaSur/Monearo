package io.github.adheeshasur.monearo.feature.transactions

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.design.MonearoEmptyStateScreen

/**
 * Phase 1 Transactions foundation screen.
 */
@Composable
fun TransactionsScreen(modifier: Modifier = Modifier) {
    MonearoEmptyStateScreen(
        title = stringResource(id = R.string.transactions_empty_title),
        body = stringResource(id = R.string.transactions_empty_body),
        modifier = modifier,
    )
}
