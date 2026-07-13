package com.ayaan.gamblingmytime.di

import android.annotation.SuppressLint
import android.content.Context
import androidx.room.Room
import com.ayaan.gamblingmytime.data.db.AppDatabase
import com.ayaan.gamblingmytime.data.db.DatabaseKeyManager
import com.ayaan.gamblingmytime.data.db.DatabaseMigrations
import com.ayaan.gamblingmytime.data.db.PlaintextDatabaseEncryptor
import com.ayaan.gamblingmytime.data.repository.EconomyRepository
import com.ayaan.gamblingmytime.data.repository.ClockIntegrityRepository
import com.ayaan.gamblingmytime.data.repository.PolicyRepository
import com.ayaan.gamblingmytime.domain.time.TimeEvidenceProvider
import com.ayaan.gamblingmytime.data.settings.SettingsStore
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import kotlinx.coroutines.runBlocking
import java.time.ZoneId

/**
 * Minimal, manual dependency container (no Hilt/Dagger). Holds process-wide singletons.
 * Call [AppContainer.init] once, e.g. from a custom Application class or MainActivity.onCreate.
 */
@SuppressLint("StaticFieldLeak") // Every retained Context is applicationContext.
object AppContainer {

    @Volatile
    private var database: AppDatabase? = null

    @Volatile
    private var settingsStore: SettingsStore? = null

    @Volatile
    private var economyRepository: EconomyRepository? = null

    @Volatile
    private var clockIntegrityRepository: ClockIntegrityRepository? = null

    @Volatile
    private var policyRepository: PolicyRepository? = null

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
                    System.loadLibrary("sqlcipher")
                    val passphrase = DatabaseKeyManager.getOrCreatePassphrase(appContext)
                    PlaintextDatabaseEncryptor.migrateIfNeeded(appContext, passphrase)
                    database = Room.databaseBuilder(
                        appContext,
                        AppDatabase::class.java,
                        AppDatabase.DATABASE_NAME
                    )
                        .openHelperFactory(SupportOpenHelperFactory(passphrase))
                        .addMigrations(
                            DatabaseMigrations.MIGRATION_1_2,
                            DatabaseMigrations.MIGRATION_2_3,
                            DatabaseMigrations.MIGRATION_3_4
                        )
                        .build()
                    // Force schema validation before deleting the rollback plaintext copy.
                    try {
                        database!!.openHelper.writableDatabase
                        PlaintextDatabaseEncryptor.finishVerifiedMigration(appContext)
                    } catch (failure: Throwable) {
                        runCatching { database?.close() }
                        database = null
                        PlaintextDatabaseEncryptor.restoreRollbackIfPresent(appContext)
                        throw failure
                    }
                    runBlocking {
                        val policy = database!!.policyDao().getGlobalPolicy()
                        if (policy != null && policy.revision == 0L && policy.lastMutationWallMillis == 0L) {
                            database!!.policyDao().upsertGlobalPolicy(
                                policy.copy(zoneId = ZoneId.systemDefault().id)
                            )
                        }
                    }
                }
                if (settingsStore == null) {
                    settingsStore = SettingsStore(appContext)
                }
                if (economyRepository == null) {
                    val db = database!!
                    clockIntegrityRepository = ClockIntegrityRepository(db, TimeEvidenceProvider.system(appContext))
                    policyRepository = PolicyRepository(db, clockIntegrityRepository!!)
                    economyRepository = EconomyRepository(
                        monitoredAppDao = db.monitoredAppDao(),
                        dailyLedgerDao = db.dailyLedgerDao(),
                        wagerHistoryDao = db.wagerHistoryDao(),
                        database = db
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

    fun clockIntegrityRepository(): ClockIntegrityRepository =
        clockIntegrityRepository ?: error("AppContainer.init(context) must be called before use")

    fun policyRepository(): PolicyRepository =
        policyRepository ?: error("AppContainer.init(context) must be called before use")

    /** Process-wide application [Context], for singletons (feedback, notifications) that need one. */
    fun appContext(): Context =
        appContext ?: error("AppContainer.init(context) must be called before use")
}
