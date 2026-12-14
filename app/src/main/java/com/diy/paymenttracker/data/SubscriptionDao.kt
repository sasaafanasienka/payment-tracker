package com.diy.paymenttracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {

    @Query("SELECT * FROM subscriptions ORDER BY first_payment_date ASC, id ASC")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions ORDER BY first_payment_date ASC, id ASC")
    suspend fun getAll(): List<SubscriptionEntity>

    @Query("SELECT * FROM subscriptions WHERE id = :id")
    suspend fun find(id: Long): SubscriptionEntity?

    @Query("SELECT COUNT(*) FROM subscriptions")
    suspend fun count(): Int

    @Insert
    suspend fun insert(subscription: SubscriptionEntity): Long

    /**
     * Rewrites the row whose primary key the entity carries and returns how many rows changed.
     * Editing therefore never inserts: the row keeps its id, and a vanished row reports 0.
     */
    @Update
    suspend fun update(subscription: SubscriptionEntity): Int

    /**
     * Removes the row whose primary key it names and returns how many rows it removed. Deleting
     * takes just the id, and a row that has already vanished reports 0 so the form can fail
     * visibly instead of reporting a delete that never happened (REQ-10).
     */
    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun delete(id: Long): Int
}
