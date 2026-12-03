package io.github.adheeshasur.monearo.feature.budgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.design.MonearoEmptyStateScreen

/**
 * Phase 1 Budgets foundation screen.
 */
@Composable
fun BudgetsScreen(modifier: Modifier = Modifier) {
    MonearoEmptyStateScreen(
        title = stringResource(id = R.string.budgets_empty_title),
        body = stringResource(id = R.string.budgets_empty_body),
        modifier = modifier,
    )
}
