package io.github.dawncraft.desktopaddons.wallpaper.script

import com.dokar.quickjs.binding.define
import io.github.dawncraft.desktopaddons.util.QuickJsSandbox
import io.github.dawncraft.desktopaddons.util.ScriptSandboxConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.Closeable
import java.util.Calendar
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

data class WallpaperScriptStatus(
    val active: Boolean = false,
    val error: String? = null,
    val logs: List<String> = emptyList(),
)

sealed interface ScriptCommand {
    val itemId: String

    data class SetItemPosition(override val itemId: String, val x: Float, val y: Float, val z: Float) : ScriptCommand
    data class SetItemRotation(override val itemId: String, val rx: Float, val ry: Float, val rz: Float) : ScriptCommand
    data class SetItemScale(override val itemId: String, val scale: Float) : ScriptCommand
    data class SetItemVisible(override val itemId: String, val visible: Boolean) : ScriptCommand
    data class SetNodeTransform(
        override val itemId: String,
        val nodeName: String,
        val x: Float,
        val y: Float,
        val z: Float,
        val rx: Float,
        val ry: Float,
        val rz: Float,
        val scale: Float,
    ) : ScriptCommand
    data class SetNodeVisible(override val itemId: String, val nodeName: String, val visible: Boolean) : ScriptCommand
    data class SetNodeOpacity(override val itemId: String, val nodeName: String, val alpha: Float) : ScriptCommand
    data class PlayAnimation(override val itemId: String, val trackIndex: Int, val loop: Boolean) : ScriptCommand
}

