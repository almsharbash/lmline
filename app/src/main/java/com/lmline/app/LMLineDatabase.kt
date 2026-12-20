package com.lmline.app

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [LocalMessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class LMLineDatabase : RoomDatabase() {
    abstract fun messageDao(): LocalMessageDao

    companion object {
        @Volatile private var INSTANCE: LMLineDatabase? = null

        fun getInstance(context: Context): LMLineDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LMLineDatabase::class.java,
                    "lm_line_local.db"
                ).build().also { INSTANCE = it }
            }
    }
}
