package com.diy.paymenttracker.data.transfer

import android.content.ContentResolver
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * The file half of export and import: the user picks a document with the system picker, and this
 * seam reads or writes exactly that document (REQ-36).
 *
 * Keeping it an interface means every failure path is a plain unit test, and the app touches no
 * storage it was not handed. No permission is involved: SAF grants access to the picked URI.
 */
interface JsonFileStore {

    fun read(uri: String): Result<String>

    fun write(uri: String, text: String): Result<Unit>
}

/**
 * Reads through the picked URI and refuses a document over [MAX_BYTES] rather than pulling an
 * accidental video into memory, and writes through `openOutputStream(uri, "wt")`, which truncates a
 * file the user chose to overwrite instead of leaving a longer previous document's tail behind. No
 * `Float`/`Double` is ever involved: the text is already encoded JSON (INV-1 holds in the file too).
 */
class AndroidJsonFileStore(
    private val resolver: ContentResolver,
) : JsonFileStore {

    override fun read(uri: String): Result<String> = try {
        val input = resolver.openInputStream(Uri.parse(uri)) ?: throw IOException(NO_ACCESS)
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(READ_CHUNK)
        input.use { stream ->
            while (true) {
                val read = stream.read(chunk)
                if (read < 0) break
                buffer.write(chunk, 0, read)
                if (buffer.size() > MAX_BYTES) throw IOException(TOO_LARGE)
            }
        }
        Result.success(buffer.toByteArray().toString(Charsets.UTF_8))
    } catch (error: Exception) {
        Result.failure(error)
    }

    override fun write(uri: String, text: String): Result<Unit> = try {
        resolver.openOutputStream(Uri.parse(uri), "wt")?.use { output ->
            output.write(text.toByteArray(Charsets.UTF_8))
            output.flush()
        } ?: throw IOException(NO_ACCESS)
        Result.success(Unit)
    } catch (error: Exception) {
        Result.failure(error)
    }

    private companion object {
        const val NO_ACCESS = "нет доступа к файлу"
        const val TOO_LARGE = "файл слишком большой для импорта"
        const val MAX_BYTES = 5 * 1024 * 1024
        const val READ_CHUNK = 8 * 1024
    }
}
