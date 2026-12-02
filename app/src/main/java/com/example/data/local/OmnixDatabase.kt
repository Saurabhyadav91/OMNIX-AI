package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [NoteReminderEntity::class, ChatMessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class OmnixDatabase : RoomDatabase() {
    abstract fun omnixDao(): OmnixDao

    companion object {
        @Volatile
        private var INSTANCE: OmnixDatabase? = null

        fun getInstance(context: Context): OmnixDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OmnixDatabase::class.java,
                    "omnix_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
