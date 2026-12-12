package com.diy.paymenttracker.data.transfer

import com.diy.paymenttracker.data.settings.SettingsRepository
import com.diy.paymenttracker.domain.Backup
import java.time.Instant
import kotlin.coroutines.cancellation.CancellationException

/** The text of one export plus what it holds, so the screen can say how much was saved. */
data class ExportedBackup(
    val json: String,
    val subscriptionCount: Int,
    val baseCurrency: String,
)

/**
 * Export and import behind one seam, so the screens never see JSON text, a `ContentResolver` or a
 * Room transaction (REQ-35, REQ-41).
 *
 * The three steps are deliberately separate: [export] only reads, [parse] never touches storage, and
 * [replace] is the only writer. An import therefore validates the whole file before anything can be
 * lost (REQ-42), and it writes the base currency only after the subscriptions commit.
 */
interface BackupRepository {

    suspend fun export(): Result<ExportedBackup>

    /** Parses and validates, writing nothing (REQ-42). */
    fun parse(text: String): Result<Backup>

    /** Replaces every subscription and the base currency; returns how many rows were loaded. */
    suspend fun replace(backup: Backup): Result<Int>
}

class DefaultBackupRepository(
    private val transfer: SubscriptionTransfer,
    private val settings: SettingsRepository,
    private val clock: () -> Instant = Instant::now,
) : BackupRepository {

    override suspend fun export(): Result<ExportedBackup> = try {
        val subscriptions = transfer.readAll()
        val baseCurrency = settings.baseCurrency.value
        Result.success(
            ExportedBackup(
                json = BackupJson.encode(
                    baseCurrency = baseCurrency,
                    subscriptions = subscriptions,
                    exportedAt = clock(),
                ),
                subscriptionCount = subscriptions.size,
                baseCurrency = baseCurrency,
            ),
        )
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        Result.failure(error)
    }

    override fun parse(text: String): Result<Backup> = BackupJson.decode(text)

    override suspend fun replace(backup: Backup): Result<Int> {
        val replaced = transfer.replaceAll(backup.subscriptions)
        replaced.exceptionOrNull()?.let { return Result.failure(it) }
        // Only after the rows are safely in place: a failed replace leaves the old currency too.
        settings.setBaseCurrency(backup.baseCurrency)
        return Result.success(backup.subscriptions.size)
    }
}
