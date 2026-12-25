package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserPresetEntity::class,
        FavoritePresetEntity::class,
        AutomationClipEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class PatchRackDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao

    companion object {
        @Volatile
        private var INSTANCE: PatchRackDatabase? = null

        fun getInstance(context: Context): PatchRackDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    PatchRackDatabase::class.java,
                    "patchrack_studio.db",
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
