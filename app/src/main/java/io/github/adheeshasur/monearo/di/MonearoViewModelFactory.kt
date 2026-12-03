package io.github.adheeshasur.monearo.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import io.github.adheeshasur.monearo.feature.welcome.WelcomeViewModel
import io.github.adheeshasur.monearo.navigation.AppEntryViewModel

/**
 * Manual ViewModelProvider.Factory backed by [AppContainer].
 */
class MonearoViewModelFactory(
    private val appContainer: AppContainer,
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

        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
