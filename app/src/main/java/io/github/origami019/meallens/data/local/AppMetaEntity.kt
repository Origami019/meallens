package io.github.origami019.meallens.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Minimal table for M1. M2 expands the schema to the full 10-table model.
 */
@Entity(tableName = "app_meta")
data class AppMetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)
