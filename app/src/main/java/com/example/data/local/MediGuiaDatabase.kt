package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [MedicationEntity::class, ChatMessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class MediGuiaDatabase : RoomDatabase() {
    abstract fun mediGuiaDao(): MediGuiaDao

    companion object {
        @Volatile
        private var INSTANCE: MediGuiaDatabase? = null

        fun getInstance(context: Context): MediGuiaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MediGuiaDatabase::class.java,
                    "mediguia_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
