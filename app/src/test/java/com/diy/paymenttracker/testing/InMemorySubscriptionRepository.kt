package com.diy.paymenttracker.testing

import com.diy.paymenttracker.data.SubscriptionGoneException
import com.diy.paymenttracker.data.SubscriptionRepository
import com.diy.paymenttracker.domain.Subscription
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A repository with the same contract as the Room one — an observable row list, a one-shot read,
 * an insert that assigns an id, an in-place update, and an id-based delete — without a database. It
 * lets the edit and delete stories' tests drive the real ViewModel and the real Compose tree while
 * the persistence tests keep proving the Room side.
 *
 * [failUpdates] and [failDeletes] make those paths refuse the write, which is how REQ-11 of the
 * editing story and REQ-10 of the delete story are exercised.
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
    var deleteCalls: Int = 0
        private set

    /** Set to true to simulate a database that refuses every edit. */
    var failUpdates: Boolean = false

    /** Set to true to simulate a database that refuses every delete. */
    var failDeletes: Boolean = false

    /** Set to true to simulate a database that refuses the form's initial read. */
    var failFinds: Boolean = false

    /** The stored rows as they are right now. */
    val stored: List<Subscription>
        get() = rows.value

    override fun observeSubscriptions(): Flow<List<Subscription>> = rows.asStateFlow()

    override suspend fun find(id: Long): Subscription? {
        if (failFinds) throw IllegalStateException("database refused the read")
        return rows.value.firstOrNull { it.id == id }
    }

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
            return Result.failure(SubscriptionGoneException("no subscription with id ${subscription.id}"))
        }
        rows.value = rows.value.toMutableList().also { it[index] = subscription }
        return Result.success(Unit)
    }

    override suspend fun delete(id: Long): Result<Unit> {
        deleteCalls += 1
        if (failDeletes) {
            return Result.failure(IllegalStateException("database refused the write"))
        }
        val index = rows.value.indexOfFirst { it.id == id }
        if (index < 0) {
            return Result.failure(SubscriptionGoneException("no subscription with id $id"))
        }
        rows.value = rows.value.toMutableList().also { it.removeAt(index) }
        return Result.success(Unit)
    }
}
