package io.github.adheeshasur.monearo.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.github.adheeshasur.monearo.data.local.entity.CategoryEntity
import io.github.adheeshasur.monearo.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    @Query(
        """
        SELECT * FROM categories
        WHERE (:type IS NULL OR type = :type)
          AND (:includeArchived = 1 OR is_archived = 0)
        ORDER BY is_archived ASC, name ASC, id ASC
        """,
    )
    fun observeCategories(
        type: TransactionType?,
        includeArchived: Boolean,
    ): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT COUNT(*) FROM categories WHERE type = :type AND LOWER(TRIM(name)) = LOWER(TRIM(:name)) AND is_archived = 0 AND id != :excludeId")
    suspend fun countActiveByNameAndType(name: String, type: TransactionType, excludeId: Long = 0L): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<CategoryEntity>): List<Long>

    @Update
    suspend fun update(entity: CategoryEntity)

    @Query("UPDATE categories SET is_archived = :archived, updated_at_epoch_millis = :updatedAtEpochMillis WHERE id = :id")
    suspend fun updateArchived(id: Long, archived: Boolean, updatedAtEpochMillis: Long)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM transactions WHERE category_id = :categoryId")
    suspend fun countLinkedTransactions(categoryId: Long): Int

    @Query("SELECT COUNT(*) FROM budgets WHERE category_id = :categoryId")
    suspend fun countLinkedBudgets(categoryId: Long): Int
}
