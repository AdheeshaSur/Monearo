package io.github.adheeshasur.monearo.domain.model

import io.github.adheeshasur.monearo.domain.money.Money
import java.math.BigDecimal
import java.time.YearMonth

data class Budget(
    val id: Long,
    val limit: Money,
    val scope: BudgetScope,
    val categoryId: Long?,
    val startYearMonth: YearMonth,
    val isActive: Boolean,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

data class BudgetDraft(
    val limit: Money,
    val scope: BudgetScope,
    val categoryId: Long? = null,
    val startYearMonth: YearMonth,
    val isActive: Boolean = true,
)

enum class BudgetWarningLevel {
    NONE,
    APPROACHING_80,
    REACHED_100,
}

data class BudgetProgress(
    val budget: Budget,
    val month: YearMonth,
    val categoryName: String?,
    val spent: Money,
    val remaining: Money,
    val percentUsed: BigDecimal,
    val progressRatio: BigDecimal,
    val warningLevel: BudgetWarningLevel,
)
