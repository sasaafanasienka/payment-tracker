package com.diy.paymenttracker.data.transfer

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.diy.paymenttracker.data.SubscriptionEntity

/**
 * The reads and writes an import needs, kept apart from [com.diy.paymenttracker.data.SubscriptionDao]
 * so the app's normal path (add and observe) keeps its narrow surface.
 *
 * These are queries over the existing `subscriptions` table: no entity, column or index changes, so
 * the Room schema stays version 1 and needs no migration.
 */
@Dao
interface SubscriptionTransferDao {

    @Query("SELECT * FROM subscriptions ORDER BY first_payment_date ASC, id ASC")
    suspend fun getAll(): List<SubscriptionEntity>

    @Query("DELETE FROM subscriptions")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(rows: List<SubscriptionEntity>)
}
