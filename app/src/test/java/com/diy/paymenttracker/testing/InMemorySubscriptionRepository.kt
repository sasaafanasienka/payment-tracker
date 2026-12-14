package com.diy.paymenttracker.testing

import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.domain.Subscription
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A repository with the same contract as the Room one — an observable row list, a one-shot read,
 * an insert that assigns an id, and an in-place update that fails on a missing row — without a
 * database. It lets the edit story's tests drive the real ViewModel and the real Compose tree while
 * the persistence tests keep proving the Room side.
 *
 * [failUpdates] makes the update path refuse the write, which is how REQ-11 is exercised.
 */
class InMemorySubscriptionRepository(
    initial: List<Subscription> = emptyList(),
) : SubscriptionRepository {

    private val rows = MutableStateFlow(initial)
    private var nextId: Long = (initial.maxOfOrNull { it.id } ?: 0L) + 1L

    var addCalls: Int = 0
        private set
    var updateCalls: Int = 0
        private set

    /** Set to true to simulate a database that refuses every edit. */
    var failUpdates: Boolean = false

    /** The stored rows as they are right now. */
    val stored: List<Subscription>
        get() = rows.value

    override fun observeSubscriptions(): Flow<List<Subscription>> = rows.asStateFlow()

    override suspend fun find(id: Long): Subscription? = rows.value.firstOrNull { it.id == id }

    override suspend fun add(subscription: Subscription): Result<Long> {
        addCalls += 1
        val id = nextId
        nextId += 1L
        rows.value = rows.value + subscription.copy(id = id)
        return Result.success(id)
    }

    override suspend fun update(subscription: Subscription): Result<Unit> {
        updateCalls += 1
        if (failUpdates) {
            return Result.failure(IllegalStateException("database refused the write"))
        }
        val index = rows.value.indexOfFirst { it.id == subscription.id }
        if (index < 0) {
            return Result.failure(NoSuchElementException("no subscription with id ${subscription.id}"))
        }
        rows.value = rows.value.toMutableList().also { it[index] = subscription }
        return Result.success(Unit)
    }
}
