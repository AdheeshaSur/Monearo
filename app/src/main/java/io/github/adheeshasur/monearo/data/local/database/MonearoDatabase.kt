package io.github.adheeshasur.monearo.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.data.local.dao.BudgetDao
import io.github.adheeshasur.monearo.data.local.dao.CategoryDao
import io.github.adheeshasur.monearo.data.local.dao.TransactionDao
import io.github.adheeshasur.monearo.data.local.entity.BudgetEntity
import io.github.adheeshasur.monearo.data.local.entity.CategoryEntity
import io.github.adheeshasur.monearo.data.local.entity.TransactionEntity

@Database(
    entities = [
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(MonearoTypeConverters::class)
abstract class MonearoDatabase : RoomDatabase() {

    abstract fun categoryDao(): CategoryDao

    abstract fun transactionDao(): TransactionDao

    abstract fun budgetDao(): BudgetDao

    companion object {
        const val DATABASE_NAME = "monearo.db"

        fun create(
            context: Context,
            clock: MonearoClock,
        ): MonearoDatabase = Room.databaseBuilder(
            context.applicationContext,
            MonearoDatabase::class.java,
            DATABASE_NAME,
        )
            .addMigrations(*DatabaseMigrations.ALL)
            .addCallback(seedCallback(clock))
            .build()

        fun seedCallback(clock: MonearoClock): Callback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                DefaultCategoriesSeeder.seedSupportDatabase(db, clock.nowEpochMillis())
            }
        }
    }
}
