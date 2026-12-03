package io.github.adheeshasur.monearo.navigation

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.adheeshasur.monearo.MonearoApplication
import io.github.adheeshasur.monearo.R
import io.github.adheeshasur.monearo.di.AppContainer
import io.github.adheeshasur.monearo.di.MonearoViewModelFactory
import io.github.adheeshasur.monearo.feature.budgets.BudgetsScreen
import io.github.adheeshasur.monearo.feature.categories.CategoryManagementScreen
import io.github.adheeshasur.monearo.feature.categories.CategoryManagementViewModel
import io.github.adheeshasur.monearo.feature.dashboard.DashboardScreen
import io.github.adheeshasur.monearo.feature.dashboard.DashboardViewModel
import io.github.adheeshasur.monearo.feature.reports.ReportsScreen
import io.github.adheeshasur.monearo.feature.settings.SettingsScreen
import io.github.adheeshasur.monearo.feature.settings.SettingsViewModel
import io.github.adheeshasur.monearo.feature.transactions.TransactionEditorScreen
import io.github.adheeshasur.monearo.feature.transactions.TransactionEditorViewModel
import io.github.adheeshasur.monearo.feature.transactions.TransactionsScreen
import io.github.adheeshasur.monearo.feature.transactions.TransactionsViewModel
import io.github.adheeshasur.monearo.feature.welcome.WelcomeScreen
import io.github.adheeshasur.monearo.feature.welcome.WelcomeViewModel

