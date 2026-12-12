package com.diy.paymenttracker.testing

import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.util.Collections
import kotlin.concurrent.thread

/**
 * A one-shot HTTP server on a loopback port that records the request line and answers with a canned
 * status and body. It lets the FX client be exercised end to end with no network and no new test
 * dependency (REQ-26, INV-7).
 */
class StubHttpServer(
    private val status: Int = 200,
    private val body: String = "",
) : AutoCloseable {

    private val socket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))

    /** The request lines received, in order: `GET /path?query HTTP/1.1`. */
    val requests: MutableList<String> = Collections.synchronizedList(mutableListOf())

    private val worker = thread(isDaemon = true, name = "stub-fx-http") {
        runCatching {
            socket.accept().use { client ->
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.US_ASCII))
                requests += reader.readLine().orEmpty()
                while (true) {
                    val header = reader.readLine()
                    if (header.isNullOrEmpty()) break
                }
                val writer = BufferedWriter(OutputStreamWriter(client.getOutputStream(), Charsets.UTF_8))
                val bytes = body.toByteArray(Charsets.UTF_8)
                writer.write("HTTP/1.1 $status ${reason(status)}\r\n")
                writer.write("Content-Type: application/json; charset=utf-8\r\n")
                writer.write("Content-Length: ${bytes.size}\r\n")
                writer.write("Connection: close\r\n")
                writer.write("\r\n")
                writer.write(body)
                writer.flush()
            }
        }
    }

    /** The URL the client under test should target; its path is the real endpoint's path. */
    val endpoint: String
        get() = "http://127.0.0.1:${socket.localPort}/v2/rates"

    /** Waits for the first request line, so a test can assert the exact request that was sent. */
    fun awaitRequest(timeoutMillis: Long = 5_000): String {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (requests.isEmpty() && System.currentTimeMillis() < deadline) Thread.sleep(5)
        return requests.firstOrNull().orEmpty()
    }

    override fun close() {
        runCatching { socket.close() }
        worker.join(1_000)
    }

    private fun reason(status: Int): String = when (status) {
        200 -> "OK"
        422 -> "Unprocessable Entity"
        500 -> "Internal Server Error"
        else -> "Status"
    }
}
