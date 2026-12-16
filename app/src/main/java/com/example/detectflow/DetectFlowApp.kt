package com.example.detectflow

import android.app.Application
import androidx.room.Room
import com.example.detectflow.data.local.DetectFlowDatabase
import com.example.detectflow.data.local.MIGRATION_1_2

class DetectFlowApp : Application() {
    lateinit var database: DetectFlowDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        database = Room.databaseBuilder(
            applicationContext,
            DetectFlowDatabase::class.java,
            "detectflow.db"
        )
            .addMigrations(MIGRATION_1_2)
            .build()
    }

    companion object {
        lateinit var instance: DetectFlowApp
            private set
    }
}
