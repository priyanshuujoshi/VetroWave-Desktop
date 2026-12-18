package me.priyanshu.vetrowave.desktop.tray

import java.awt.EventQueue
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.image.BufferedImage
import java.io.InputStream
import javax.imageio.ImageIO
import javax.swing.SwingUtilities

/**
 * Windows/Desktop system tray host so closing the window minimizes VetroWave
 * cleanly to the background (keeping playback, SMTC/WacOS, and LAN Connect alive)
 * and restores the main window immediately on click.
 */
object DesktopTrayManager {

    private val lock = Any()
    private var icon: TrayIcon? = null
    private var cachedImage: BufferedImage? = null
    private var currentLogoResource: String = "logo_minimal.png"
    private var trackTitle: String? = null
    private var playingState: Boolean = false

    private var onRestore: () -> Unit = {}
    private var onRequestTrayPopup: (Int, Int) -> Unit = { _, _ -> }
    private var onPlayPause: () -> Unit = {}
    private var onNext: () -> Unit = {}
    private var onPrevious: () -> Unit = {}
    private var onOpenSettings: () -> Unit = {}
    private var onQuit: () -> Unit = {}

    fun isSupported(): Boolean = runCatching { SystemTray.isSupported() }.getOrDefault(false)

    fun start(
        logoResource: String = "logo_minimal.png",
        onRestore: () -> Unit,
        onRequestTrayPopup: (Int, Int) -> Unit = { _, _ -> },
        onPlayPause: () -> Unit,
        onNext: () -> Unit,
        onPrevious: () -> Unit,
        onOpenSettings: () -> Unit,
        onQuit: () -> Unit,
    ) {
        if (!isSupported()) return
        synchronized(lock) {
            this.currentLogoResource = logoResource
            this.onRestore = onRestore
            this.onRequestTrayPopup = onRequestTrayPopup
            this.onPlayPause = onPlayPause
            this.onNext = onNext
            this.onPrevious = onPrevious
            this.onOpenSettings = onOpenSettings
            this.onQuit = onQuit
        }
        EventQueue.invokeLater {
            synchronized(lock) {
                if (icon != null) return@invokeLater
                val tray = runCatching { SystemTray.getSystemTray() }.getOrNull() ?: return@invokeLater
                val targetSize = (tray.trayIconSize.width.coerceAtLeast(16) * 2).coerceAtLeast(32)
                val img = loadIconImage(currentLogoResource, targetSize) ?: fallbackIcon(targetSize)
                // Also apply VetroWave's crisp logo to OS dock/taskbar via java.awt.Taskbar when supported
                runCatching {
                    if (java.awt.Taskbar.isTaskbarSupported()) {
                        val tb = java.awt.Taskbar.getTaskbar()
                        if (tb.isSupported(java.awt.Taskbar.Feature.ICON_IMAGE)) {
                            tb.iconImage = loadIconImage(currentLogoResource, 256) ?: img
                        }
                    }
                }
                val created = TrayIcon(img, tooltipFor(trackTitle)).apply {
                    isImageAutoSize = true
                    addActionListener { EventQueue.invokeLater { this@DesktopTrayManager.onRestore() } }
                    addMouseListener(
                        object : MouseAdapter() {
                            override fun mousePressed(e: MouseEvent) {
                                handleMouse(e)
                            }

                            override fun mouseReleased(e: MouseEvent) {
                                if (e.isPopupTrigger) {
                                    this@DesktopTrayManager.onRequestTrayPopup(e.xOnScreen, e.yOnScreen)
                                }
                            }

                            private fun handleMouse(e: MouseEvent) {
                                if (e.isPopupTrigger || SwingUtilities.isRightMouseButton(e)) {
                                    this@DesktopTrayManager.onRequestTrayPopup(e.xOnScreen, e.yOnScreen)
                                } else if (SwingUtilities.isLeftMouseButton(e) && e.clickCount >= 1) {
                                    this@DesktopTrayManager.onRestore()
                                }
                            }
                        },
                    )
                }
                runCatching { tray.add(created) }.onSuccess { icon = created }
            }
        }
    }

    fun updateLogo(logoResource: String) {
        synchronized(lock) {
            if (currentLogoResource == logoResource) return
            currentLogoResource = logoResource
            cachedImage = null
        }
        EventQueue.invokeLater {
            synchronized(lock) {
                val current = icon ?: return@invokeLater
                val tray = runCatching { SystemTray.getSystemTray() }.getOrNull() ?: return@invokeLater
                val targetSize = (tray.trayIconSize.width.coerceAtLeast(16) * 2).coerceAtLeast(32)
                val img = loadIconImage(logoResource, targetSize) ?: return@invokeLater
                current.image = img
            }
        }
    }

    fun update(title: String?, isPlaying: Boolean) {
        synchronized(lock) {
            if (trackTitle == title && playingState == isPlaying && icon != null) return
            trackTitle = title
            playingState = isPlaying
        }
        EventQueue.invokeLater {
            synchronized(lock) {
                val current = icon ?: return@invokeLater
                current.toolTip = tooltipFor(trackTitle)
            }
        }
    }

    fun notifyMinimizedToTray() {
        // Silent background tray minimize matching BitChord Desktop (no OS Java balloon popup).
    }

    fun stop() {
        EventQueue.invokeLater {
            synchronized(lock) {
                val current = icon ?: return@invokeLater
                runCatching { SystemTray.getSystemTray().remove(current) }
                icon = null
            }
        }
    }

    private fun tooltipFor(title: String?): String =
        title?.takeIf { it.isNotBlank() }?.let { "VetroWave — $it" } ?: "VetroWave"

    private fun loadIconImage(logoResource: String, targetSize: Int): BufferedImage? {
        cachedImage?.let { return it }
        val candidates = listOf(
            logoResource.removePrefix("/"),
            "logo_minimal.png",
            "logo_og.png",
            "vetrowave.png",
        ).distinct()
        val cl = Thread.currentThread().contextClassLoader
        for (res in candidates) {
            val stream: InputStream? = cl.getResourceAsStream(res)
                ?: DesktopTrayManager::class.java.getResourceAsStream("/$res")
            if (stream != null) {
                val decoded = runCatching { stream.use { ImageIO.read(it) } }.getOrNull()
                if (decoded != null) {
                    val scaled = BufferedImage(targetSize, targetSize, BufferedImage.TYPE_INT_ARGB).apply {
                        val g = createGraphics()
                        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC)
                        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON)
                        g.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING, java.awt.RenderingHints.VALUE_RENDER_QUALITY)
                        g.drawImage(decoded, 0, 0, targetSize, targetSize, null)
                        g.dispose()
                    }
                    cachedImage = scaled
                    return scaled
                }
            }
        }
        return null
    }

    private fun fallbackIcon(size: Int): BufferedImage = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB).apply {
        val g = createGraphics()
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(java.awt.RenderingHints.KEY_STROKE_CONTROL, java.awt.RenderingHints.VALUE_STROKE_PURE)
        g.color = java.awt.Color(0x11, 0x13, 0x18)
        g.fillRoundRect(0, 0, size, size, size / 3, size / 3)
        g.color = java.awt.Color.WHITE
        g.stroke = java.awt.BasicStroke((size * 0.12f).coerceAtLeast(2f), java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND)
        val m = size / 4
        g.drawPolyline(intArrayOf(m, size / 2, size - m), intArrayOf(m, size - m, m), 3)
        g.dispose()
    }
}
