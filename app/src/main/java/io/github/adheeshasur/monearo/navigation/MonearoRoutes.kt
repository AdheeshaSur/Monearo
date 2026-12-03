package io.github.adheeshasur.monearo.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.adheeshasur.monearo.R
import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose routes for Monearo.
 */
sealed interface MonearoRoute {
    @Serializable
    data object Welcome : MonearoRoute

    @Serializable
    data object Dashboard : MonearoRoute

    @Serializable
    data object Transactions : MonearoRoute

    @Serializable
    data class TransactionEditor(val transactionId: Long? = null) : MonearoRoute

    @Serializable
    data object Budgets : MonearoRoute

    @Serializable
    data object Reports : MonearoRoute

    @Serializable
    data object Settings : MonearoRoute

    @Serializable
    data object Categories : MonearoRoute
}

/**
 * Top-level destinations shown in the primary navigation bar or rail.
 */
enum class TopLevelDestination(
    val route: MonearoRoute,
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int,
) {
    DASHBOARD(
        route = MonearoRoute.Dashboard,
        labelRes = R.string.nav_dashboard,
        iconRes = R.drawable.ic_nav_dashboard,
    ),
    TRANSACTIONS(
        route = MonearoRoute.Transactions,
        labelRes = R.string.nav_transactions,
        iconRes = R.drawable.ic_nav_transactions,
    ),
    BUDGETS(
        route = MonearoRoute.Budgets,
        labelRes = R.string.nav_budgets,
        iconRes = R.drawable.ic_nav_budgets,
    ),
    REPORTS(
        route = MonearoRoute.Reports,
        labelRes = R.string.nav_reports,
        iconRes = R.drawable.ic_nav_reports,
    ),
}
