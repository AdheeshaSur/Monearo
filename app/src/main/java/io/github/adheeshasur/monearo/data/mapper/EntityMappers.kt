package io.github.adheeshasur.monearo.data.mapper

import io.github.adheeshasur.monearo.data.local.entity.BudgetEntity
import io.github.adheeshasur.monearo.data.local.entity.CategoryEntity
import io.github.adheeshasur.monearo.data.local.entity.TransactionEntity
import io.github.adheeshasur.monearo.domain.model.Budget
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.Transaction
import io.github.adheeshasur.monearo.domain.money.Money

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    type = type,
    isArchived = isArchived,
    defaultKey = defaultKey,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
)

fun TransactionEntity.toDomain(): Transaction = Transaction(
    id = id,
    type = type,
    money = Money(
        amountMinor = amountMinor,
        currencyCode = currencyCode,
        scale = currencyScale,
    ),
    transactionDate = transactionDate,
    categoryId = categoryId,
    note = note,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
)

fun BudgetEntity.toDomain(): Budget = Budget(
    id = id,
    limit = Money(
        amountMinor = amountMinor,
        currencyCode = currencyCode,
        scale = currencyScale,
    ),
    scope = scope,
    categoryId = categoryId,
    startYearMonth = startYearMonth,
    isActive = isActive,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
)
