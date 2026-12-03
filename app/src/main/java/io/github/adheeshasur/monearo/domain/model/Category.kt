package io.github.adheeshasur.monearo.domain.model

data class Category(
    val id: Long,
    val name: String,
    val type: TransactionType,
    val isArchived: Boolean,
    val defaultKey: String?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
) {
    val isDefault: Boolean get() = defaultKey != null
}

enum class CategoryDeletionOutcome {
    DELETED,
    ARCHIVED_BECAUSE_IN_USE,
}
