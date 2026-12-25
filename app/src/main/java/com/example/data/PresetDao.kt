package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PresetDao {
    @Query("SELECT * FROM user_presets ORDER BY createdAt DESC")
    fun getAllUserPresets(): Flow<List<UserPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserPreset(preset: UserPresetEntity)

    @Query("DELETE FROM user_presets WHERE id = :id")
    suspend fun deleteUserPreset(id: String)

    @Query("SELECT presetId FROM favorite_presets")
    fun getAllFavoriteIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(entity: FavoritePresetEntity)

    @Query("DELETE FROM favorite_presets WHERE presetId = :presetId")
    suspend fun removeFavorite(presetId: String)

    @Query("SELECT * FROM saved_automation_clips")
    fun getAllAutomationClips(): Flow<List<AutomationClipEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAutomationClip(clip: AutomationClipEntity)

    @Query("DELETE FROM saved_automation_clips WHERE id = :id")
    suspend fun deleteAutomationClip(id: String)
}
