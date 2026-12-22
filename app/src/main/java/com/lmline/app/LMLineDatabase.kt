package com.lmline.app

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [LocalMessageEntity::class],
    version = 2,
    exportSchema = false
)
abstract class LMLineDatabase : RoomDatabase() {
    abstract fun messageDao(): LocalMessageDao

    companion object {
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE local_messages ADD COLUMN replyToMessageId INTEGER")
                database.execSQL("ALTER TABLE local_messages ADD COLUMN forwardedFromMessageId INTEGER")
                database.execSQL("ALTER TABLE local_messages ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE local_messages ADD COLUMN editedAt INTEGER")
            }
        }

        @Volatile private var INSTANCE: LMLineDatabase? = null

        fun getInstance(context: Context): LMLineDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LMLineDatabase::class.java,
                    "lm_line_local.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
    }
}
