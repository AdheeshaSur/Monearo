package io.github.adheeshasur.monearo.data.local.database

import androidx.room.migration.Migration

/**
 * Versioned Room database migrations.
 *
 * Monearo never uses destructive migration fallbacks in production.
 */
object DatabaseMigrations {
    val ALL: Array<Migration> = emptyArray()
}
