package com.example.detectflow

import android.app.Application
import androidx.room.Room
import com.example.detectflow.data.local.DetectFlowDatabase
import com.example.detectflow.data.local.DetectFlowRepository
import com.example.detectflow.data.local.MIGRATION_1_2
import com.example.detectflow.update.GitHubReleaseUpdater

class DetectFlowApp : Application() {
    lateinit var database: DetectFlowDatabase
        private set

    lateinit var repository: DetectFlowRepository
        private set

    lateinit var updater: GitHubReleaseUpdater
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
        repository = DetectFlowRepository(applicationContext, database)
        updater = GitHubReleaseUpdater(applicationContext)
    }

    companion object {
        lateinit var instance: DetectFlowApp
            private set
    }
}
