package com.northfield.paceband.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RacePlanEntity::class,
        SplitCheckpointEntity::class,
        FuelItemEntity::class,
        VdotBenchmarkEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class PaceBandDatabase : RoomDatabase() {
    abstract fun paceBandDao(): PaceBandDao

    companion object {
        @Volatile
        private var instance: PaceBandDatabase? = null

        fun getInstance(context: Context): PaceBandDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PaceBandDatabase::class.java,
                    "pace_band.db",
                ).build().also { instance = it }
            }
    }
}
