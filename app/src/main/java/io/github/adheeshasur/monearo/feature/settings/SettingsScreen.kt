package io.github.adheeshasur.monearo.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.core.design.MonearoEmptyStateScreen

/**
 * Phase 1 Settings foundation screen.
 */
@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    MonearoEmptyStateScreen(
        title = stringResource(id = R.string.settings_title),
        body = stringResource(id = R.string.settings_body),
        modifier = modifier,
    )
}
