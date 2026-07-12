package com.ayaan.gamblingmytime.di

import android.content.Context
import androidx.room.Room
import com.ayaan.gamblingmytime.data.db.AppDatabase
import com.ayaan.gamblingmytime.data.repository.EconomyRepository
import com.ayaan.gamblingmytime.data.settings.SettingsStore

/**
 * Minimal, manual dependency container (no Hilt/Dagger). Holds process-wide singletons.
 * Call [AppContainer.init] once, e.g. from a custom Application class or MainActivity.onCreate.
 */
object AppContainer {

    @Volatile
    private var database: AppDatabase? = null

    @Volatile
    private var settingsStore: SettingsStore? = null

    @Volatile
    private var economyRepository: EconomyRepository? = null

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        val appContext = context.applicationContext
        if (AppContainer.appContext == null) {
            AppContainer.appContext = appContext
        }
        if (database == null) {
            synchronized(this) {
                if (database == null) {
                    database = Room.databaseBuilder(
                        appContext,
                        AppDatabase::class.java,
                        AppDatabase.DATABASE_NAME
                    )
                        // Phase 2 introduced usedSeconds on DailyLedger (v1 -> v2). No user
                        // data is precious enough yet to warrant a real migration path.
                        .fallbackToDestructiveMigration()
                        .build()
                }
                if (settingsStore == null) {
                    settingsStore = SettingsStore(appContext)
                }
                if (economyRepository == null) {
                    val db = database!!
                    economyRepository = EconomyRepository(
                        monitoredAppDao = db.monitoredAppDao(),
                        dailyLedgerDao = db.dailyLedgerDao(),
                        wagerHistoryDao = db.wagerHistoryDao(),
                        settingsStore = settingsStore!!
                    )
                }
            }
        }
    }

    fun database(): AppDatabase =
        database ?: error("AppContainer.init(context) must be called before use")

    fun settingsStore(): SettingsStore =
        settingsStore ?: error("AppContainer.init(context) must be called before use")

    fun economyRepository(): EconomyRepository =
        economyRepository ?: error("AppContainer.init(context) must be called before use")

    /** Process-wide application [Context], for singletons (feedback, notifications) that need one. */
    fun appContext(): Context =
        appContext ?: error("AppContainer.init(context) must be called before use")
}
