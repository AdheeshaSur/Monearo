package io.github.adheeshasur.monearo.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import io.github.adheeshasur.monearo.feature.categories.CategoryManagementViewModel
import io.github.adheeshasur.monearo.feature.dashboard.DashboardViewModel
import io.github.adheeshasur.monearo.feature.settings.SettingsViewModel
import io.github.adheeshasur.monearo.feature.transactions.TransactionEditorViewModel
import io.github.adheeshasur.monearo.feature.transactions.TransactionsViewModel
import io.github.adheeshasur.monearo.feature.welcome.WelcomeViewModel
import io.github.adheeshasur.monearo.navigation.AppEntryViewModel

/**
 * Manual ViewModelProvider.Factory backed by [AppContainer].
 */
class MonearoViewModelFactory(
    private val appContainer: AppContainer,
    private val transactionId: Long? = null,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(AppEntryViewModel::class.java) -> {
            AppEntryViewModel(
                preferencesRepository = appContainer.preferencesRepository,
                currencyRegistry = appContainer.currencyRegistry,
            ) as T
        }

        modelClass.isAssignableFrom(WelcomeViewModel::class.java) -> {
            WelcomeViewModel(
                preferencesRepository = appContainer.preferencesRepository,
                currencyRegistry = appContainer.currencyRegistry,
            ) as T
        }

        modelClass.isAssignableFrom(DashboardViewModel::class.java) -> {
            DashboardViewModel(
                transactionRepository = appContainer.transactionRepository,
                categoryRepository = appContainer.categoryRepository,
                currencyRegistry = appContainer.currencyRegistry,
                clock = appContainer.clock,
            ) as T
        }

        modelClass.isAssignableFrom(TransactionsViewModel::class.java) -> {
            TransactionsViewModel(
                transactionRepository = appContainer.transactionRepository,
                categoryRepository = appContainer.categoryRepository,
                currencyRegistry = appContainer.currencyRegistry,
                clock = appContainer.clock,
            ) as T
        }

        modelClass.isAssignableFrom(TransactionEditorViewModel::class.java) -> {
            TransactionEditorViewModel(
                transactionId = transactionId,
                transactionRepository = appContainer.transactionRepository,
                categoryRepository = appContainer.categoryRepository,
                preferencesRepository = appContainer.preferencesRepository,
                currencyRegistry = appContainer.currencyRegistry,
                clock = appContainer.clock,
            ) as T
        }

        modelClass.isAssignableFrom(CategoryManagementViewModel::class.java) -> {
            CategoryManagementViewModel(
                categoryRepository = appContainer.categoryRepository,
            ) as T
        }

        modelClass.isAssignableFrom(SettingsViewModel::class.java) -> {
            SettingsViewModel(
                preferencesRepository = appContainer.preferencesRepository,
                currencyRegistry = appContainer.currencyRegistry,
            ) as T
        }

        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
