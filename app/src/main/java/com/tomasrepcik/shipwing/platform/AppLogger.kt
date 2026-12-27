package com.tomasrepcik.shipwing.platform

import android.util.Log
import java.util.concurrent.ConcurrentHashMap

internal object AppLogger {
    private const val TAG = "ShipWing"
    private val lastLibraryLevel = ConcurrentHashMap<String, Int>()
    private var output: (Int, String) -> Unit = { _, _ -> }

    var isDebug = false
        private set

    val minimumLevel: Int get() = if (isDebug) Log.VERBOSE else Log.WARN

    fun configure(debug: Boolean, write: (Int, String) -> Unit = ::logcat) {
        isDebug = debug
        lastLibraryLevel.clear()
        output = write
    }

    // Keep the message literal and pass runtime values separately for safe formatting.
    fun v(message: Any?, vararg details: Any?) = log(Log.VERBOSE, message, details)
    fun d(message: Any?, vararg details: Any?) = log(Log.DEBUG, message, details)
    fun i(message: Any?, vararg details: Any?) = log(Log.INFO, message, details)
    fun w(message: Any?, vararg details: Any?) = log(Log.WARN, message, details)
    fun e(message: Any?, vararg details: Any?) = log(Log.ERROR, message, details)

    fun library(priority: Int, source: String, failure: Throwable?) {
        if (priority !in minimumLevel..Log.ERROR) return
        val repeated = lastLibraryLevel.put(source, priority) == priority
        if (repeated && priority < Log.WARN) return
        val details = failure?.safeDescription() ?: "Message redacted"
        output(priority, "$source — $details")
    }

    private fun log(priority: Int, message: Any?, details: Array<out Any?>) {
        if (priority < minimumLevel) return
        val text = message as? String ?: message.safeDescription()
        val line = if (details.isEmpty()) text else details.joinToString(prefix = "$text ") { it.safeDescription() }
        output(priority, line)
    }

    private fun logcat(priority: Int, message: String) {
        Log.println(priority, TAG, message)
    }
}

// Arbitrary toString() implementations can reveal tokens, SQL, file paths or account data.
private fun Any?.safeDescription(): String = when (this) {
    null -> "null"
    is Throwable -> describeFailure()
    is DiagnosticIssue -> message()
    is AppError -> toDiagnosticIssue().message()
    is AppResult.Failure -> error.toDiagnosticIssue().message()
    is AppResult.Success<*> -> "Success(${value.safeDescription()})"
    is Boolean, is Int, is Long -> toString()
    is Enum<*> -> name
    is Collection<*> -> "Collection(size=$size)"
    is Map<*, *> -> "Map(size=$size)"
    else -> javaClass.simpleName.ifBlank { "Object" }
}

private fun Throwable.describeFailure(): String {
    val frame = stackTrace.firstOrNull { it.className.startsWith("com.tomasrepcik.shipwing.") }
    return if (frame == null) javaClass.simpleName else "${javaClass.simpleName} at $frame"
}
