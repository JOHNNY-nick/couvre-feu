package dev.couvrefeu.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [ScheduleEntity::class, EventEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scheduleDao(): ScheduleDao

    abstract fun eventDao(): EventDao

    companion object {
        /** Stockage privé, chiffré par le système (credential-encrypted), exclu des sauvegardes (NF-S03). */
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "couvre-feu.db").build()
    }
}
