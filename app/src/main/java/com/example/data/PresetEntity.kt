package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_presets")
data class UserPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val moduleId: String,
    val category: String,
    val folderPath: String,
    val author: String,
    val isFavorite: Boolean,
    val createdAt: Long,
    val sourceFormat: String,
    val paramsJson: String,
)

@Entity(tableName = "favorite_presets")
data class FavoritePresetEntity(
    @PrimaryKey val presetId: String,
    val toggledAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "saved_automation_clips")
data class AutomationClipEntity(
    @PrimaryKey val id: String,
    val name: String,
    val targetNodeId: String,
    val targetParamId: String,
    val targetLabel: String,
    val rateBeats: Float,
    val depth: Float,
    val enabled: Boolean,
    val pointsJson: String,
)