class WallpaperScriptHost(
    script: String,
    private val onStatusChanged: ((WallpaperScriptStatus) -> Unit)? = null,
) : Closeable {
    private val commands = ConcurrentLinkedQueue<ScriptCommand>()
    private val tickBusy = AtomicBoolean(false)
    private val initialized = AtomicBoolean(false)
    private val closed = AtomicBoolean(false)
    private val calendar = Calendar.getInstance()

    @Volatile
    private var paused = false

    @Volatile
    var handlesTouch: Boolean = false
        private set

    private var elapsedSec = 0.0
    private var sandbox: QuickJsSandbox? = null
    private val _status = MutableStateFlow(WallpaperScriptStatus())
    val status: StateFlow<WallpaperScriptStatus> = _status.asStateFlow()

    init {
        val trimmed = script.trim()
        if (trimmed.isNotEmpty()) {
            startSandbox(trimmed)
        }
    }

    private fun startSandbox(scriptCode: String) {
        val sb = QuickJsSandbox(
            config = ScriptSandboxConfig(
                name = "WallpaperScript",
                memoryLimitBytes = 8L * 1024L * 1024L,
                defaultTimeoutMillis = 80L,
            ),
            onLog = { publishStatus() },
        ) {
            define("scene") {
                function("setItemPosition") { args ->
                    val id = args.str(0) ?: return@function Unit
                    commands.add(ScriptCommand.SetItemPosition(id, args.flt(1), args.flt(2), args.flt(3)))
                }
                function("setItemRotation") { args ->
                    val id = args.str(0) ?: return@function Unit
                    commands.add(ScriptCommand.SetItemRotation(id, args.flt(1), args.flt(2), args.flt(3)))
                }
                function("setItemScale") { args ->
                    val id = args.str(0) ?: return@function Unit
                    commands.add(ScriptCommand.SetItemScale(id, args.flt(1, 1f)))
                }
                function("setItemVisible") { args ->
                    val id = args.str(0) ?: return@function Unit
                    commands.add(ScriptCommand.SetItemVisible(id, args.bool(1, true)))
                }
                function("setNodeTransform") { args ->
                    val itemId = args.str(0) ?: return@function Unit
                    val nodeName = args.str(1) ?: return@function Unit
                    commands.add(
                        ScriptCommand.SetNodeTransform(
                            itemId = itemId,
                            nodeName = nodeName,
                            x = args.flt(2),
                            y = args.flt(3),
                            z = args.flt(4),
                            rx = args.flt(5),
                            ry = args.flt(6),
                            rz = args.flt(7),
                            scale = args.flt(8, 1f),
                        ),
                    )
                }
                function("setNodeVisible") { args ->
                    val itemId = args.str(0) ?: return@function Unit
                    val nodeName = args.str(1) ?: return@function Unit
                    commands.add(ScriptCommand.SetNodeVisible(itemId, nodeName, args.bool(2, true)))
                }
                function("setNodeOpacity") { args ->
                    val itemId = args.str(0) ?: return@function Unit
                    val nodeName = args.str(1) ?: return@function Unit
                    commands.add(ScriptCommand.SetNodeOpacity(itemId, nodeName, args.flt(2, 1f).coerceIn(0f, 1f)))
                }
                function("playAnimation") { args ->
                    val itemId = args.str(0) ?: return@function Unit
                    commands.add(ScriptCommand.PlayAnimation(itemId, args.int(1, 0), args.bool(2, true)))
                }
                function("log") { args ->
                    val text = args.joinToString(" ") { it?.toString() ?: "null" }
                    sandbox?.appendCustomLog(text)
                }
            }
        }
        sandbox = sb
        sb.scope.launch {
            try {
                sb.evaluateUnit(scriptCode, timeoutMillis = 400L)
                sb.evaluateUnit(BRIDGE_JS, timeoutMillis = 100L)
                handlesTouch = sb.evaluateString("typeof onTouch === 'function' ? '1' : '0'", 50L) == "1"
                sb.evaluateUnit("if (typeof onInit === 'function') onInit(scene);", timeoutMillis = 250L)
                initialized.set(true)
                publishStatus(error = null)
            } catch (t: Throwable) {
                publishStatus(error = t.message ?: t.javaClass.simpleName)
            }
        }
    }

    fun setPaused(pause: Boolean) {
        paused = pause
    }

    fun dispatchFrame(dtSec: Float, width: Int, height: Int) {
        if (paused || closed.get() || !initialized.get()) return
        val sb = sandbox ?: return
        if (!tickBusy.compareAndSet(false, true)) return
        elapsedSec += dtSec.toDouble()
        calendar.timeInMillis = System.currentTimeMillis()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        val second = calendar.get(Calendar.SECOND)
        val elapsed = elapsedSec
        sb.scope.launch {
            try {
                sb.evaluateUnit("__dawnTick($dtSec, $elapsed, $hour, $minute, $second, $width, $height);", timeoutMillis = 60L)
            } catch (t: Throwable) {
                publishStatus(error = t.message ?: t.javaClass.simpleName)
            } finally {
                tickBusy.set(false)
            }
        }
    }

    fun dispatchTouch(action: String, nx: Float, ny: Float, dx: Float, dy: Float) {
        if (closed.get() || !initialized.get()) return
        val sb = sandbox ?: return
        sb.scope.launch {
            try {
                sb.evaluateUnit("__dawnTouch('$action', $nx, $ny, $dx, $dy);", timeoutMillis = 60L)
            } catch (t: Throwable) {
                publishStatus(error = t.message ?: t.javaClass.simpleName)
            }
        }
    }

    fun dispatchScroll(xOffset: Float) {
        if (closed.get() || !initialized.get()) return
        val sb = sandbox ?: return
        sb.scope.launch {
            try {
                sb.evaluateUnit("__dawnScroll($xOffset);", timeoutMillis = 60L)
            } catch (t: Throwable) {
                publishStatus(error = t.message ?: t.javaClass.simpleName)
            }
        }
    }

    inline fun drainCommands(action: (ScriptCommand) -> Unit) {
        while (true) {
            val cmd = pollCommand() ?: break
            action(cmd)
        }
    }

    fun pollCommand(): ScriptCommand? = commands.poll()

    private fun publishStatus(error: String? = _status.value.error) {
        val next = WallpaperScriptStatus(
            active = initialized.get() && !closed.get(),
            error = error,
            logs = sandbox?.snapshotLogs().orEmpty(),
        )
        _status.value = next
        onStatusChanged?.invoke(next)
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        commands.clear()
        sandbox?.close()
        sandbox = null
    }

    companion object {
        private val BRIDGE_JS = """
            function __dawnTick(dt, elapsed, hour, minute, second, width, height) {
                if (typeof onResize === 'function' && (width !== __dawnTick.width || height !== __dawnTick.height)) {
                    __dawnTick.width = width;
                    __dawnTick.height = height;
                    onResize(width, height);
                }
                if (typeof onUpdate === 'function') {
                    onUpdate(dt, { elapsed: elapsed, hour: hour, minute: minute, second: second });
                }
            }
            function __dawnTouch(action, nx, ny, dx, dy) {
                if (typeof onTouch === 'function') {
                    onTouch(action, nx, ny, dx, dy);
                }
            }
            function __dawnScroll(xOffset) {
                if (typeof onScroll === 'function') {
                    onScroll(xOffset);
                }
            }
        """.trimIndent()
    }
}

private fun Array<Any?>.str(index: Int): String? = getOrNull(index)?.toString()

private fun Array<Any?>.flt(index: Int, default: Float = 0f): Float =
    (getOrNull(index) as? Number)?.toFloat() ?: default

private fun Array<Any?>.int(index: Int, default: Int = 0): Int =
    (getOrNull(index) as? Number)?.toInt() ?: default

private fun Array<Any?>.bool(index: Int, default: Boolean = false): Boolean =
    (getOrNull(index) as? Boolean) ?: default
