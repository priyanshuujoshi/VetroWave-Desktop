package me.priyanshu.vetrowave.desktop.ui

import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Windows System Media Transport Controls (WinRT SMTC) bridge for VetroWave Desktop.
 *
 * Publishes live track metadata, high-resolution artwork URI, play/pause status, and
 * timeline position to Windows Shell (volume flyout, lock screen, media keys) and
 * third-party shells such as WacOS Dynamic Island via bundled `vetrowave_smtc.dll`.
 */
object DesktopWindowsMedia {

    private val started = AtomicBoolean(false)
    private val shutdownHookAdded = AtomicBoolean(false)

    @Volatile
    private var controller: Controller? = null

    class Controller(
        val onPlay: () -> Unit,
        val onPause: () -> Unit,
        val onNext: () -> Unit,
        val onPrevious: () -> Unit,
        val onStop: () -> Unit,
    )

    private val isWindows: Boolean =
        System.getProperty("os.name").orEmpty().contains("Windows", ignoreCase = true)

    private val available: Boolean by lazy {
        if (!isWindows) return@lazy false
        runCatching { loadBundledLibrary() }.isSuccess
    }

    private fun loadBundledLibrary() {
        val resourcePath = "/native/win-x86_64/vetrowave_smtc.dll"
        val stream = DesktopWindowsMedia::class.java.getResourceAsStream(resourcePath)
            ?: error("Missing bundled SMTC library: $resourcePath")
        val targetDir = File(System.getProperty("user.home"), ".vetrowave/native").apply { mkdirs() }
        val targetFile = File(targetDir, "vetrowave_smtc.dll")
        val bytes = stream.use { it.readBytes() }
        if (!targetFile.exists() || targetFile.length() != bytes.size.toLong()) {
            targetFile.writeBytes(bytes)
        }
        System.load(targetFile.absolutePath)
    }

    fun start(controller: Controller) {
        this.controller = controller
        if (!available || !started.compareAndSet(false, true)) return
        if (!nativeStart()) {
            started.set(false)
            return
        }
        if (shutdownHookAdded.compareAndSet(false, true)) {
            Runtime.getRuntime().addShutdownHook(Thread(::stop, "vetrowave-smtc-stop"))
        }
    }

    fun stop() {
        if (!started.compareAndSet(true, false)) return
        controller = null
        runCatching { nativeStop() }
    }

    fun publish(
        song: Song?,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
    ) {
        if (!started.get()) return
        val artUrl = song?.let { s ->
            s.artworkAt(544)?.takeIf { it.isNotBlank() } ?: s.thumbnailUrl
        }.orEmpty()
        runCatching {
            nativeUpdate(
                song?.title.orEmpty(),
                song?.artist.orEmpty(),
                song?.albumName.orEmpty(),
                artUrl,
                isPlaying && song != null,
                positionMs.coerceAtLeast(0L),
                durationMs.coerceAtLeast(0L),
            )
        }
    }

    @JvmStatic
    fun onButton(button: Int) {
        val target = controller ?: return
        when (button) {
            BUTTON_PLAY -> target.onPlay()
            BUTTON_PAUSE -> target.onPause()
            BUTTON_NEXT -> target.onNext()
            BUTTON_PREVIOUS -> target.onPrevious()
            BUTTON_STOP -> target.onStop()
        }
    }

    private external fun nativeStart(): Boolean
    private external fun nativeStop()
    private external fun nativeUpdate(
        title: String,
        artist: String,
        album: String,
        art: String,
        playing: Boolean,
        positionMs: Long,
        durationMs: Long,
    )

    private const val BUTTON_PLAY = 0
    private const val BUTTON_PAUSE = 1
    private const val BUTTON_NEXT = 2
    private const val BUTTON_PREVIOUS = 3
    private const val BUTTON_STOP = 4
}
