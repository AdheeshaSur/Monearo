package io.github.adheeshasur.monearo.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.github.adheeshasur.monearo.data.local.entity.BudgetEntity
import io.github.adheeshasur.monearo.domain.model.BudgetScope
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {

    @Query(
        """
        SELECT * FROM budgets
        WHERE (:activeOnly = 0 OR is_active = 1)
        ORDER BY start_year_month DESC, scope ASC, currency_code ASC, id DESC
        """,
    )
    fun observeBudgets(activeOnly: Boolean): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE id = :id")
    suspend fun getById(id: Long): BudgetEntity?

    @Query(
        """
        SELECT * FROM budgets
        WHERE scope = :scope
          AND currency_code = :currencyCode
          AND start_year_month = :startYearMonth
          AND ((:categoryId IS NULL AND category_id IS NULL) OR category_id = :categoryId)
        LIMIT 1
        """,
    )
    suspend fun findMatchingTemplate(
        scope: BudgetScope,
        categoryId: Long?,
        currencyCode: String,
        startYearMonth: YearMonth,
    ): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: BudgetEntity): Long

    @Update
    suspend fun update(entity: BudgetEntity)

    @Query("UPDATE budgets SET is_active = :active, updated_at_epoch_millis = :updatedAtEpochMillis WHERE id = :id")
    suspend fun updateActive(id: Long, active: Boolean, updatedAtEpochMillis: Long)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteById(id: Long)
}
