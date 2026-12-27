package io.github.dawncraft.desktopaddons.util

import android.util.Log
import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.define
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.io.Closeable
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class ScriptSandboxConfig(
    val name: String = "QuickJsSandbox",
    val memoryLimitBytes: Long = 8L * 1024L * 1024L,
    val maxStackSizeBytes: Long = 256L * 1024L,
    val defaultTimeoutMillis: Long = 200L,
    val maxLogEntries: Int = 32,
)

class QuickJsSandbox(
    private val config: ScriptSandboxConfig = ScriptSandboxConfig(),
    private val onLog: ((String) -> Unit)? = null,
    private val configureBindings: QuickJs.() -> Unit = {},
) : Closeable {
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, config.name).apply { isDaemon = true }
    }
    val dispatcher: CoroutineDispatcher = executor.asCoroutineDispatcher()
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher)
    private val closed = AtomicBoolean(false)
    private val logBuffer = ArrayDeque<String>()

    val quickJs: QuickJs = QuickJs.create(dispatcher).apply {
        memoryLimit = config.memoryLimitBytes
        maxStackSize = config.maxStackSizeBytes
        evaluationTimeoutMillis = config.defaultTimeoutMillis
        define("console") {
            function("log") { args -> appendLog("LOG", args) }
            function("warn") { args -> appendLog("WARN", args) }
            function("error") { args -> appendLog("ERR", args) }
        }
        configureBindings()
    }

    val isClosed: Boolean get() = closed.get()

    fun snapshotLogs(): List<String> = synchronized(logBuffer) { logBuffer.toList() }

    fun appendCustomLog(message: String) {
        synchronized(logBuffer) {
            if (logBuffer.size >= config.maxLogEntries) logBuffer.removeFirst()
            logBuffer.addLast(message)
        }
        Log.d(config.name, message)
        onLog?.invoke(message)
    }

    private fun appendLog(level: String, args: Array<Any?>) {
        val text = args.joinToString(" ") { it?.toString() ?: "null" }
        appendCustomLog("[$level] $text")
    }

    suspend fun evaluateUnit(code: String, timeoutMillis: Long = config.defaultTimeoutMillis) {
        if (closed.get()) return
        quickJs.evaluationTimeoutMillis = timeoutMillis
        quickJs.evaluate<Any?>(code)
    }

    suspend fun evaluateString(code: String, timeoutMillis: Long = config.defaultTimeoutMillis): String? {
        if (closed.get()) return null
        quickJs.evaluationTimeoutMillis = timeoutMillis
        return quickJs.evaluate<Any?>(code)?.toString()
    }

    fun evaluateBlocking(code: String, timeoutMillis: Long = config.defaultTimeoutMillis): Any? {
        if (closed.get()) return null
        return runBlocking(dispatcher) {
            quickJs.evaluationTimeoutMillis = timeoutMillis
            quickJs.evaluate<Any?>(code)
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        try { quickJs.interruptEvaluation() } catch (_: Throwable) {}
        scope.cancel()
        try {
            executor.execute {
                try { quickJs.close() } catch (_: Throwable) {}
            }
        } catch (_: Throwable) {
            try { quickJs.close() } catch (_: Throwable) {}
        }
        executor.shutdown()
    }
}
