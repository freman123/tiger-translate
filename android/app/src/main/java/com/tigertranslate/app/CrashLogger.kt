package com.tigertranslate.app

import android.content.Context
import android.os.Process
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

/**
 * Persists crash information so a failure can be diagnosed without a USB cable.
 *
 * Two sources:
 *  - Java uncaught exceptions are written verbatim.
 *  - A session marker detects *native* crashes (SIGSEGV / OOM kill) that Java cannot catch:
 *    if the previous run was still in the "running" state when the app started again,
 *    the process died without shutting down.
 */
object CrashLogger {

    private const val CRASH_FILE = "crash_log.txt"
    private const val MARK_FILE = "session.state"
    private const val MAX_BYTES = 160_000L

    fun install(context: Context) {
        val app = context.applicationContext
        try {
            val marker = File(app.filesDir, MARK_FILE)
            if (marker.exists()) {
                val last = marker.readText().trim()
                if (last.endsWith("|running")) {
                    append(File(app.filesDir, CRASH_FILE), buildString {
                        append("\n=== ").append(now()).append(" 上一次运行异常结束（疑似闪退或被系统终止） ===\n")
                        append("最后状态：").append(last).append('\n')
                    })
                }
            }
            marker.writeText("${now()}|running")
        } catch (_: Throwable) {
        }

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                append(File(app.filesDir, CRASH_FILE), buildString {
                    append("\n=== ").append(now()).append(" 线程 ").append(thread.name).append(" 未捕获异常 ===\n")
                    append(Log.getStackTraceString(error)).append('\n')
                })
                File(app.filesDir, MARK_FILE).writeText("${now()}|crashed")
            } catch (_: Throwable) {
            }
            if (previous != null) {
                previous.uncaughtException(thread, error)
            } else {
                Process.killProcess(Process.myPid())
                exitProcess(10)
            }
        }
    }

    fun mark(context: Context, state: String) {
        try {
            File(context.applicationContext.filesDir, MARK_FILE).writeText("${now()}|$state")
        } catch (_: Throwable) {
        }
    }

    fun read(context: Context): String = runCatching {
        val file = File(context.applicationContext.filesDir, CRASH_FILE)
        if (file.exists()) file.readText().takeLast(8000) else "（暂无崩溃记录）"
    }.getOrDefault("（读取崩溃记录失败）")

    fun clear(context: Context) {
        runCatching { File(context.applicationContext.filesDir, CRASH_FILE).delete() }
    }

    private fun append(file: File, text: String) {
        if (file.length() > MAX_BYTES) file.delete()
        file.appendText(text)
    }

    private fun now(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
}
