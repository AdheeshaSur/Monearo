package io.github.adheeshasur.monearo

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import io.github.adheeshasur.monearo.core.design.MonearoTheme
import io.github.adheeshasur.monearo.navigation.MonearoApp
import org.junit.Rule
import org.junit.Test

class MonearoAppSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allNavigationScreensRenderAndNavigateCleanly() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.setContent {
            MonearoTheme {
                MonearoApp()
            }
        }

        // 1. Welcome screen
        composeRule.onNodeWithText(context.getString(R.string.welcome_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.app_tagline)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.cta_get_started))
            .performScrollTo()
            .performClick()

        // 2. Dashboard (waits for async onboarding persistence before navigation completes)
        val dashboardTitle = context.getString(R.string.dashboard_empty_title)
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText(dashboardTitle).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(dashboardTitle).assertIsDisplayed()

        // 3. Transactions (waits for initial Room ledger query)
        composeRule.onNodeWithText(context.getString(R.string.nav_transactions)).performClick()
        val transactionsEmptyBody = context.getString(R.string.transactions_empty_body)
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText(transactionsEmptyBody).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(transactionsEmptyBody).assertIsDisplayed()

        // 4. Budgets
        composeRule.onNodeWithText(context.getString(R.string.nav_budgets)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.budgets_empty_title)).assertIsDisplayed()

        // 5. Reports
        composeRule.onNodeWithText(context.getString(R.string.nav_reports)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.reports_empty_title)).assertIsDisplayed()

        // 6. Settings and Navigate Back
        composeRule.onNodeWithContentDescription(context.getString(R.string.cta_open_settings)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_body)).assertIsDisplayed()

        composeRule.onNodeWithContentDescription(context.getString(R.string.nav_back)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.reports_empty_title)).assertIsDisplayed()
    }
}