/**
 * Root Compose shell with responsive NavigationBar / NavigationRail and type-safe routes.
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonearoApp(
    modifier: Modifier = Modifier,
    startDestination: MonearoRoute = MonearoRoute.Welcome,
    navController: NavHostController = rememberNavController(),
    welcomeViewModelFactory: ViewModelProvider.Factory? = null,
    appContainer: AppContainer? = null,
    dashboardViewModelFactory: ViewModelProvider.Factory? = null,
    transactionsViewModelFactory: ViewModelProvider.Factory? = null,
    transactionEditorFactoryProvider: ((Long?) -> ViewModelProvider.Factory)? = null,
    categoryManagementViewModelFactory: ViewModelProvider.Factory? = null,
    settingsViewModelFactory: ViewModelProvider.Factory? = null,
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val currentTopLevel = TopLevelDestination.entries.firstOrNull { destination ->
        currentDestination?.hasRoute(destination.route::class) == true
    }
    val isSettings = currentDestination?.hasRoute<MonearoRoute.Settings>() == true
    val showPrimaryChrome = currentTopLevel != null

    val resolvedContainer = appContainer
        ?: (LocalContext.current.applicationContext as MonearoApplication).appContainer
    val resolvedWelcomeFactory = welcomeViewModelFactory
        ?: MonearoViewModelFactory(resolvedContainer)
    val resolvedDashboardFactory = dashboardViewModelFactory
        ?: MonearoViewModelFactory(resolvedContainer)
    val resolvedTransactionsFactory = transactionsViewModelFactory
        ?: MonearoViewModelFactory(resolvedContainer)
    val resolvedEditorFactoryProvider = transactionEditorFactoryProvider
        ?: { transactionId -> MonearoViewModelFactory(resolvedContainer, transactionId = transactionId) }
    val resolvedCategoryManagementFactory = categoryManagementViewModelFactory
        ?: MonearoViewModelFactory(resolvedContainer)
    val resolvedSettingsFactory = settingsViewModelFactory
        ?: MonearoViewModelFactory(resolvedContainer)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            topBar = {
                if (showPrimaryChrome) {
                    TopAppBar(
                        title = {
                            Text(text = stringResource(id = currentTopLevel.labelRes))
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    navController.navigate(MonearoRoute.Settings) {
                                        launchSingleTop = true
                                    }
                                },
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_settings),
                                    contentDescription = stringResource(id = R.string.cta_open_settings),
                                )
                            }
                        },
                    )
                } else if (isSettings) {
                    TopAppBar(
                        title = {
                            Text(text = stringResource(id = R.string.nav_settings))
                        },
                        navigationIcon = {
                            IconButton(onClick = { navController.navigateUp() }) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_arrow_back),
                                    contentDescription = stringResource(id = R.string.nav_back),
                                )
                            }
                        },
                    )
                }
            },
            bottomBar = {
                if (showPrimaryChrome && !useRail) {
                    NavigationBar {
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = currentTopLevel == destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(navController, destination) },
                                icon = {
                                    Icon(
                                        painter = painterResource(id = destination.iconRes),
                                        contentDescription = null,
                                    )
                                },
                                label = {
                                    Text(text = stringResource(id = destination.labelRes))
                                },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showPrimaryChrome && useRail) {
                    NavigationRail {
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = currentTopLevel == destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(navController, destination) },
                                icon = {
                                    Icon(
                                        painter = painterResource(id = destination.iconRes),
                                        contentDescription = null,
                                    )
                                },
                                label = {
                                    Text(text = stringResource(id = destination.labelRes))
                                },
                            )
                        }
                    }
                }

                MonearoNavHost(
                    navController = navController,
                    startDestination = startDestination,
                    welcomeViewModelFactory = resolvedWelcomeFactory,
                    dashboardViewModelFactory = resolvedDashboardFactory,
                    transactionsViewModelFactory = resolvedTransactionsFactory,
                    transactionEditorFactoryProvider = resolvedEditorFactoryProvider,
                    categoryManagementViewModelFactory = resolvedCategoryManagementFactory,
                    settingsViewModelFactory = resolvedSettingsFactory,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MonearoNavHost(
    navController: NavHostController,
    startDestination: MonearoRoute,
    welcomeViewModelFactory: ViewModelProvider.Factory,
    dashboardViewModelFactory: ViewModelProvider.Factory,
    transactionsViewModelFactory: ViewModelProvider.Factory,
    transactionEditorFactoryProvider: (Long?) -> ViewModelProvider.Factory,
    categoryManagementViewModelFactory: ViewModelProvider.Factory,
    settingsViewModelFactory: ViewModelProvider.Factory,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        composable<MonearoRoute.Welcome> {
            val welcomeViewModel: WelcomeViewModel = viewModel(factory = welcomeViewModelFactory)
            WelcomeScreen(
                viewModel = welcomeViewModel,
                onContinueToDashboard = {
                    navController.navigate(MonearoRoute.Dashboard) {
                        popUpTo<MonearoRoute.Welcome> { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable<MonearoRoute.Dashboard> {
            val dashboardViewModel: DashboardViewModel = viewModel(
                factory = dashboardViewModelFactory,
            )
            DashboardScreen(
                viewModel = dashboardViewModel,
                onAddTransaction = {
                    navController.navigate(MonearoRoute.TransactionEditor()) {
                        launchSingleTop = true
                    }
                },
                onEditTransaction = { transactionId ->
                    navController.navigate(
                        MonearoRoute.TransactionEditor(transactionId = transactionId),
                    ) {
                        launchSingleTop = true
                    }
                },
                onViewAllTransactions = {
                    navigateToTopLevel(navController, TopLevelDestination.TRANSACTIONS)
                },
            )
        }
        composable<MonearoRoute.Transactions> {
            val transactionsViewModel: TransactionsViewModel = viewModel(
                factory = transactionsViewModelFactory,
            )
            TransactionsScreen(
                viewModel = transactionsViewModel,
                onAddTransaction = {
                    navController.navigate(MonearoRoute.TransactionEditor()) {
                        launchSingleTop = true
                    }
                },
                onEditTransaction = { transactionId ->
                    navController.navigate(
                        MonearoRoute.TransactionEditor(transactionId = transactionId),
                    ) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable<MonearoRoute.TransactionEditor> { entry ->
            val route = entry.toRoute<MonearoRoute.TransactionEditor>()
            val editorViewModel: TransactionEditorViewModel = viewModel(
                factory = transactionEditorFactoryProvider(route.transactionId),
            )
            TransactionEditorScreen(
                viewModel = editorViewModel,
                onNavigateBack = { navController.navigateUp() },
            )
        }
        composable<MonearoRoute.Budgets> {
            BudgetsScreen()
        }
        composable<MonearoRoute.Reports> {
            ReportsScreen()
        }
        composable<MonearoRoute.Settings> {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = settingsViewModelFactory,
            )
            SettingsScreen(
                viewModel = settingsViewModel,
                onManageCategories = {
                    navController.navigate(MonearoRoute.Categories) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable<MonearoRoute.Categories> {
            val categoryViewModel: CategoryManagementViewModel = viewModel(
                factory = categoryManagementViewModelFactory,
            )
            CategoryManagementScreen(
                viewModel = categoryViewModel,
                onNavigateBack = { navController.navigateUp() },
            )
        }
    }
}

private fun navigateToTopLevel(
    navController: NavHostController,
    destination: TopLevelDestination,
) {
    navController.navigate(destination.route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
