package com.diy.paymenttracker.data

import com.diy.paymenttracker.domain.Subscription
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.coroutines.cancellation.CancellationException

interface SubscriptionRepository {

    fun observeSubscriptions(): Flow<List<Subscription>>

    /** Returns the new row id, or a failure when the database refused the write (REQ-12). */
    suspend fun add(subscription: Subscription): Result<Long>
}

class RoomSubscriptionRepository(
    private val dao: SubscriptionDao,
) : SubscriptionRepository {

    override fun observeSubscriptions(): Flow<List<Subscription>> =
        dao.observeAll().map { rows -> rows.map(SubscriptionEntity::toDomain) }

    override suspend fun add(subscription: Subscription): Result<Long> =
        try {
            Result.success(dao.insert(subscription.toEntity()))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Result.failure(error)
        }
}
