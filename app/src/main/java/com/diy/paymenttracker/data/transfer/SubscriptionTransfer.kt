package com.diy.paymenttracker.data.transfer

import androidx.room.withTransaction
import com.diy.paymenttracker.data.AppDatabase
import com.diy.paymenttracker.data.SubscriptionEntity
import com.diy.paymenttracker.data.toDomain
import com.diy.paymenttracker.data.toEntity
import com.diy.paymenttracker.domain.Subscription
import kotlin.coroutines.cancellation.CancellationException

/**
 * The whole subscription table, read in one go and replaced in one go.
 *
 * REQ-41 and REQ-42: [replaceAll] is a single Room transaction, so a write that fails after the
 * delete rolls back and the previous rows survive — an import can never leave half a file's data
 * beside half of what was there before.
 */
interface SubscriptionTransfer {

    suspend fun readAll(): List<Subscription>

    suspend fun replaceAll(subscriptions: List<Subscription>): Result<Unit>
}

class RoomSubscriptionTransfer(
    private val database: AppDatabase,
    private val dao: SubscriptionTransferDao,
) : SubscriptionTransfer {

    override suspend fun readAll(): List<Subscription> = dao.getAll().map { it.toDomain() }

    override suspend fun replaceAll(subscriptions: List<Subscription>): Result<Unit> = try {
        // Fresh ids: the format carries none, so every imported row is a new row (REQ-41).
        val rows: List<SubscriptionEntity> = subscriptions.map { it.toEntity().copy(id = 0L) }
        database.withTransaction {
            dao.deleteAll()
            dao.insertAll(rows)
        }
        Result.success(Unit)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        Result.failure(error)
    }
}
