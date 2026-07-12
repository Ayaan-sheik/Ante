package com.ayaan.gamblingmytime.di

import android.content.Context
import androidx.room.Room
import com.ayaan.gamblingmytime.data.db.AppDatabase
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

    fun init(context: Context) {
        val appContext = context.applicationContext
        if (database == null) {
            synchronized(this) {
                if (database == null) {
                    database = Room.databaseBuilder(
                        appContext,
                        AppDatabase::class.java,
                        AppDatabase.DATABASE_NAME
                    ).build()
                }
                if (settingsStore == null) {
                    settingsStore = SettingsStore(appContext)
                }
            }
        }
    }

    fun database(): AppDatabase =
        database ?: error("AppContainer.init(context) must be called before use")

    fun settingsStore(): SettingsStore =
        settingsStore ?: error("AppContainer.init(context) must be called before use")
}
