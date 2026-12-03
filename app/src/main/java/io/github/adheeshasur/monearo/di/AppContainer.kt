package io.github.adheeshasur.monearo.di

import android.content.Context
import io.github.adheeshasur.monearo.core.formatting.AndroidIcuCurrencyAvailabilityFilter
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.core.time.SystemMonearoClock
import io.github.adheeshasur.monearo.data.local.database.MonearoDatabase
import io.github.adheeshasur.monearo.data.local.datastore.UserPreferencesDataStore
import io.github.adheeshasur.monearo.data.local.datastore.monearoPreferencesDataStore
import io.github.adheeshasur.monearo.data.repository.DataStorePreferencesRepository
import io.github.adheeshasur.monearo.data.repository.RoomBudgetRepository
import io.github.adheeshasur.monearo.data.repository.RoomCategoryRepository
import io.github.adheeshasur.monearo.data.repository.RoomTransactionRepository
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.repository.BudgetRepository
import io.github.adheeshasur.monearo.domain.repository.CategoryRepository
import io.github.adheeshasur.monearo.domain.repository.PreferencesRepository
import io.github.adheeshasur.monearo.domain.repository.TransactionRepository

/**
 * Manual dependency injection container for Monearo's offline-first local layer.
 */
interface AppContainer {
    val clock: MonearoClock
    val currencyRegistry: CurrencyRegistry
    val database: MonearoDatabase
    val categoryRepository: CategoryRepository
    val transactionRepository: TransactionRepository
    val budgetRepository: BudgetRepository
    val preferencesRepository: PreferencesRepository
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    override val clock: MonearoClock by lazy { SystemMonearoClock() }

    override val currencyRegistry: CurrencyRegistry by lazy {
        CurrencyRegistry(
            availabilityFilter = AndroidIcuCurrencyAvailabilityFilter(clock = clock),
        )
    }

    override val database: MonearoDatabase by lazy {
        MonearoDatabase.create(
            context = appContext,
            clock = clock,
        )
    }

    private val userPreferencesDataStore: UserPreferencesDataStore by lazy {
        UserPreferencesDataStore(
            dataStore = appContext.monearoPreferencesDataStore,
            clock = clock,
        )
    }

    override val categoryRepository: CategoryRepository by lazy {
        RoomCategoryRepository(
            database = database,
            categoryDao = database.categoryDao(),
            clock = clock,
        )
    }

    override val transactionRepository: TransactionRepository by lazy {
        RoomTransactionRepository(
            database = database,
            transactionDao = database.transactionDao(),
            categoryDao = database.categoryDao(),
            currencyRegistry = currencyRegistry,
            clock = clock,
        )
    }

    override val budgetRepository: BudgetRepository by lazy {
        RoomBudgetRepository(
            database = database,
            budgetDao = database.budgetDao(),
            categoryDao = database.categoryDao(),
            currencyRegistry = currencyRegistry,
            clock = clock,
        )
    }

    override val preferencesRepository: PreferencesRepository by lazy {
        DataStorePreferencesRepository(
            preferencesDataStore = userPreferencesDataStore,
            currencyRegistry = currencyRegistry,
        )
    }
}
