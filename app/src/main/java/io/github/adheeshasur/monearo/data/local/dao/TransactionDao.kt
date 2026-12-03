package io.github.adheeshasur.monearo.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.github.adheeshasur.monearo.data.local.entity.TransactionEntity
import io.github.adheeshasur.monearo.domain.model.TransactionType
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Query(
        """
        SELECT * FROM transactions
        WHERE (:type IS NULL OR type = :type)
          AND (:categoryId IS NULL OR category_id = :categoryId)
          AND (:currencyCode IS NULL OR currency_code = :currencyCode)
          AND (:startDate IS NULL OR transaction_date >= :startDate)
          AND (:endDate IS NULL OR transaction_date <= :endDate)
          AND (:searchPattern = '' OR LOWER(COALESCE(note, '')) LIKE :searchPattern ESCAPE '\')
        ORDER BY transaction_date DESC, created_at_epoch_millis DESC, id DESC
        """,
    )
    fun observeTransactions(
        type: TransactionType?,
        categoryId: Long?,
        currencyCode: String?,
        startDate: LocalDate?,
        endDate: LocalDate?,
        searchPattern: String,
    ): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT * FROM transactions
        ORDER BY transaction_date DESC, created_at_epoch_millis DESC, id DESC
        LIMIT :limit
        """,
    )
    fun observeRecentTransactions(limit: Int): Flow<List<TransactionEntity>>

    @Query("SELECT COUNT(*) FROM transactions")
    fun observeTransactionCount(): Flow<Int>

    @Query("SELECT DISTINCT currency_code FROM transactions ORDER BY currency_code ASC")
    fun observeDistinctCurrencyCodes(): Flow<List<String>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    fun observeById(id: Long): Flow<TransactionEntity?>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: TransactionEntity): Long

    @Update
    suspend fun update(entity: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)
}
