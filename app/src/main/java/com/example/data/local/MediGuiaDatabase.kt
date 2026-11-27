package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MedicationEntity::class, ChatMessageEntity::class],
    version = 2,
    exportSchema = false
)
abstract class MediGuiaDatabase : RoomDatabase() {
    abstract fun mediGuiaDao(): MediGuiaDao

    companion object {
        @Volatile
        private var INSTANCE: MediGuiaDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medications ADD COLUMN packageDoses INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE medications ADD COLUMN remindersEnabled INTEGER NOT NULL DEFAULT 1")
            }
        }

        fun getInstance(context: Context): MediGuiaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MediGuiaDatabase::class.java,
                    "mediguia_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
