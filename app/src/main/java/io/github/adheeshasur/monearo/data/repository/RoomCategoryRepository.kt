package io.github.adheeshasur.monearo.data.repository

import androidx.room.withTransaction
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.data.local.dao.CategoryDao
import io.github.adheeshasur.monearo.data.local.database.MonearoDatabase
import io.github.adheeshasur.monearo.data.local.entity.CategoryEntity
import io.github.adheeshasur.monearo.data.mapper.toDomain
import io.github.adheeshasur.monearo.domain.model.Category
import io.github.adheeshasur.monearo.domain.model.CategoryDeletionOutcome
import io.github.adheeshasur.monearo.domain.model.TransactionType
import io.github.adheeshasur.monearo.domain.repository.CategoryRepository
import io.github.adheeshasur.monearo.domain.repository.DuplicateCategoryNameException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomCategoryRepository(
    private val database: MonearoDatabase,
    private val categoryDao: CategoryDao,
    private val clock: MonearoClock,
) : CategoryRepository {

    override fun observeCategories(
        type: TransactionType?,
        includeArchived: Boolean,
    ): Flow<List<Category>> = categoryDao
        .observeCategories(type = type, includeArchived = includeArchived)
        .map { entities -> entities.map(CategoryEntity::toDomain) }

    override suspend fun getById(id: Long): Category? = categoryDao.getById(id)?.toDomain()

    override suspend fun createCategory(name: String, type: TransactionType): Category {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "Category name must not be blank" }

        return database.withTransaction {
            val duplicateCount = categoryDao.countActiveByNameAndType(trimmedName, type)
            if (duplicateCount > 0) {
                throw DuplicateCategoryNameException(
                    "An active $type category with this name already exists",
                )
            }

            val now = clock.nowEpochMillis()
            val entity = CategoryEntity(
                name = trimmedName,
                type = type,
                isArchived = false,
                defaultKey = null,
                createdAtEpochMillis = now,
                updatedAtEpochMillis = now,
            )
            val id = categoryDao.insert(entity)
            entity.copy(id = id).toDomain()
        }
    }

    override suspend fun renameCategory(id: Long, newName: String) {
        val trimmedName = newName.trim()
        require(trimmedName.isNotEmpty()) { "Category name must not be blank" }

        database.withTransaction {
            val existing = requireNotNull(categoryDao.getById(id)) {
                "Category not found: $id"
            }
            if (!existing.isArchived) {
                val duplicateCount = categoryDao.countActiveByNameAndType(
                    name = trimmedName,
                    type = existing.type,
                    excludeId = id,
                )
                if (duplicateCount > 0) {
                    throw DuplicateCategoryNameException(
                        "An active ${existing.type} category with this name already exists",
                    )
                }
            }
            categoryDao.update(
                existing.copy(
                    name = trimmedName,
                    updatedAtEpochMillis = clock.nowEpochMillis(),
                ),
            )
        }
    }

    override suspend fun setArchived(id: Long, archived: Boolean) {
        database.withTransaction {
            val existing = requireNotNull(categoryDao.getById(id)) {
                "Category not found: $id"
            }
            if (!archived) {
                val duplicateCount = categoryDao.countActiveByNameAndType(
                    name = existing.name,
                    type = existing.type,
                    excludeId = id,
                )
                if (duplicateCount > 0) {
                    throw DuplicateCategoryNameException(
                        "An active ${existing.type} category with this name already exists",
                    )
                }
            }
            categoryDao.updateArchived(
                id = id,
                archived = archived,
                updatedAtEpochMillis = clock.nowEpochMillis(),
            )
        }
    }

    override suspend fun deleteSafely(id: Long): CategoryDeletionOutcome = database.withTransaction {
        requireNotNull(categoryDao.getById(id)) {
            "Category not found: $id"
        }
        val linkedTransactions = categoryDao.countLinkedTransactions(id)
        val linkedBudgets = categoryDao.countLinkedBudgets(id)

        if (linkedTransactions > 0 || linkedBudgets > 0) {
            categoryDao.updateArchived(
                id = id,
                archived = true,
                updatedAtEpochMillis = clock.nowEpochMillis(),
            )
            CategoryDeletionOutcome.ARCHIVED_BECAUSE_IN_USE
        } else {
            categoryDao.deleteById(id)
            CategoryDeletionOutcome.DELETED
        }
    }
}
