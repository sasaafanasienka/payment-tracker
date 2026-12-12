package com.diy.paymenttracker.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diy.paymenttracker.data.transfer.BackupRepository
import com.diy.paymenttracker.data.transfer.JsonFileStore
import com.diy.paymenttracker.domain.Backup
import com.diy.paymenttracker.domain.RussianPlurals
import java.time.LocalDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A file the user picked and the app already read and validated, waiting for the confirmation of
 * REQ-39. Nothing has been written yet: the database is touched only by [BackupViewModel.confirmImport].
 */
data class PendingImport(
    val backup: Backup,
) {
    val subscriptionCount: Int
        get() = backup.subscriptions.size

    /** The confirmation's plain words: what will happen, and that it cannot be undone (REQ-39). */
    val question: String
        get() = "Импорт заменит все подписки и настройки: в файле " +
            "${RussianPlurals.subscriptions(subscriptionCount)}. " +
            "Вернуть прежние данные будет нельзя."
}

/** The two file rows of Настройки: what happened last, and an import awaiting confirmation. */
data class BackupUiState(
    val isBusy: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    val pendingImport: PendingImport? = null,
)

/**
 * Export and import as the Настройки screen drives them (REQ-35…REQ-45).
 *
 * Order matters and is the whole of REQ-40/REQ-41/REQ-42: export encodes and then writes; import
 * reads and parses, and only the user's confirmation replaces anything. A file that does not parse
 * never becomes a [PendingImport], so it can never be confirmed.
 */
class BackupViewModel(
    private val backup: BackupRepository,
    private val files: JsonFileStore,
    private val today: () -> LocalDate = LocalDate::now,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val _state = MutableStateFlow(BackupUiState())
    val state: StateFlow<BackupUiState> = _state.asStateFlow()

    /** The name the system picker proposes: `payment-tracker-backup-2026-12-12.json` (REQ-36). */
    fun suggestedFileName(): String = "payment-tracker-backup-${today()}.json"

    /** REQ-35, REQ-38: encode everything, then write exactly the document the user picked. */
    fun exportTo(uri: String) {
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, message = null, isError = false) }
            val exported = backup.export().getOrElse { error ->
                return@launch fail("Не удалось подготовить экспорт: ${reason(error)}")
            }
            withContext(io) { files.write(uri, exported.json) }.fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            isBusy = false,
                            isError = false,
                            message = "Экспортировано " +
                                RussianPlurals.subscriptions(exported.subscriptionCount),
                        )
                    }
                },
                onFailure = { error -> fail("Не удалось записать файл: ${reason(error)}") },
            )
        }
    }

    /** REQ-39, REQ-42: read and validate; only a valid document reaches the confirmation. */
    fun importFrom(uri: String) {
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, message = null, isError = false, pendingImport = null) }
            val text = withContext(io) { files.read(uri) }.getOrElse { error ->
                return@launch fail("Не удалось прочитать файл: ${reason(error)}")
            }
            val parsed = backup.parse(text).getOrElse { error ->
                return@launch fail(reason(error))
            }
            _state.update { it.copy(isBusy = false, pendingImport = PendingImport(parsed)) }
        }
    }

    /** REQ-41, REQ-45: replace every subscription and the base currency, then report the count. */
    fun confirmImport() {
        val pending = _state.value.pendingImport ?: return
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, pendingImport = null) }
            backup.replace(pending.backup).fold(
                onSuccess = { count ->
                    _state.update {
                        it.copy(
                            isBusy = false,
                            isError = false,
                            message = "Импортировано ${RussianPlurals.subscriptions(count)}",
                        )
                    }
                },
                onFailure = { error ->
                    fail("Не удалось заменить данные: ${reason(error)}")
                },
            )
        }
    }

    /** REQ-40: the user changed their mind, so nothing at all is written. */
    fun cancelImport() {
        _state.update {
            it.copy(pendingImport = null, isBusy = false, isError = false, message = "Импорт отменён")
        }
    }

    private fun fail(message: String) {
        _state.update { it.copy(isBusy = false, isError = true, message = message, pendingImport = null) }
    }

    /** A message a human can act on, never a class name alone. */
    private fun reason(error: Throwable): String {
        val message = error.message?.trim().orEmpty()
        return message.ifEmpty { error::class.simpleName ?: "неизвестная ошибка" }
    }
}
