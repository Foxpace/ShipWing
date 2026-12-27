package com.tomasrepcik.shipwing.app

import android.util.Log
import com.tomasrepcik.shipwing.platform.AppLogger
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger
import net.zetetic.database.LogTarget
import androidx.work.Logger as WorkLogger
import net.zetetic.database.Logger as SqlCipherLogger
import org.koin.core.logger.Level as KoinLevel
import org.koin.core.logger.Logger as KoinLogger

// Discard third-party text, tags and exceptions at the boundary, even when debugging.
@Suppress("RestrictedApi")
internal object LibraryLogging {
    fun configure() {
        configureJavaLogging(Logger.getLogger(""))
        dependencies.level = if (AppLogger.isDebug) KoinLevel.DEBUG else KoinLevel.WARNING
        SqlCipherLogger.setTarget(database)
        // WorkManager 2.12 installs its first logger before reading its configuration.
        WorkLogger.setLogger(backgroundWork)
    }

    internal fun configureJavaLogging(root: Logger) {
        root.level = if (AppLogger.isDebug) Level.ALL else Level.WARNING
        root.handlers.forEach(root::removeHandler)
        root.addHandler(object : Handler() {
            override fun publish(record: LogRecord) {
                val level = record.level.intValue()
                val priority = when {
                    level >= Level.SEVERE.intValue() -> Log.ERROR
                    level >= Level.WARNING.intValue() -> Log.WARN
                    level >= Level.INFO.intValue() -> Log.INFO
                    level >= Level.FINE.intValue() -> Log.DEBUG
                    else -> Log.VERBOSE
                }
                AppLogger.library(priority, "Java library", record.thrown)
            }

            override fun flush() = Unit
            override fun close() = Unit
        })
    }

    val dependencies = object : KoinLogger(KoinLevel.DEBUG) {
        override fun display(level: KoinLevel, msg: String) {
            val priority = when (level) {
                KoinLevel.DEBUG -> Log.DEBUG
                KoinLevel.INFO -> Log.INFO
                KoinLevel.WARNING -> Log.WARN
                KoinLevel.ERROR -> Log.ERROR
                KoinLevel.NONE -> return
            }
            AppLogger.library(priority, "Koin", null)
        }
    }

    val database = object : LogTarget {
        override fun isLoggable(tag: String, priority: Int) = priority in AppLogger.minimumLevel..Log.ERROR

        override fun log(priority: Int, tag: String, message: String?, throwable: Throwable?) {
            AppLogger.library(priority, "SQLCipher", throwable)
        }
    }

    val backgroundWork = object : WorkLogger(AppLogger.minimumLevel) {
        override fun verbose(tag: String, message: String) = AppLogger.library(Log.VERBOSE, "WorkManager", null)
        override fun debug(tag: String, message: String) = AppLogger.library(Log.DEBUG, "WorkManager", null)
        override fun info(tag: String, message: String) = AppLogger.library(Log.INFO, "WorkManager", null)
        override fun warning(tag: String, message: String) = AppLogger.library(Log.WARN, "WorkManager", null)
        override fun error(tag: String, message: String) = AppLogger.library(Log.ERROR, "WorkManager", null)

        override fun verbose(tag: String, message: String, throwable: Throwable) =
            AppLogger.library(Log.VERBOSE, "WorkManager", throwable)
        override fun debug(tag: String, message: String, throwable: Throwable) =
            AppLogger.library(Log.DEBUG, "WorkManager", throwable)
        override fun info(tag: String, message: String, throwable: Throwable) =
            AppLogger.library(Log.INFO, "WorkManager", throwable)
        override fun warning(tag: String, message: String, throwable: Throwable) =
            AppLogger.library(Log.WARN, "WorkManager", throwable)
        override fun error(tag: String, message: String, throwable: Throwable) =
            AppLogger.library(Log.ERROR, "WorkManager", throwable)
    }
}
