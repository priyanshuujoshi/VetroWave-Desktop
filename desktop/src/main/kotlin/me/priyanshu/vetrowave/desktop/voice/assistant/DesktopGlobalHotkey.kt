package me.priyanshu.vetrowave.desktop.voice.assistant

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.LRESULT
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Windows global hotkey listener backed by JNA `RegisterHotKey`.
 * Defaults to `Ctrl+Alt+V` (configurable). Never uses a low-level Ctrl hook so normal
 * `Ctrl+click`, scrolling, and Ctrl shortcuts can never accidentally trigger Vio.
 * Zero CPU polling while idle (blocks inside kernel `GetMessage`).
 */
object DesktopGlobalHotkey {
    private const val HOTKEY_ID = 0x5657 // "VW"
    private const val WM_QUIT = 0x0012
    private const val MOD_ALT = 0x0001
    private const val MOD_CONTROL = 0x0002
    private const val MOD_SHIFT = 0x0004
    private const val MOD_NOREPEAT = 0x4000

    private interface WinUserExt : StdCallLibrary {
        fun RegisterHotKey(hWnd: Pointer?, id: Int, fsModifiers: Int, vk: Int): Boolean
        fun UnregisterHotKey(hWnd: Pointer?, id: Int): Boolean
        fun PostThreadMessageW(idThread: Int, msg: Int, wParam: Long, lParam: Long): Boolean

        companion object {
            val INSTANCE: WinUserExt = Native.load("user32", WinUserExt::class.java, W32APIOptions.DEFAULT_OPTIONS)
        }
    }

    data class ParsedHotkey(val modifiers: Int, val vk: Int, val display: String)

    @Volatile private var workerThread: Thread? = null
    @Volatile private var workerThreadId: Int = 0
    @Volatile private var activeCombo: String = ""
    @Volatile private var registered = false
    private val running = AtomicBoolean(false)

    val presets: List<String> = listOf(
        "CTRL+ALT+V",
        "CTRL+SPACE",
        "ALT+SPACE",
        "CTRL+SHIFT+V",
    )

    val blockedShortcuts: Set<String> = setOf(
        "CTRL+A", "CTRL+C", "CTRL+V", "CTRL+X", "CTRL+Z", "CTRL+S",
    )

    /** Returns true if a shortcut clashes with standard OS/editor shortcuts (Ctrl+A/C/V/X/Z/S). */
    fun isBlockedShortcut(raw: String): Boolean {
        val norm = raw.uppercase(Locale.ROOT).replace("CONTROL", "CTRL").trim()
        val parts = norm.split("+").map { it.trim() }.filter { it.isNotEmpty() }.sorted()
        val canonical = parts.joinToString("+")
        return canonical in blockedShortcuts.map {
            it.split("+").sorted().joinToString("+")
        }.toSet()
    }

    /** Formats a JVM AWT key press into a normalized combo string (e.g. "CTRL+SPACE"). */
    fun formatComboFromParts(ctrl: Boolean, alt: Boolean, shift: Boolean, keyName: String): String {
        val k = keyName.uppercase(Locale.ROOT).trim()
        if (k.isBlank() || k in setOf("CTRL", "CONTROL", "ALT", "SHIFT", "META", "WINDOWS")) return ""
        return buildList {
            if (ctrl) add("CTRL")
            if (alt) add("ALT")
            if (shift) add("SHIFT")
            add(k)
        }.joinToString("+")
    }

    fun parseCombo(raw: String): ParsedHotkey? {
        val norm = raw.uppercase(Locale.ROOT).trim()
        // Never allow bare/hold-Ctrl hotkeys — migrate any saved LONG_CTRL to CTRL+ALT+V.
        if (norm == "LONG_CTRL" || norm == "CTRL" || norm == "CONTROL") {
            return parseCombo("CTRL+ALT+V")
        }
        // Block common shortcuts that clash with copy/paste/select-all/undo/save/cut.
        if (isBlockedShortcut(norm)) return null
        val isHold = norm.startsWith("HOLD+")
        val body = if (isHold) norm.removePrefix("HOLD+") else norm
        val parts = body.split("+").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        var mods = MOD_NOREPEAT
        var vk = 0
        for (p in parts) {
            when (p) {
                "CTRL", "CONTROL" -> mods = mods or MOD_CONTROL
                "ALT" -> mods = mods or MOD_ALT
                "SHIFT" -> mods = mods or MOD_SHIFT
                "SPACE" -> vk = 0x20
                else -> {
                    if (p.length == 1 && p[0] in 'A'..'Z') vk = p[0].code
                    else if (p.length == 1 && p[0] in '0'..'9') vk = p[0].code
                    else if (p.startsWith("F") && p.drop(1).toIntOrNull() in 1..12) vk = 0x6F + p.drop(1).toInt()
                }
            }
        }
        if (vk == 0) return null
        val display = buildList {
            if (isHold) add("Hold")
            if ((mods and MOD_CONTROL) != 0) add("Ctrl")
            if ((mods and MOD_ALT) != 0) add("Alt")
            if ((mods and MOD_SHIFT) != 0) add("Shift")
            add(when (vk) { 0x20 -> "Space"; in 0x70..0x7B -> "F${vk - 0x6F}"; else -> vk.toChar().toString() })
        }.joinToString("+")
        return ParsedHotkey(mods, vk, display)
    }

    fun isWindows(): Boolean = System.getProperty("os.name").orEmpty().contains("win", ignoreCase = true)

    fun start(combo: String, onTriggered: () -> Unit): Boolean {
        if (!isWindows()) return false
        val parsed = parseCombo(combo) ?: return false
        if (running.get() && activeCombo.equals(combo, ignoreCase = true) && registered) return true
        stop()
        activeCombo = combo
        running.set(true)
        var ok = false
        val ready = java.util.concurrent.CountDownLatch(1)
        val t = Thread({
            workerThreadId = Kernel32.INSTANCE.GetCurrentThreadId()
            val didRegister = runCatching {
                WinUserExt.INSTANCE.RegisterHotKey(null, HOTKEY_ID, parsed.modifiers, parsed.vk)
            }.getOrDefault(false)
            registered = didRegister
            ok = didRegister
            ready.countDown()
            if (!didRegister) {
                DesktopAssistantSettings.log("Global hotkey ${parsed.display} unavailable (in use by another app)")
                running.set(false)
                return@Thread
            }
            DesktopAssistantSettings.log("Global hotkey registered: ${parsed.display}")
            val msg = WinUser.MSG()
            try {
                while (running.get()) {
                    val ret = User32.INSTANCE.GetMessage(msg, null, 0, 0)
                    if (ret <= 0) break
                    if (msg.message == WinUser.WM_HOTKEY && msg.wParam.toInt() == HOTKEY_ID) {
                        runCatching(onTriggered)
                    }
                }
            } finally {
                runCatching { WinUserExt.INSTANCE.UnregisterHotKey(null, HOTKEY_ID) }
                registered = false
                running.set(false)
                workerThreadId = 0
            }
        }, "vetrowave-global-hotkey").apply {
            isDaemon = true
            start()
        }
        workerThread = t
        ready.await(1, java.util.concurrent.TimeUnit.SECONDS)
        return ok
    }

    fun stop() {
        running.set(false)
        val tid = workerThreadId
        if (tid != 0 && isWindows()) {
            runCatching { WinUserExt.INSTANCE.PostThreadMessageW(tid, WM_QUIT, 0L, 0L) }
        }
        workerThread?.let { runCatching { it.join(400) } }
        workerThread = null
        registered = false
        activeCombo = ""
    }

    fun isRegistered(): Boolean = registered
}
