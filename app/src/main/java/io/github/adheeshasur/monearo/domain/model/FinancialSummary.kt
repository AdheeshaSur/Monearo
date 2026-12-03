package io.github.adheeshasur.monearo.domain.model

import io.github.adheeshasur.monearo.domain.money.Money
import java.math.BigDecimal

data class CurrencyPeriodSummary(
    val currencyCode: String,
    val currencyScale: Int,
    val totalIncome: Money,
    val totalExpense: Money,
    val netBalance: Money,
    val transactionCount: Int,
)

data class CategorySpendingSummary(
    val currencyCode: String,
    val currencyScale: Int,
    val categoryId: Long,
    val categoryName: String,
    val totalAmount: Money,
    val percentageOfTotal: BigDecimal,
)
