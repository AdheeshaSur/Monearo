package io.github.adheeshasur.monearo.data.local.database

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.adheeshasur.monearo.data.local.dao.CategoryDao
import io.github.adheeshasur.monearo.data.local.entity.CategoryEntity
import io.github.adheeshasur.monearo.domain.model.TransactionType

/**
 * Deterministic, idempotent seeder for the approved default categories.
 *
 * Never inserts fake financial transactions or budgets.
 */
object DefaultCategoriesSeeder {

    data class SeedCategory(
        val defaultKey: String,
        val name: String,
        val type: TransactionType,
    )

    val DEFAULT_CATEGORIES: List<SeedCategory> = listOf(
        // 11 Expense categories (D-021)
        SeedCategory("expense_food_dining", "Food & Dining", TransactionType.EXPENSE),
        SeedCategory("expense_groceries", "Groceries", TransactionType.EXPENSE),
        SeedCategory("expense_transport", "Transport", TransactionType.EXPENSE),
        SeedCategory("expense_housing_utilities", "Housing & Utilities", TransactionType.EXPENSE),
        SeedCategory("expense_health", "Health", TransactionType.EXPENSE),
        SeedCategory("expense_shopping", "Shopping", TransactionType.EXPENSE),
        SeedCategory("expense_education", "Education", TransactionType.EXPENSE),
        SeedCategory("expense_entertainment", "Entertainment", TransactionType.EXPENSE),
        SeedCategory("expense_personal_care", "Personal Care", TransactionType.EXPENSE),
        SeedCategory("expense_travel", "Travel", TransactionType.EXPENSE),
        SeedCategory("expense_other", "Other", TransactionType.EXPENSE),
        // 5 Income categories (D-021)
        SeedCategory("income_salary", "Salary", TransactionType.INCOME),
        SeedCategory("income_freelance", "Freelance", TransactionType.INCOME),
        SeedCategory("income_business", "Business", TransactionType.INCOME),
        SeedCategory("income_gifts", "Gifts", TransactionType.INCOME),
        SeedCategory("income_other", "Other", TransactionType.INCOME),
    )

    fun seedSupportDatabase(db: SupportSQLiteDatabase, timestampMillis: Long) {
        db.beginTransaction()
        try {
            for (item in DEFAULT_CATEGORIES) {
                val values = ContentValues().apply {
                    put("name", item.name)
                    put("type", item.type.name)
                    put("is_archived", 0)
                    put("default_key", item.defaultKey)
                    put("created_at_epoch_millis", timestampMillis)
                    put("updated_at_epoch_millis", timestampMillis)
                }
                db.insert("categories", SQLiteDatabase.CONFLICT_IGNORE, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    suspend fun seedViaDao(categoryDao: CategoryDao, timestampMillis: Long) {
        val entities = DEFAULT_CATEGORIES.map { item ->
            CategoryEntity(
                name = item.name,
                type = item.type,
                isArchived = false,
                defaultKey = item.defaultKey,
                createdAtEpochMillis = timestampMillis,
                updatedAtEpochMillis = timestampMillis,
            )
        }
        categoryDao.insertAllIgnore(entities)
    }
}
