package com.kiit.nersentinel.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseProvider {
    @Volatile private var instance: AppDatabase? = null

    private val migration2To3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE incident_reports ADD COLUMN clientReportId TEXT NOT NULL DEFAULT ''")
            db.execSQL("UPDATE incident_reports SET clientReportId = lower(hex(randomblob(16)))")
            db.execSQL("ALTER TABLE incident_reports ADD COLUMN syncError TEXT")
        }
    }

    fun getDatabase(context: Context): AppDatabase = instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
            context.applicationContext, AppDatabase::class.java, "ner_sentinel_database"
        ).addMigrations(migration2To3).build().also { instance = it }
    }
}
