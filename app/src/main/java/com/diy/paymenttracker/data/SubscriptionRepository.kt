package com.diy.paymenttracker.data

import com.diy.paymenttracker.domain.Subscription
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.coroutines.cancellation.CancellationException

/**
 * The row an update or delete names is no longer stored. It is distinct from a refused write so
 * the form can show the non-retryable "no longer there" message instead of inviting a retry.
 */
class SubscriptionGoneException(message: String) : NoSuchElementException(message)

interface SubscriptionRepository {

    fun observeSubscriptions(): Flow<List<Subscription>>

    /** One stored row, or null when it is no longer there (the edit form's pre-fill). */
    suspend fun find(id: Long): Subscription?

    /** Returns the new row id, or a failure when the database refused the write (REQ-12). */
    suspend fun add(subscription: Subscription): Result<Long>

    /**
     * Rewrites the row with [Subscription.id] in place and returns a failure when the database
     * refused the write or the row is gone ([SubscriptionGoneException]), so the form can stay
     * open with an error (REQ-11).
     */
    suspend fun update(subscription: Subscription): Result<Unit>

    /**
     * Removes the row with [id] and returns a failure when the database refused the write or the
     * row is already gone ([SubscriptionGoneException]), so the form can stay open with an error
     * and the record stays stored (REQ-10).
     */
    suspend fun delete(id: Long): Result<Unit>
}

class RoomSubscriptionRepository(
    private val dao: SubscriptionDao,
) : SubscriptionRepository {

    override fun observeSubscriptions(): Flow<List<Subscription>> =
        dao.observeAll().map { rows -> rows.map(SubscriptionEntity::toDomain) }

    override suspend fun find(id: Long): Subscription? = dao.find(id)?.toDomain()

    override suspend fun add(subscription: Subscription): Result<Long> =
        try {
            Result.success(dao.insert(subscription.toEntity()))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Result.failure(error)
        }

    override suspend fun update(subscription: Subscription): Result<Unit> =
        try {
            val changed = dao.update(subscription.toEntity())
            if (changed == 0) {
                Result.failure(SubscriptionGoneException("no subscription with id ${subscription.id}"))
            } else {
                Result.success(Unit)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Result.failure(error)
        }

    override suspend fun delete(id: Long): Result<Unit> =
        try {
            val removed = dao.delete(id)
            if (removed == 0) {
                Result.failure(SubscriptionGoneException("no subscription with id $id"))
            } else {
                Result.success(Unit)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Result.failure(error)
        }
}
