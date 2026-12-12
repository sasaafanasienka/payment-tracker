package com.diy.paymenttracker.data.transfer

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The file seam over the picked document (REQ-36, REQ-38): what the picker returned is read back as
 * UTF-8, and a document too large to be a backup is refused instead of being pulled into memory.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AndroidJsonFileStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store = AndroidJsonFileStore(context.contentResolver)
    private val uri: Uri = Uri.parse("content://com.android.providers.downloads.documents/document/42")

    @Test
    fun `reads the document the picker returned as UTF-8`() {
        shadowOf(context.contentResolver).registerInputStream(
            uri,
            ByteArrayInputStream("""{"schemaVersion":1,"название":"Яндекс Плюс"}""".toByteArray()),
        )

        assertEquals(
            """{"schemaVersion":1,"название":"Яндекс Плюс"}""",
            store.read(uri.toString()).getOrThrow(),
        )
    }

    @Test
    fun `a document too large to be a backup is refused`() {
        val tooLarge = ByteArray(5 * 1024 * 1024 + 1) { ' '.code.toByte() }
        shadowOf(context.contentResolver).registerInputStream(uri, ByteArrayInputStream(tooLarge))

        val result = store.read(uri.toString())

        assertTrue(result.isFailure)
        assertEquals("файл слишком большой для импорта", result.exceptionOrNull()?.message)
    }

    @Test
    fun `an unreadable document is a failure, never an exception`() {
        val missing = Uri.parse("content://com.android.providers.downloads.documents/document/404")

        val result = store.read(missing.toString())

        assertTrue(result.isFailure)
    }

    @Test
    fun `writing an unwritable document is a failure, never an exception`() {
        val result = store.write("content://com.android.providers.downloads.documents/document/404", "{}")

        assertTrue(result.isFailure)
    }
}
