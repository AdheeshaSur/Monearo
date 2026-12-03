package io.github.adheeshasur.monearo.data.local.database

import androidx.room.TypeConverter
import io.github.adheeshasur.monearo.domain.model.BudgetScope
import io.github.adheeshasur.monearo.domain.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth

class MonearoTypeConverters {

    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @TypeConverter
    fun fromYearMonth(value: YearMonth?): String? = value?.toString()

    @TypeConverter
    fun toYearMonth(value: String?): YearMonth? = value?.let(YearMonth::parse)

    @TypeConverter
    fun fromTransactionType(value: TransactionType?): String? = value?.name

    @TypeConverter
    fun toTransactionType(value: String?): TransactionType? = value?.let(TransactionType::valueOf)

    @TypeConverter
    fun fromBudgetScope(value: BudgetScope?): String? = value?.name

    @TypeConverter
    fun toBudgetScope(value: String?): BudgetScope? = value?.let(BudgetScope::valueOf)
}
