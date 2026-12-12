package com.diy.paymenttracker

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.diy.paymenttracker.data.AppDatabase
import com.diy.paymenttracker.data.RoomSubscriptionRepository
import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.data.fx.CachedFxRateSource
import com.diy.paymenttracker.data.fx.FrankfurterFxSource
import com.diy.paymenttracker.data.fx.FxRates
import com.diy.paymenttracker.data.fx.FxRatesRepository
import com.diy.paymenttracker.data.fx.FxSnapshotCache
import com.diy.paymenttracker.data.fx.SharedPreferencesFxSnapshotCache
import com.diy.paymenttracker.data.settings.SettingsRepository
import com.diy.paymenttracker.data.settings.SharedPreferencesSettingsRepository
import com.diy.paymenttracker.data.transfer.AndroidJsonFileStore
import com.diy.paymenttracker.data.transfer.BackupRepository
import com.diy.paymenttracker.data.transfer.DefaultBackupRepository
import com.diy.paymenttracker.data.transfer.JsonFileStore
import com.diy.paymenttracker.data.transfer.RoomSubscriptionTransfer

class PaymentTrackerApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/**
 * Manual dependency container: one Room database, one repository, one dated rate cache, and one
 * settings store for the whole process. INV-8: the database file and this preferences file are the
 * only places the app writes.
 */
class AppContainer(context: Context) {

    private val database: AppDatabase = AppDatabase.build(context)

    private val preferences: SharedPreferences =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    val subscriptionRepository: SubscriptionRepository =
        RoomSubscriptionRepository(database.subscriptionDao())

    val settingsRepository: SettingsRepository =
        SharedPreferencesSettingsRepository(preferences)

    private val fxCache: FxSnapshotCache = SharedPreferencesFxSnapshotCache(preferences)

    /**
     * INV-7: the one client, the one endpoint. The cache decorator wraps it so a failed request
     * answers from the last dated snapshot instead of blanking a converted figure (REQ-28).
     * The log line makes the single-endpoint rule visible in logcat: `FxRates: GET https://…`.
     */
    private val fxRateSource = CachedFxRateSource(
        FrankfurterFxSource(log = { line -> Log.i(FX_LOG_TAG, line) }),
        fxCache,
    )

    val fxRates: FxRates = FxRatesRepository(fxRateSource, fxCache)

    /**
     * Story 4: export and import. The file store is the SAF seam (a picked `content://` URI and
     * nothing else), and the repository replaces the table in one Room transaction (REQ-41).
     */
    val backupRepository: BackupRepository = DefaultBackupRepository(
        transfer = RoomSubscriptionTransfer(database, database.subscriptionTransferDao()),
        settings = settingsRepository,
    )

    val jsonFileStore: JsonFileStore = AndroidJsonFileStore(context.contentResolver)

    companion object {
        /** Base currency and dated snapshots; small, local, and never in the Room schema. */
        const val PREFERENCES_NAME = "payment-tracker-preferences"

        /** The logcat tag that names every rate request the app makes (INV-6, INV-7). */
        const val FX_LOG_TAG = "FxRates"
    }
}
