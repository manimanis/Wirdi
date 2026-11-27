package com.example

import android.app.Application
import com.example.audio.TilawaController
import com.example.data.backup.LocalBackupManager
import com.example.data.local.QuranAssetStore
import com.example.data.local.QuranSeedInitializer
import com.example.data.local.WirdiDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.WirdiRepository
import com.example.reminders.WirdReminderScheduler

class AppContainer(application: Application) {
    val database: WirdiDatabase = WirdiDatabase.getInstance(application)
    val quranAssetStore: QuranAssetStore = QuranAssetStore(application)
    val seedInitializer: QuranSeedInitializer = QuranSeedInitializer(database, quranAssetStore)
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(application)
    val backupManager: LocalBackupManager = LocalBackupManager(application, database)
    val repository: WirdiRepository = WirdiRepository(
        context = application,
        database = database,
        quranAssetStore = quranAssetStore,
        seedInitializer = seedInitializer,
        preferences = preferencesRepository,
        backupManager = backupManager
    )
    val tilawaController: TilawaController = TilawaController(application, repository)
}

class WirdiApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        WirdReminderScheduler.ensureNotificationChannel(this)
    }
}
