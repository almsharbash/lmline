package com.lmline.app

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [LocalMessageEntity::class],
    version = 3,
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

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Preserve existing demo conversations while moving storage away from display names.
                database.execSQL("UPDATE local_messages SET chatId = 'chat_ahmad' WHERE chatId = 'أحمد'")
                database.execSQL("UPDATE local_messages SET chatId = 'chat_family' WHERE chatId = 'العائلة'")
                database.execSQL("UPDATE local_messages SET chatId = 'chat_mohammad' WHERE chatId = 'محمد'")
                database.execSQL("UPDATE local_messages SET chatId = 'chat_work' WHERE chatId = 'فريق العمل'")
            }
        }

        @Volatile private var INSTANCE: LMLineDatabase? = null

        fun getInstance(context: Context): LMLineDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LMLineDatabase::class.java,
                    "lm_line_local.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
            }
    }
}
