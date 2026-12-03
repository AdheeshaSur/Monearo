package io.github.adheeshasur.monearo.domain.model

import io.github.adheeshasur.monearo.domain.money.Money
import java.time.LocalDate

data class Transaction(
    val id: Long,
    val type: TransactionType,
    val money: Money,
    val transactionDate: LocalDate,
    val categoryId: Long,
    val note: String?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

data class TransactionDraft(
    val type: TransactionType,
    val money: Money,
    val transactionDate: LocalDate,
    val categoryId: Long,
    val note: String? = null,
)

data class TransactionFilter(
    val type: TransactionType? = null,
    val categoryId: Long? = null,
    val currencyCode: String? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val searchQuery: String = "",
)
