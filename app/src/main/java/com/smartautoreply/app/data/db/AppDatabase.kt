package com.smartautoreply.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ModeEntity::class, ContactRule::class, ReplyLogEntry::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun modeDao(): ModeDao
    abstract fun contactRuleDao(): ContactRuleDao
    abstract fun replyLogDao(): ReplyLogDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "smart_auto_reply.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
