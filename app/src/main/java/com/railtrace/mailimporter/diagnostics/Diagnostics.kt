package com.railtrace.mailimporter.diagnostics

import android.content.Context
import java.io.File
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList

class Diagnostics(private val context: Context) {
    private val entries = CopyOnWriteArrayList<String>()
    private val logFile = File(context.filesDir, "diagnostics/runtime.log")
    private val fileLock = Any()

    init {
        logFile.parentFile?.mkdirs()
        logFile.writeText("")
    }

    fun info(event: String, values: Map<String, Any?> = emptyMap()) {
        add("INFO", event, values)
    }

    fun error(event: String, error: Throwable, values: Map<String, Any?> = emptyMap()) {
        add(
            "ERROR",
            event,
            values + ("errorType" to error::class.java.simpleName) +
                ("error" to sanitize(error.message.orEmpty())),
        )
    }

    private fun add(level: String, event: String, values: Map<String, Any?>) {
        val payload = values.entries.joinToString(",", "{", "}") { (key, value) ->
            "\"${sanitizeKey(key)}\":\"${sanitize(value?.toString().orEmpty())}\""
        }
        val line = "[${Instant.now()}] $level ${sanitizeKey(event)} $payload"
        entries += line
        while (entries.size > 1000) entries.removeAt(0)
        synchronized(fileLock) {
            logFile.appendText("$line\n")
        }
    }

    private fun sanitizeKey(value: String): String = value
        .replace(Regex("""[^A-Za-z0-9_./-]"""), "_")
        .take(80)

    private fun sanitize(value: String): String = value
        .replace(Regex("""[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}"""), "***@***")
        .replace(
            Regex("""\b(?=[A-Za-z0-9]{8,32}\b)(?=[A-Za-z0-9]*[A-Za-z])(?=[A-Za-z0-9]*\d)[A-Za-z0-9]+\b"""),
            "***",
        )
        .replace('\n', ' ')
        .take(300)
}
