package com.diy.paymenttracker

import android.app.Application
import android.content.Context
import com.diy.paymenttracker.data.AppDatabase
import com.diy.paymenttracker.data.RoomSubscriptionRepository
import com.diy.paymenttracker.data.SubscriptionRepository

class PaymentTrackerApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/**
 * Manual dependency container: one Room database and one repository for the whole process.
 * INV-8: the database file is the only place subscriptions are written.
 */
class AppContainer(context: Context) {

    private val database: AppDatabase = AppDatabase.build(context)

    val subscriptionRepository: SubscriptionRepository =
        RoomSubscriptionRepository(database.subscriptionDao())
}
