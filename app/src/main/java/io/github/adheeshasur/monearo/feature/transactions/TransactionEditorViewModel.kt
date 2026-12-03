package io.github.adheeshasur.monearo.feature.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.adheeshasur.monearo.core.formatting.MoneyFormatter
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.TransactionDraft
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.money.AmountParseResult
import io.github.adheeshasur.monearo.domain.money.AmountParser
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import io.github.adheeshasur.monearo.domain.money.CurrencySpec
import io.github.adheeshasur.monearo.domain.repository.CategoryRepository
import io.github.adheeshasur.monearo.domain.repository.PreferencesRepository
import io.github.adheeshasur.monearo.domain.repository.TransactionRepository
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface TransactionAmountError {
    data object Empty : TransactionAmountError
    data object InvalidFormat : TransactionAmountError
    data object NonPositive : TransactionAmountError
    data class ExcessPrecision(val allowedScale: Int, val actualScale: Int) : TransactionAmountError
    data object Overflow : TransactionAmountError
}

enum class TransactionCategoryError {
    REQUIRED,
    INVALID_FOR_TYPE,
}

enum class TransactionDateError {
    FUTURE_DATE,
}

enum class TransactionSubmitError {
    VALIDATION_FAILED,
    SAVE_FAILED,
    DELETE_FAILED,
}

sealed interface TransactionEditorEvent {
    data object Saved : TransactionEditorEvent
    data object Deleted : TransactionEditorEvent
}

data class TransactionEditorUiState(
    val isEditMode: Boolean = false,
    val isLoading: Boolean = true,
    val isMissingTransaction: Boolean = false,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val type: TransactionType = TransactionType.EXPENSE,
    val amountInput: String = "",
    val availableCurrencies: List<CurrencySpec> = emptyList(),
    val selectedCurrency: CurrencySpec,
    val currencySearchQuery: String = "",
    val availableCategories: List<Category> = emptyList(),
    val selectedCategoryId: Long? = null,
    val selectedDate: LocalDate,
    val maxAllowedDate: LocalDate,
    val note: String = "",
    val amountError: TransactionAmountError? = null,
    val categoryError: TransactionCategoryError? = null,
    val dateError: TransactionDateError? = null,
    val submitError: TransactionSubmitError? = null,
) {
    val filteredCurrencies: List<CurrencySpec>
        get() {
            val trimmed = currencySearchQuery.trim()
            if (trimmed.isEmpty()) return availableCurrencies
            return availableCurrencies.filter { spec ->
                spec.code.contains(trimmed, ignoreCase = true) ||
                    spec.displayName.contains(trimmed, ignoreCase = true)
            }
        }

    val selectedCategory: Category?
        get() = availableCategories.firstOrNull { it.id == selectedCategoryId }

    val isBusy: Boolean
        get() = isSaving || isDeleting
}

/**
 * ViewModel managing validation, loading, saving, and deletion for Add/Edit transactions.
 */
