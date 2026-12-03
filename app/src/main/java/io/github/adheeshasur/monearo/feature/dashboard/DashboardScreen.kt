package io.github.adheeshasur.monearo.feature.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.design.MonearoEmptyStateScreen

/**
 * Phase 1 Dashboard foundation screen showing a clean initial ledger state.
 */
@Composable
fun DashboardScreen(modifier: Modifier = Modifier) {
    MonearoEmptyStateScreen(
        title = stringResource(id = R.string.dashboard_empty_title),
        body = stringResource(id = R.string.dashboard_empty_body),
        modifier = modifier,
    )
}
