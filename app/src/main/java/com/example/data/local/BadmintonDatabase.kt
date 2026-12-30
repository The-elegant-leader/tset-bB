package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.CourtRecordEntity
import com.example.data.model.MatchScoreEntity
import com.example.data.model.PlayerEntity

@Database(
    entities = [
        CourtRecordEntity::class,
        PlayerEntity::class,
        MatchScoreEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class BadmintonDatabase : RoomDatabase() {
    abstract fun dao(): BadmintonDao

    companion object {
        @Volatile
        private var INSTANCE: BadmintonDatabase? = null

        fun getInstance(context: Context): BadmintonDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BadmintonDatabase::class.java,
                    "badminton_log.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
