package com.vap.pockettorrent.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.vap.pockettorrent.BuildConfig

@Database(entities = [TorrentEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun torrentDao(): TorrentDao

    companion object {
        fun create(context: Context): AppDatabase {
            val builder = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "pockettorrent.db",
            )
            // TASKS.md 1.1 P1: разрушительная миграция только в debug-сборках.
            if (BuildConfig.DEBUG) {
                builder.fallbackToDestructiveMigration()
            }
            return builder.build()
        }
    }
}