class TransactionEditorViewModel(
    private val transactionId: Long?,
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val currencyRegistry: CurrencyRegistry,
    private val clock: MonearoClock,
    private val localeProvider: () -> Locale = { Locale.getDefault() },
) : ViewModel() {

    private var allCategories: List<Category> = emptyList()
    private var preservedExistingCategoryId: Long? = null

    private val _uiState = MutableStateFlow(
        TransactionEditorUiState(
            isEditMode = transactionId != null,
            isLoading = true,
            availableCurrencies = currencyRegistry.allSupportedCurrencies(),
            selectedCurrency = currencyRegistry.defaultCurrencyForLocale(localeProvider()),
            selectedDate = clock.today(),
            maxAllowedDate = clock.today(),
        ),
    )
    val uiState: StateFlow<TransactionEditorUiState> = _uiState.asStateFlow()

    private val _events = Channel<TransactionEditorEvent>(Channel.BUFFERED)
    val events: Flow<TransactionEditorEvent> = _events.receiveAsFlow()

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val today = clock.today()
            if (transactionId == null) {
                val preferredCode = runCatching {
                    preferencesRepository.observePreferences().first().preferredCurrencyCode
                }.getOrNull()
                val defaultCurrency = preferredCode?.let(currencyRegistry::findByCode)
                    ?: currencyRegistry.defaultCurrencyForLocale(localeProvider())

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        selectedCurrency = defaultCurrency,
                        selectedDate = today,
                        maxAllowedDate = today,
                    )
                }
            } else {
                val existing = runCatching { transactionRepository.getById(transactionId) }.getOrNull()
                if (existing == null) {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isMissingTransaction = true,
                            maxAllowedDate = today,
                        )
                    }
                    return@launch
                }

                preservedExistingCategoryId = existing.categoryId
                val currencySpec = currencyRegistry.findByCode(existing.money.currencyCode)
                    ?: CurrencySpec(
                        code = existing.money.currencyCode,
                        fractionDigits = existing.money.scale,
                        displayName = existing.money.currencyCode,
                    )

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isMissingTransaction = false,
                        type = existing.type,
                        selectedCurrency = currencySpec,
                        amountInput = MoneyFormatter.toEditableString(existing.money, localeProvider()),
                        selectedDate = existing.transactionDate,
                        maxAllowedDate = today,
                        selectedCategoryId = existing.categoryId,
                        note = existing.note.orEmpty(),
                    )
                }
            }

            categoryRepository.observeCategories(type = null, includeArchived = true)
                .catch {
                    _uiState.update { it.copy(submitError = TransactionSubmitError.SAVE_FAILED) }
                }
                .collect { categories ->
                    allCategories = categories
                    _uiState.update { state ->
                        val filtered = filterCategoriesFor(state.type, categories)
                        val validSelection = state.selectedCategoryId?.takeIf { id ->
                            filtered.any { it.id == id }
                        }
                        state.copy(
                            availableCategories = filtered,
                            selectedCategoryId = validSelection,
                        )
                    }
                }
        }
    }

    fun onTypeSelected(newType: TransactionType) {
        _uiState.update { state ->
            if (state.type == newType || state.isBusy) return@update state
            val filtered = filterCategoriesFor(newType, allCategories)
            val compatibleCategoryId = state.selectedCategoryId?.takeIf { id ->
                filtered.any { it.id == id }
            }
            state.copy(
                type = newType,
                availableCategories = filtered,
                selectedCategoryId = compatibleCategoryId,
                categoryError = null,
                submitError = null,
            )
        }
    }

    fun onAmountChanged(input: String) {
        _uiState.update { state ->
            if (state.isBusy) return@update state
            state.copy(
                amountInput = input,
                amountError = null,
                submitError = null,
            )
        }
    }

    fun onCurrencySearchQueryChanged(query: String) {
        _uiState.update { it.copy(currencySearchQuery = query) }
    }

    fun onCurrencySelected(currency: CurrencySpec) {
        _uiState.update { state ->
            if (state.isBusy) return@update state
            state.copy(
                selectedCurrency = currency,
                currencySearchQuery = "",
                amountError = null,
                submitError = null,
            )
        }
    }

    fun onCategorySelected(categoryId: Long) {
        _uiState.update { state ->
            if (state.isBusy) return@update state
            state.copy(
                selectedCategoryId = categoryId,
                categoryError = null,
                submitError = null,
            )
        }
    }

    fun onDateSelected(date: LocalDate) {
        val today = clock.today()
        val error = if (date.isAfter(today)) TransactionDateError.FUTURE_DATE else null
        _uiState.update { state ->
            if (state.isBusy) return@update state
            state.copy(
                selectedDate = date,
                maxAllowedDate = today,
                dateError = error,
                submitError = null,
            )
        }
    }

    fun onNoteChanged(note: String) {
        _uiState.update { state ->
            if (state.isBusy) return@update state
            state.copy(
                note = note,
                submitError = null,
            )
        }
    }

    fun save() {
        val current = _uiState.value
        if (current.isBusy || current.isLoading || current.isMissingTransaction) return

        val parseResult = AmountParser.parse(
            rawInput = current.amountInput,
            currency = current.selectedCurrency,
            locale = localeProvider(),
        )
        val amountError = when (parseResult) {
            is AmountParseResult.Success -> null
            AmountParseResult.Error.EmptyInput -> TransactionAmountError.Empty
            AmountParseResult.Error.InvalidFormat -> TransactionAmountError.InvalidFormat
            AmountParseResult.Error.NonPositiveAmount -> TransactionAmountError.NonPositive
            is AmountParseResult.Error.ExcessPrecision -> TransactionAmountError.ExcessPrecision(
                allowedScale = parseResult.allowedScale,
                actualScale = parseResult.actualScale,
            )
            AmountParseResult.Error.AmountOverflow -> TransactionAmountError.Overflow
        }

        val selectedCategory = current.selectedCategory
        val categoryError = when {
            selectedCategory == null -> TransactionCategoryError.REQUIRED
            selectedCategory.type != current.type -> TransactionCategoryError.INVALID_FOR_TYPE
            else -> null
        }

        val today = clock.today()
        val dateError = if (current.selectedDate.isAfter(today)) {
            TransactionDateError.FUTURE_DATE
        } else {
            null
        }

        if (amountError != null || categoryError != null || dateError != null) {
            _uiState.update { state ->
                state.copy(
                    maxAllowedDate = today,
                    amountError = amountError,
                    categoryError = categoryError,
                    dateError = dateError,
                )
            }
            return
        }

        val parsedMoney = (parseResult as AmountParseResult.Success).money
        val categoryId = selectedCategory!!.id

        _uiState.update { state ->
            state.copy(
                isSaving = true,
                amountError = null,
                categoryError = null,
                dateError = null,
                submitError = null,
            )
        }

        val draft = TransactionDraft(
            type = current.type,
            money = parsedMoney,
            transactionDate = current.selectedDate,
            categoryId = categoryId,
            note = current.note,
        )

        viewModelScope.launch {
            try {
                if (transactionId == null) {
                    transactionRepository.addTransaction(draft)
                } else {
                    transactionRepository.updateTransaction(transactionId, draft)
                }
                _uiState.update { it.copy(isSaving = false) }
                _events.send(TransactionEditorEvent.Saved)
            } catch (e: CancellationException) {
                throw e
            } catch (_: IllegalArgumentException) {
                _uiState.update {
                    it.copy(isSaving = false, submitError = TransactionSubmitError.VALIDATION_FAILED)
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isSaving = false, submitError = TransactionSubmitError.SAVE_FAILED)
                }
            }
        }
    }

    fun requestDelete() {
        val current = _uiState.value
        if (!current.isEditMode || current.isMissingTransaction || current.isBusy) return
        _uiState.update { it.copy(showDeleteConfirmation = true) }
    }

    fun dismissDeleteConfirmation() {
        _uiState.update { it.copy(showDeleteConfirmation = false) }
    }

    fun confirmDelete() {
        val id = transactionId ?: return
        val current = _uiState.value
        if (current.isBusy || current.isMissingTransaction) return

        _uiState.update {
            it.copy(
                isDeleting = true,
                showDeleteConfirmation = false,
                submitError = null,
            )
        }

        viewModelScope.launch {
            try {
                transactionRepository.deleteTransaction(id)
                _uiState.update { it.copy(isDeleting = false) }
                _events.send(TransactionEditorEvent.Deleted)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isDeleting = false, submitError = TransactionSubmitError.DELETE_FAILED)
                }
            }
        }
    }

    private fun filterCategoriesFor(
        type: TransactionType,
        categories: List<Category>,
    ): List<Category> = categories.filter { category ->
        category.type == type &&
            (!category.isArchived || (transactionId != null && category.id == preservedExistingCategoryId))
    }
}
