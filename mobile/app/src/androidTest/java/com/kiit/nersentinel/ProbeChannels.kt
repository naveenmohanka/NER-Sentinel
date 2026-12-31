package com.kiit.nersentinel

import android.os.SystemClock
import java.io.Closeable
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

internal interface ProbeChannel : Closeable {
    fun receive(): String?
    fun reply(value: String)
}

internal class SocketProbeChannel(port: Int) : ProbeChannel {
    private val socket = Socket().apply {
        connect(InetSocketAddress("127.0.0.1", port), 5000)
        soTimeout = 1500000
    }
    private val input = socket.getInputStream().bufferedReader()
    private val output = socket.getOutputStream().bufferedWriter()
    override fun receive() = input.readLine()
    override fun reply(value: String) {
        output.write(value)
        output.newLine()
        output.flush()
    }
    override fun close() = socket.close()
}

// The host creates a fresh private, non-backed-up directory for exactly one run.
// Token replies are consumed and removed by the authorized adb run-as client.
internal class PrivateProbeChannel(private val directory: File) : ProbeChannel {
    private var incoming = 0
    private var outgoing = 0

    override fun receive(): String? {
        val path = File(directory, "command-" + incoming++)
        val deadline = SystemClock.elapsedRealtime() + 1500000L
        do {
            if (!directory.isDirectory) return null
            if (path.isFile) {
                val text = path.readText(Charsets.US_ASCII).trim()
                path.delete()
                return text
            }
            SystemClock.sleep(100L)
        } while (SystemClock.elapsedRealtime() < deadline)
        return null
    }

    override fun reply(value: String) {
        val path = File(directory, "reply-" + outgoing++)
        val tmp = File(directory, path.name + ".tmp")
        tmp.writeText(value + "\n", Charsets.US_ASCII)
        check(tmp.renameTo(path)) { "Probe response could not be committed" }
    }

    // Do not remove a final response before the host has consumed it.
    override fun close() = Unit
}
