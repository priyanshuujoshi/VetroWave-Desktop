package me.priyanshu.vetrowave.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.launch
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.VetroThemePreset
import me.priyanshu.vetrowave.desktop.state.DesktopThemeMode
import com.music.bitchord.ui.AppUi
import com.music.bitchord.ui.LocalPullToRefreshEnabled
import com.music.bitchord.ui.player.LocalNowPlayingPaneBridge
import com.music.bitchord.ui.player.NowPlayingPaneBridge
import com.music.bitchord.ui.player.NowPlayingScreen
import com.music.bitchord.ui.player.PlayerBack
import com.music.bitchord.ui.player.PlayerPlatform
import com.music.bitchord.ui.screens.ExploreScreen
import com.music.bitchord.ui.screens.HomeScreen
import com.music.bitchord.ui.screens.LibraryGridPage
import com.music.bitchord.ui.screens.LibraryScreen
import com.music.bitchord.ui.screens.MoodGenrePlaylistsScreen
import com.music.bitchord.ui.theme.rememberArtworkPalette
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import me.priyanshu.vetrowave.desktop.state.DesktopAppController
import me.priyanshu.vetrowave.desktop.state.DesktopAppUiHost
import me.priyanshu.vetrowave.desktop.state.DesktopBarStyle
import me.priyanshu.vetrowave.desktop.state.DesktopLibrarySection
import me.priyanshu.vetrowave.desktop.state.DesktopRoute
import me.priyanshu.vetrowave.desktop.state.DesktopSettings
import me.priyanshu.vetrowave.desktop.state.DesktopSubPage
import me.priyanshu.vetrowave.desktop.state.MainRightDrawer
import me.priyanshu.vetrowave.desktop.theme.VetroAnimatedBackdrop
import me.priyanshu.vetrowave.desktop.theme.VetroDesktopTheme
import me.priyanshu.vetrowave.desktop.theme.resolveDesktopThemeSpec
import me.priyanshu.vetrowave.desktop.tray.DesktopTrayManager
import me.priyanshu.vetrowave.desktop.ui.DesktopAppMenuCard
import me.priyanshu.vetrowave.desktop.ui.DesktopAppleHomeContent
import me.priyanshu.vetrowave.desktop.ui.DesktopAppleSearchContent
import me.priyanshu.vetrowave.desktop.ui.DesktopBottomDockedBar
import me.priyanshu.vetrowave.desktop.ui.DesktopDetailView
import me.priyanshu.vetrowave.desktop.ui.DesktopDevicesPopover
import me.priyanshu.vetrowave.desktop.ui.DesktopFloatingBottomPill
import me.priyanshu.vetrowave.desktop.ui.DesktopLibrarySectionView
import me.priyanshu.vetrowave.desktop.ui.DesktopLogoAssets
import me.priyanshu.vetrowave.desktop.ui.DesktopMainSideDrawer
import me.priyanshu.vetrowave.desktop.ui.DesktopMiniPlayerWindow
import me.priyanshu.vetrowave.desktop.ui.DesktopModals
import me.priyanshu.vetrowave.desktop.ui.DesktopProfileMenuCard
import me.priyanshu.vetrowave.desktop.ui.DesktopRadioScreen
import me.priyanshu.vetrowave.desktop.ui.DesktopSearchDropdownOverlay
import me.priyanshu.vetrowave.desktop.ui.DesktopSettingsScreen
import me.priyanshu.vetrowave.desktop.ui.DesktopSidebar
import me.priyanshu.vetrowave.desktop.ui.DesktopTopPlayerBar
import me.priyanshu.vetrowave.desktop.ui.DesktopTopProgressiveBlur
import me.priyanshu.vetrowave.desktop.ui.DesktopTransferAndConnectScreen
import me.priyanshu.vetrowave.desktop.ui.DesktopTrayPopupWindow
import me.priyanshu.vetrowave.desktop.ui.LocalDesktopGlassPerf
import me.priyanshu.vetrowave.desktop.ui.LocalDesktopReduceBlur
import me.priyanshu.vetrowave.desktop.ui.LocalDesktopWorkspaceHaze
import me.priyanshu.vetrowave.desktop.ui.VetroLaunchSplashScreen
import me.priyanshu.vetrowave.desktop.ui.VetroOnboardingFlow
import me.priyanshu.vetrowave.desktop.ui.VetroStartupReveal
import me.priyanshu.vetrowave.desktop.ui.WindowsFullscreenHelper
import me.priyanshu.vetrowave.desktop.ui.WindowsTaskbarControls
import me.priyanshu.vetrowave.desktop.ui.glassContainerColor
import me.priyanshu.vetrowave.desktop.ui.glassSpecularBorder
import me.priyanshu.vetrowave.desktop.ui.rememberDesktopHazeState
import me.priyanshu.vetrowave.desktop.voice.assistant.DesktopVioBottomOverlay

private object DesktopSingleInstanceGuard {
    private var lockChannel: java.nio.channels.FileChannel? = null
    private var fileLock: java.nio.channels.FileLock? = null
    private var serverSocket: java.net.ServerSocket? = null
    @Volatile
    var onActivateExisting: (() -> Unit)? = null

    fun acquireOrActivateExisting(): Boolean {
        val home = DesktopSettings.homeDir.apply { mkdirs() }
        val lockFile = java.io.File(home, "instance.lock")
        val portFile = java.io.File(home, "instance.port")
        val channel = java.nio.channels.FileChannel.open(
            lockFile.toPath(),
            java.nio.file.StandardOpenOption.CREATE,
            java.nio.file.StandardOpenOption.WRITE,
        )
        val lock = runCatching { channel.tryLock() }.getOrNull()
        if (lock == null) {
            runCatching { channel.close() }
            val port = runCatching { portFile.readText().trim().toInt() }.getOrNull()
            if (port != null && port in 1024..65535) {
                runCatching {
                    java.net.Socket(java.net.InetAddress.getLoopbackAddress(), port).use { sock ->
                        sock.soTimeout = 1_000
                        sock.getOutputStream().write("SHOW\n".toByteArray(Charsets.UTF_8))
                        sock.getOutputStream().flush()
                    }
                }
            }
            return false
        }
        lockChannel = channel
        fileLock = lock
        runCatching {
            val ss = java.net.ServerSocket(0, 8, java.net.InetAddress.getLoopbackAddress())
            serverSocket = ss
            portFile.writeText(ss.localPort.toString())
            Thread(
                {
                    while (!ss.isClosed) {
                        val client = runCatching { ss.accept() }.getOrNull() ?: break
                        runCatching {
                            client.use { s ->
                                s.soTimeout = 1_000
                                val msg = s.getInputStream().bufferedReader().readLine().orEmpty()
                                if (msg == "SHOW") {
                                    onActivateExisting?.invoke()
                                }
                            }
                        }
                    }
                },
                "VetroWave-SingleInstance",
            ).apply { isDaemon = true }.start()
        }
        Runtime.getRuntime().addShutdownHook(
            Thread {
                runCatching { DesktopTrayManager.stop() }
                runCatching { serverSocket?.close() }
                runCatching { fileLock?.release() }
                runCatching { lockChannel?.close() }
                runCatching { portFile.delete() }
            },
        )
        return true
    }
}

fun desktopWorkAreaBounds(): java.awt.Rectangle = runCatching {
    java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
}.getOrNull()?.takeIf { it.width >= 640 && it.height >= 480 }
    ?: java.awt.Rectangle(60, 40, 1200, 740)

fun main() {
    System.setProperty("skiko.renderApi", "OPENGL")
    Thread.setDefaultUncaughtExceptionHandler { thread, ex ->
        System.err.println("[VetroWave-Uncaught] ${thread.name}: ${ex.message}")
        ex.printStackTrace(System.err)
    }
    if (!DesktopSingleInstanceGuard.acquireOrActivateExisting()) {
        kotlin.system.exitProcess(0)
    }
    WindowsTaskbarControls.setProcessAppUserModelId("me.priyanshu.vetrowave.desktop")
    AppUi.install(DesktopAppUiHost())
    val controller = DesktopAppController()
    PlayerPlatform.install(controller.playerHost)
    controller.initialize()

    application {
        val logo by DesktopSettings.desktopLogo.collectAsState()
        val initialWorkArea = remember { desktopWorkAreaBounds() }
        var workMaximized by remember { mutableStateOf(true) }
        val windowState = rememberWindowState(
            placement = WindowPlacement.Floating,
            position = WindowPosition(initialWorkArea.x.dp, initialWorkArea.y.dp),
            size = DpSize(initialWorkArea.width.dp, initialWorkArea.height.dp),
        )
        var floatingRestorePos by remember { mutableStateOf<WindowPosition>(WindowPosition(80.dp, 50.dp)) }
        var floatingRestoreSize by remember { mutableStateOf(DpSize(1200.dp, 740.dp)) }
        val windowIcon = remember(logo) {
            runCatching { BitmapPainter(DesktopLogoAssets.bitmapFor(logo)) }.getOrNull()
        }
        val composeWindowRef = remember { arrayOfNulls<androidx.compose.ui.awt.ComposeWindow>(1) }
        var windowVisible by remember { mutableStateOf(true) }
        var trayPopupAnchor by remember { mutableStateOf<Pair<Int, Int>?>(null) }
        var fullscreenMode by remember { mutableStateOf(false) }
        var fullscreenMonitorBounds by remember { mutableStateOf(java.awt.Rectangle(0, 0, 1536, 864)) }

        fun restoreMainWindow() {
            windowVisible = true
            composeWindowRef[0]?.let { win ->
                javax.swing.SwingUtilities.invokeLater {
                    win.extendedState = win.extendedState and java.awt.Frame.ICONIFIED.inv()
                    win.isVisible = true
                    win.toFront()
                    win.requestFocus()
                }
            }
        }

        fun toggleWorkMaximize() {
            if (workMaximized) {
                workMaximized = false
                windowState.position = floatingRestorePos
                windowState.size = floatingRestoreSize
            } else {
                floatingRestorePos = windowState.position
                floatingRestoreSize = windowState.size
                val wa = runCatching {
                    composeWindowRef[0]?.graphicsConfiguration?.let { gc ->
                        val sb = gc.bounds
                        val ins = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(gc)
                        java.awt.Rectangle(
                            sb.x + ins.left,
                            sb.y + ins.top,
                            (sb.width - ins.left - ins.right).coerceAtLeast(640),
                            (sb.height - ins.top - ins.bottom).coerceAtLeast(480),
                        )
                    }
                }.getOrNull() ?: desktopWorkAreaBounds()
                workMaximized = true
                windowState.position = WindowPosition(wa.x.dp, wa.y.dp)
                windowState.size = DpSize(wa.width.dp, wa.height.dp)
            }
        }

        fun applyFullscreen(enable: Boolean) {
            if (enable) {
                val bounds = runCatching {
                    composeWindowRef[0]?.graphicsConfiguration?.bounds
                        ?: java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.bounds
                }.getOrNull()
                if (bounds != null && bounds.width > 0 && bounds.height > 0) {
                    fullscreenMonitorBounds = bounds
                }
                fullscreenMode = true
                controller.isFullscreen.value = true
            } else {
                fullscreenMode = false
                controller.isFullscreen.value = false
                if (controller.nowPlayingLyricsOpen.value) {
                    controller.mainRightDrawer.value = MainRightDrawer.LYRICS
                }
                composeWindowRef[0]?.let { win ->
                    javax.swing.SwingUtilities.invokeLater {
                        win.toFront()
                        win.requestFocus()
                        win.requestFocusInWindow()
                    }
                }
            }
        }

        val voiceFsReq by controller.fullscreenRequest.collectAsState()
        LaunchedEffect(voiceFsReq) {
            val req = voiceFsReq ?: return@LaunchedEffect
            controller.fullscreenRequest.value = null
            if (req) controller.nowPlayingOpen.value = true
            applyFullscreen(req)
        }

        val traySong by controller.currentSong.collectAsState()
        val trayPlaying by controller.audioEngine.isPlaying.collectAsState()
        LaunchedEffect(traySong?.videoId, trayPlaying) {
            DesktopTrayManager.update(traySong?.title, trayPlaying)
        }
        LaunchedEffect(logo) {
            DesktopTrayManager.updateLogo(logo.resourceName)
        }

        DisposableEffect(Unit) {
            DesktopSingleInstanceGuard.onActivateExisting = {
                javax.swing.SwingUtilities.invokeLater { restoreMainWindow() }
            }
            DesktopTrayManager.start(
                logoResource = logo.resourceName,
                onRestore = { restoreMainWindow() },
                onRequestTrayPopup = { x, y ->
                    trayPopupAnchor = x to y
                },
                onPlayPause = controller::togglePlayPause,
                onNext = controller::nextTrack,
                onPrevious = controller::previousTrack,
                onOpenSettings = {
                    restoreMainWindow()
                    controller.nowPlayingOpen.value = false
                    controller.navigate(DesktopRoute.SETTINGS)
                },
                onQuit = {
                    DesktopTrayManager.stop()
                    controller.shutdown()
                    exitApplication()
                },
            )
            controller.onRequestAppRestartExit = {
                DesktopTrayManager.stop()
                controller.shutdown()
                exitApplication()
            }
            onDispose {
                controller.onRequestAppRestartExit = null
                DesktopTrayManager.stop()
                controller.shutdown()
            }
        }

        Window(
            visible = windowVisible,
            onCloseRequest = {
                if (DesktopSettings.minimizeToTray.value && DesktopTrayManager.isSupported()) {
                    windowVisible = false
                    controller.vioController.setWindowVisible(false)
                    DesktopTrayManager.notifyMinimizedToTray()
                } else {
                    DesktopTrayManager.stop()
                    controller.shutdown()
                    exitApplication()
                }
            },
            state = windowState,
            title = "VetroWave",
            icon = windowIcon,
            undecorated = true,
            onPreviewKeyEvent = { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when {
                        event.key == Key.F11 || event.key == Key.F10 -> {
                            val currentlyFs = fullscreenMode || (windowState.placement == WindowPlacement.Fullscreen)
                            applyFullscreen(!currentlyFs)
                            true
                        }
                        event.key == Key.Escape -> {
                            when {
                                fullscreenMode || (windowState.placement == WindowPlacement.Fullscreen) -> {
                                    applyFullscreen(false)
                                    true
                                }
                                PlayerBack.dispatch() -> true
                                controller.nowPlayingOpen.value -> {
                                    controller.nowPlayingOpen.value = false
                                    true
                                }
                                controller.subPage.value != null -> {
                                    controller.goBack()
                                    true
                                }
                                controller.canGoBack.value -> {
                                    controller.goBack()
                                }
                                else -> false
                            }
                        }
                        event.isCtrlPressed && event.isShiftPressed && event.key == Key.M -> {
                            controller.toggleMiniPlayer()
                            true
                        }
                        event.isCtrlPressed && event.isShiftPressed && event.key == Key.F -> {
                            if (controller.currentSong.value != null) {
                                controller.nowPlayingOpen.value = true
                                val currentlyFs = fullscreenMode || (windowState.placement == WindowPlacement.Fullscreen)
                                applyFullscreen(!currentlyFs)
                            }
                            true
                        }
                        event.isCtrlPressed && event.isShiftPressed && event.key == Key.E -> {
                            controller.nowPlayingOpen.value = false
                            controller.openSettingsCategory("PLAYBACK")
                            true
                        }
                        event.isCtrlPressed && event.key == Key.Comma -> {
                            controller.nowPlayingOpen.value = false
                            controller.navigate(DesktopRoute.SETTINGS)
                            true
                        }
                        event.isCtrlPressed && event.key == Key.L -> {
                            controller.nowPlayingOpen.value = false
                            controller.navigate(DesktopRoute.LIBRARY)
                            true
                        }
                        event.isCtrlPressed && event.key == Key.G -> {
                            if (controller.currentSong.value != null) controller.nowPlayingOpen.value = true
                            true
                        }
                        event.key == Key.F1 -> {
                            controller.nowPlayingOpen.value = false
                            controller.openSettingsCategory("UPDATES")
                            true
                        }
                        event.isCtrlPressed && event.key == Key.K -> {
                            controller.triggerSearchFocus()
                            true
                        }
                        event.isCtrlPressed && event.key == Key.P -> {
                            controller.togglePlayPause()
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
        ) {
            composeWindowRef[0] = this.window
            val isPlaying by controller.audioEngine.isPlaying.collectAsState()
            val taskbarSong by controller.currentSong.collectAsState()
            val taskbarLikeMap by controller.likeStatusMap.collectAsState()
            val taskbarEnabled by DesktopSettings.taskbarControlsEnabled.collectAsState()
            val taskbarLiked = taskbarSong?.let { taskbarLikeMap[it.videoId] == LikeStatus.LIKE } == true
            val taskbar = remember(this.window) {
                WindowsTaskbarControls(
                    awtWindow = this.window,
                    onToggleLike = controller::toggleLikeCurrent,
                    onPrevious = controller::previousTrack,
                    onPlayPause = controller::togglePlayPause,
                    onNext = controller::nextTrack,
                )
            }
            DisposableEffect(taskbar, taskbarEnabled) {
                if (taskbarEnabled) taskbar.install()
                onDispose { taskbar.dispose() }
            }
            val awtWin = this.window
            LaunchedEffect(awtWin) {
                WindowsFullscreenHelper.setWindowCornerPreference(awtWin, 2)
            }
            LaunchedEffect(windowVisible) {
                controller.vioController.setWindowVisible(windowVisible)
            }
            DisposableEffect(awtWin) {
                controller.vioController.setWindowFocused(awtWin.isFocused && awtWin.isVisible)
                val focusListener = object : java.awt.event.WindowFocusListener {
                    override fun windowGainedFocus(e: java.awt.event.WindowEvent?) {
                        controller.vioController.setWindowFocused(awtWin.isVisible && windowVisible)
                    }
                    override fun windowLostFocus(e: java.awt.event.WindowEvent?) {
                        controller.vioController.setWindowFocused(false)
                    }
                }
                val stateListener = java.awt.event.WindowStateListener { e ->
                    val minimized = (e.newState and java.awt.Frame.ICONIFIED) != 0
                    controller.vioController.setWindowFocused(!minimized && awtWin.isFocused && awtWin.isVisible && windowVisible)
                }
                awtWin.addWindowFocusListener(focusListener)
                awtWin.addWindowStateListener(stateListener)
                onDispose {
                    controller.vioController.setWindowFocused(false)
                    awtWin.removeWindowFocusListener(focusListener)
                    awtWin.removeWindowStateListener(stateListener)
                }
            }
            LaunchedEffect(isPlaying, taskbarLiked, taskbarSong?.videoId, taskbarEnabled) {
                if (taskbarEnabled) {
                    taskbar.updateState(
                        isPlaying = isPlaying,
                        isLiked = taskbarLiked,
                        hasSong = taskbarSong != null,
                    )
                }
            }

            val isFsNow = fullscreenMode || (windowState.placement == WindowPlacement.Fullscreen)
            val themeModeNow by DesktopSettings.themeMode.collectAsState()
            val sysDarkNow = isSystemInDarkTheme()
            val darkChromeNow = when (themeModeNow) {
                DesktopThemeMode.DARK -> true
                DesktopThemeMode.LIGHT -> false
                DesktopThemeMode.SYSTEM -> sysDarkNow
            }
            Box(modifier = Modifier.fillMaxSize()) {
                VetroWaveDesktopRoot(
                    controller = controller,
                    isFullscreen = isFsNow,
                    onToggleFullscreen = { enable -> applyFullscreen(enable) },
                    onSyncDarkTitleBar = { dark ->
                        WindowsFullscreenHelper.setImmersiveDarkTitleBar(this@Window.window, dark)
                    },
                )
                if (!isFsNow) {
                    DesktopFramelessTitleBarOverlay(
                        darkTheme = darkChromeNow,
                        isMaximized = workMaximized,
                        onMinimize = { windowState.isMinimized = true },
                        onToggleMaximize = { toggleWorkMaximize() },
                        onClose = {
                            if (DesktopSettings.minimizeToTray.value && DesktopTrayManager.isSupported()) {
                                windowVisible = false
                                controller.vioController.setWindowVisible(false)
                                DesktopTrayManager.notifyMinimizedToTray()
                            } else {
                                DesktopTrayManager.stop()
                                controller.shutdown()
                                exitApplication()
                            }
                        },
                    )
                }
            }
        }

        if (fullscreenMode) {
            DesktopFullscreenPlayerWindow(
                controller = controller,
                windowIcon = windowIcon,
                bounds = fullscreenMonitorBounds,
                onToggleFullscreen = { enable -> applyFullscreen(enable) },
            )
        }

        DesktopMiniPlayerWindow(
            controller = controller,
            windowIcon = windowIcon,
            onFocusMainWindow = {
                composeWindowRef[0]?.let { win ->
                    win.extendedState = java.awt.Frame.NORMAL
                    win.isVisible = true
                    win.toFront()
                }
            },
        )

        trayPopupAnchor?.let { (tx, ty) ->
            val trayAppFont by DesktopSettings.appFont.collectAsState()
            val trayPreset by DesktopSettings.vetroThemePreset.collectAsState()
            val trayThemeMode by DesktopSettings.themeMode.collectAsState()
            val trayGlass by DesktopSettings.glassStyle.collectAsState()
            val trayDark = when (trayThemeMode) {
                DesktopThemeMode.DARK -> true
                DesktopThemeMode.LIGHT -> false
                DesktopThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            VetroDesktopTheme(
                darkTheme = trayDark,
                spec = resolveDesktopThemeSpec(
                    preset = trayPreset,
                    darkTheme = trayDark,
                    customIsDark = true,
                    customPrimaryArgb = DesktopSettings.customPrimaryArgb.value,
                    customSecondaryArgb = DesktopSettings.customSecondaryArgb.value,
                    customBackdropArgb = DesktopSettings.customBackdropArgb.value,
                    followAlbumArt = false,
                    albumPalette = null,
                ),
                glassStyle = trayGlass,
                accentColorArgb = DesktopSettings.accentColorArgb.value,
                appFont = trayAppFont,
            ) {
                DesktopTrayPopupWindow(
                    controller = controller,
                    anchorScreenX = tx,
                    anchorScreenY = ty,
                    mainWindowVisible = windowVisible,
                    onShowMainWindow = { restoreMainWindow() },
                    onToggleMinimizeToTray = {
                        if (windowVisible) {
                            windowVisible = false
                            controller.vioController.setWindowVisible(false)
                        } else {
                            restoreMainWindow()
                            controller.vioController.setWindowVisible(true)
                        }
                    },
                    onQuit = {
                        trayPopupAnchor = null
                        DesktopTrayManager.stop()
                        controller.shutdown()
                        exitApplication()
                    },
                    onDismiss = { trayPopupAnchor = null },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VetroWaveDesktopRoot(
    controller: DesktopAppController,
    isFullscreen: Boolean,
    onToggleFullscreen: (Boolean) -> Unit,
    onSyncDarkTitleBar: (Boolean) -> Unit = {},
) {
    val onboardingComplete by DesktopSettings.onboardingComplete.collectAsState()
    val themeMode by DesktopSettings.themeMode.collectAsState()
    val preset by DesktopSettings.vetroThemePreset.collectAsState()
    val glassStyle by DesktopSettings.glassStyle.collectAsState()
    val logo by DesktopSettings.desktopLogo.collectAsState()
    val appFont by DesktopSettings.appFont.collectAsState()
    val accentArgb by DesktopSettings.accentColorArgb.collectAsState()
    val liquidGlass by DesktopSettings.liquidGlass.collectAsState()
    val progressiveBlur by DesktopSettings.progressiveBlur.collectAsState()
    val followArt by DesktopSettings.followAlbumArt.collectAsState()
    val customIsDark by DesktopSettings.customThemeIsDark.collectAsState()
    val customPrimary by DesktopSettings.customPrimaryArgb.collectAsState()
    val customSecondary by DesktopSettings.customSecondaryArgb.collectAsState()
    val customBackdrop by DesktopSettings.customBackdropArgb.collectAsState()
    val reduceAnimation by DesktopSettings.reduceAnimation.collectAsState()
    val disableBlendEffects by DesktopSettings.disableBlendEffects.collectAsState()
    val reduceDynamicBlur by DesktopSettings.reduceDynamicBlur.collectAsState()
    val glassPerformance by DesktopSettings.glassPerformance.collectAsState()
    val workspaceHaze = remember { HazeState() }
    val nowPlayingHaze = remember { HazeState() }

    val currentSong by controller.currentSong.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        DesktopThemeMode.DARK -> true
        DesktopThemeMode.LIGHT -> false
        DesktopThemeMode.SYSTEM -> systemDark
    }
    LaunchedEffect(darkTheme) {
        onSyncDarkTitleBar(darkTheme)
    }

    val artPalette = rememberArtworkPalette(
        imageUrl = currentSong?.thumbnailUrl?.artworkAt(CARD_ART_PX),
        dark = darkTheme,
        artPx = CARD_ART_PX,
    )

    val themeSpec = resolveDesktopThemeSpec(
        preset = preset,
        darkTheme = darkTheme,
        customIsDark = customIsDark,
        customPrimaryArgb = customPrimary,
        customSecondaryArgb = customSecondary,
        customBackdropArgb = customBackdrop,
        followAlbumArt = followArt,
        albumPalette = if (currentSong != null) artPalette else null,
    )

    val startupReady by controller.startupReady.collectAsState()
    val toast by controller.toastMessage.collectAsState()
    val nowPlayingOpen by controller.nowPlayingOpen.collectAsState()

    CompositionLocalProvider(LocalPullToRefreshEnabled provides false) {
        VetroDesktopTheme(
            darkTheme = darkTheme,
            spec = themeSpec,
            glassStyle = glassStyle,
            accentColorArgb = accentArgb,
            appFont = appFont,
            liquidGlass = liquidGlass,
            progressiveBlur = progressiveBlur,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onBackground,
                LocalDesktopWorkspaceHaze provides workspaceHaze,
                LocalDesktopReduceBlur provides reduceDynamicBlur,
                LocalDesktopGlassPerf provides glassPerformance,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (!onboardingComplete) {
                        VetroOnboardingFlow(logo = logo, controller = controller) { name ->
                            DesktopSettings.setUserName(name)
                            DesktopSettings.setOnboardingComplete(true)
                        }
                    } else {
                        val pushActive = nowPlayingOpen && !isFullscreen
                        val depthScale by animateFloatAsState(
                            targetValue = if (pushActive) 0.92f else 1f,
                            animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                            label = "depthScale",
                        )
                        val depthAlpha by animateFloatAsState(
                            targetValue = if (pushActive) 0.55f else 1f,
                            animationSpec = tween(320),
                            label = "depthAlpha",
                        )
                        val depthCorner by animateDpAsState(
                            targetValue = if (pushActive) 22.dp else 0.dp,
                            animationSpec = tween(300),
                            label = "depthCorner",
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(if (pushActive || depthAlpha < 0.99f) Color.Black else Color.Transparent),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = depthScale
                                        scaleY = depthScale
                                        alpha = depthAlpha
                                    }
                                    .clip(RoundedCornerShape(depthCorner)),
                            ) {
                                VetroAnimatedBackdrop(
                                    spec = themeSpec,
                                    darkTheme = darkTheme,
                                    reduceMotion = reduceAnimation,
                                    disableBlendEffects = disableBlendEffects,
                                    paused = nowPlayingOpen,
                                    modifier = Modifier.hazeSource(state = workspaceHaze, zIndex = 0f),
                                )

                                MainDesktopWorkspace(
                                    controller = controller,
                                    overlayCovering = nowPlayingOpen,
                                    onOpenBasicWindowedPreview = {
                                        if (controller.currentSong.value != null) {
                                            if (controller.mainRightDrawer.value == MainRightDrawer.LYRICS) {
                                                controller.openLyricsDirect()
                                            } else {
                                                controller.openBasicPreviewDirect()
                                            }
                                        }
                                    },
                                    onEnterFullscreenPlayer = {
                                        if (controller.currentSong.value != null) {
                                            if (controller.mainRightDrawer.value == MainRightDrawer.LYRICS) {
                                                controller.openLyricsDirect()
                                            } else {
                                                controller.openBasicPreviewDirect()
                                            }
                                            onToggleFullscreen(true)
                                        }
                                    },
                                    onEnterFullscreenLyrics = {
                                        if (controller.currentSong.value != null) {
                                            controller.openLyricsDirect()
                                            onToggleFullscreen(true)
                                        }
                                    },
                                )
                            }
                        }

                        if (!isFullscreen) {
                            Box(modifier = Modifier.fillMaxSize().hazeSource(state = nowPlayingHaze, zIndex = 0f)) {
                                NowPlayingOverlay(
                                    controller = controller,
                                    isFullscreen = false,
                                    onToggleFullscreen = onToggleFullscreen,
                                )
                            }
                        }
                    }

                    DesktopSearchDropdownOverlay(controller = controller)

                    CompositionLocalProvider(
                        LocalDesktopWorkspaceHaze provides if (nowPlayingOpen && !isFullscreen) nowPlayingHaze else workspaceHaze,
                    ) {
                        DesktopModals(controller = controller)
                    }

                    if (toast != null) {
                        Surface(
                            color = glassContainerColor(0.88f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = glassSpecularBorder(),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 18.dp),
                        ) {
                            Text(
                                text = toast!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainDesktopWorkspace(
    controller: DesktopAppController,
    overlayCovering: Boolean = false,
    onOpenBasicWindowedPreview: () -> Unit = {},
    onEnterFullscreenPlayer: () -> Unit = {},
    onEnterFullscreenLyrics: () -> Unit = {},
) {
    val activeRoute by controller.route.collectAsState()
    val librarySection by controller.librarySection.collectAsState()
    val subPage by controller.subPage.collectAsState()
    val canGoBack by controller.canGoBack.collectAsState()
    val logo by DesktopSettings.desktopLogo.collectAsState()
    val account by controller.account.collectAsState()
    val signedIn by controller.signedIn.collectAsState()

    val currentSong by controller.currentSong.collectAsState()
    val isPlaying by controller.audioEngine.isPlaying.collectAsState()

    val exploreState by controller.exploreState.collectAsState()
    val exploreRefreshing by controller.exploreRefreshing.collectAsState()
    val moodShelvesState by controller.moodShelvesState.collectAsState()

    val libraryState by controller.libraryState.collectAsState()
    val libraryRefreshing by controller.libraryRefreshing.collectAsState()

    val detailState by controller.detailState.collectAsState()
    val detailLoadingMore by controller.detailLoadingMore.collectAsState()

    val exploreListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val moodListState = rememberLazyListState()
    val shelfGridState = rememberLazyGridState()

    val explorePull = rememberPullToRefreshState()
    val libraryPull = rememberPullToRefreshState()

    val rightDrawer by controller.mainRightDrawer.collectAsState()
    val appMenuOpen by controller.appMenuOpen.collectAsState()
    val profileMenuOpen by controller.profileMenuOpen.collectAsState()
    val devicesMenuOpen by controller.devicesMenuOpen.collectAsState()
    val barStyle by DesktopSettings.barStyle.collectAsState()
    val workspacePageHaze = LocalDesktopWorkspaceHaze.current
    val userName by DesktopSettings.userName.collectAsState()
    val listenerDisplay = userName.ifBlank { account?.name.orEmpty() }.ifBlank { null }

    Box(modifier = Modifier.fillMaxSize()) {
    Row(modifier = Modifier.fillMaxSize()) {
        DesktopSidebar(
            controller = controller,
            activeRoute = activeRoute,
            activeLibrarySection = librarySection,
            hasSubPage = subPage != null,
            canGoBack = canGoBack,
            logo = logo,
            accountName = listenerDisplay,
            signedIn = signedIn,
            onToggleFullscreenPlayer = onEnterFullscreenPlayer,
        )

        // Boxless flush Apple Music Desktop right workspace over VetroWave glass canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (barStyle == DesktopBarStyle.TOP_BAR) {
                    DesktopTopPlayerBar(
                        controller = controller,
                        overlayCovering = overlayCovering,
                        onOpenBasicWindowedPreview = onOpenBasicWindowedPreview,
                        onOpenFullScreenPlayer = onEnterFullscreenPlayer,
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    val drawerOpenNow = rightDrawer != MainRightDrawer.NONE && currentSong != null
                    val drawerShift by animateDpAsState(
                        targetValue = if (drawerOpenNow) 360.dp else 0.dp,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                        label = "drawerShift",
                    )
                    // Full-bleed scrolling browse area extending behind the translucent glass side panel
                    val contentBoxModifier = if (workspacePageHaze != null) {
                        Modifier.fillMaxSize().hazeSource(state = workspacePageHaze, zIndex = 1f)
                    } else {
                        Modifier.fillMaxSize()
                    }
                    val bottomInset = if (barStyle == DesktopBarStyle.FLOATING_BOTTOM_PILL) 104.dp else 24.dp
                    Box(modifier = contentBoxModifier) {
                        when (val sub = subPage) {
                    is DesktopSubPage.Detail -> {
                        DesktopDetailView(
                            state = detailState,
                            loadingMore = detailLoadingMore,
                            currentSong = currentSong,
                            isPlaying = isPlaying,
                            onBack = { controller.goBack() },
                            onRetry = {
                                controller.openBrowseDetail(sub.browseId, sub.seedTitle, sub.seedSubtitle, sub.seedArt, sub.seedType)
                            },
                            onLoadMore = controller::loadMoreDetailSongs,
                            onPlayAll = { tracks, idx -> controller.playQueue(tracks, idx) },
                            onShufflePlay = { tracks ->
                                DesktopSettings.setShuffleEnabled(true)
                                controller.playQueue(tracks.shuffled(), 0)
                            },
                            onSongMenu = { song -> controller.openSongMenu(song) },
                            onToggleSave = controller::toggleSaveDetailRelease,
                            onToggleSubscribe = controller::toggleSubscribeArtist,
                            onOpenBrowseItem = { item -> controller.openShelfItem(item) },
                        )
                    }

                    is DesktopSubPage.MoodCategory -> {
                        Column(Modifier.fillMaxSize()) {
                            MoodGenrePlaylistsScreen(
                                title = sub.genre.title,
                                state = moodShelvesState,
                                listState = moodListState,
                                onItemClick = { item -> controller.openShelfItem(item) },
                                onRetry = { controller.openMoodGenre(sub.genre) },
                                contentPadding = PaddingValues(top = 12.dp, bottom = bottomInset),
                            )
                        }
                    }

                    is DesktopSubPage.ExpandedShelf -> {
                        LibraryGridPage(
                            shelf = sub.shelf,
                            gridState = shelfGridState,
                            onItemClick = { item -> controller.openShelfItem(item) },
                            onItemLongPress = { item -> controller.openShelfItem(item) },
                            contentPadding = PaddingValues(top = 24.dp, bottom = bottomInset),
                        )
                    }

                    null -> when (activeRoute) {
                        DesktopRoute.HOME -> DesktopAppleHomeContent(controller = controller)

                        DesktopRoute.EXPLORE -> ExploreScreen(
                            state = exploreState,
                            listState = exploreListState,
                            onCategoryClick = controller::openMoodGenre,
                            onRetry = controller::loadExplore,
                            refreshing = exploreRefreshing,
                            onRefresh = controller::loadExplore,
                            pullState = explorePull,
                            contentPadding = PaddingValues(top = 24.dp, bottom = bottomInset),
                            showTitle = true,
                        )

                        DesktopRoute.RADIO -> DesktopRadioScreen(controller = controller)

                        DesktopRoute.SEARCH -> DesktopAppleSearchContent(controller = controller)

                        DesktopRoute.LIBRARY -> {
                            DesktopLibrarySectionView(controller = controller, section = librarySection)
                        }

                        DesktopRoute.TRANSFER -> DesktopTransferAndConnectScreen(controller = controller)

                        DesktopRoute.SETTINGS -> DesktopSettingsScreen(controller)
                            }
                        }
                    }

                    DesktopTopProgressiveBlur(
                        pageColor = MaterialTheme.colorScheme.background,
                        height = 26.dp,
                        modifier = Modifier.align(Alignment.TopCenter).zIndex(13f),
                    )

                    if (barStyle == DesktopBarStyle.FLOATING_BOTTOM_PILL) {
                        var wasCovering by remember { mutableStateOf(overlayCovering) }
                        val pillCatchY = remember { Animatable(0f) }
                        val pillCatchScale = remember { Animatable(1f) }
                        LaunchedEffect(overlayCovering) {
                            if (wasCovering && !overlayCovering) {
                                launch {
                                    pillCatchY.snapTo(4f)
                                    pillCatchY.animateTo(0f, spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium))
                                }
                                launch {
                                    pillCatchScale.snapTo(0.976f)
                                    pillCatchScale.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium))
                                }
                            }
                            wasCovering = overlayCovering
                        }
                        CompositionLocalProvider(LocalDesktopWorkspaceHaze provides workspacePageHaze) {
                            DesktopFloatingBottomPill(
                                controller = controller,
                                overlayCovering = overlayCovering,
                                onOpenBasicWindowedPreview = onOpenBasicWindowedPreview,
                                onOpenFullScreenPlayer = onEnterFullscreenPlayer,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .zIndex(20f)
                                    .padding(start = 24.dp, end = 24.dp + drawerShift, top = 18.dp, bottom = 18.dp)
                                    .graphicsLayer {
                                        translationY = pillCatchY.value
                                        scaleX = pillCatchScale.value
                                        scaleY = pillCatchScale.value
                                    },
                            )
                        }
                    }

                    // Center Vio overlay cleanly left of Lyrics/Queue side panel
                    val vioState by controller.vioController.state.collectAsState()
                    val vioReduceMotion by DesktopSettings.reduceAnimation.collectAsState()
                    val barAnchoredTop = barStyle == DesktopBarStyle.TOP_BAR
                    DesktopVioBottomOverlay(
                        state = vioState,
                        reduceMotion = vioReduceMotion,
                        anchoredTop = barAnchoredTop,
                        onSelectChoice = { choice -> controller.vioController.selectDisambiguatedSong(choice) },
                        onUndo = { controller.vioController.undoLastAction() },
                        onDismiss = { controller.vioController.cancelActiveCapture() },
                        modifier = Modifier
                            .align(if (barAnchoredTop) Alignment.TopCenter else Alignment.BottomCenter)
                            .zIndex(26f)
                            .padding(
                                start = 24.dp,
                                end = 24.dp + drawerShift,
                                top = if (barAnchoredTop) 74.dp else 0.dp,
                                bottom = when (barStyle) {
                                    DesktopBarStyle.TOP_BAR -> 0.dp
                                    DesktopBarStyle.BOTTOM_DOCKED -> 92.dp
                                    DesktopBarStyle.FLOATING_BOTTOM_PILL -> 104.dp
                                },
                            ),
                    )

                    androidx.compose.animation.AnimatedVisibility(
                        visible = drawerOpenNow,
                        enter = slideInHorizontally(
                            initialOffsetX = { it },
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                        ) + fadeIn(tween(180)),
                        exit = slideOutHorizontally(
                            targetOffsetX = { it },
                            animationSpec = tween(220),
                        ) + fadeOut(tween(160)),
                        modifier = Modifier.align(Alignment.CenterEnd).zIndex(14f),
                    ) {
                        DesktopMainSideDrawer(
                            controller = controller,
                            drawer = rightDrawer,
                            onOpenFullScreenLyrics = onEnterFullscreenLyrics,
                        )
                    }
                }

                if (barStyle == DesktopBarStyle.BOTTOM_DOCKED) {
                    CompositionLocalProvider(LocalDesktopWorkspaceHaze provides workspacePageHaze) {
                        DesktopBottomDockedBar(
                            controller = controller,
                            overlayCovering = overlayCovering,
                            onOpenBasicWindowedPreview = onOpenBasicWindowedPreview,
                            onOpenFullScreenPlayer = onEnterFullscreenPlayer,
                        )
                    }
                }
            }
        }
    }

    if (appMenuOpen || profileMenuOpen || devicesMenuOpen) {
        val scrimInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(28f)
                .clickable(interactionSource = scrimInteraction, indication = null) {
                    controller.dismissChromeMenus()
                },
        )
        if (appMenuOpen) {
            DesktopAppMenuCard(
                controller = controller,
                onToggleFullscreenPlayer = {
                    controller.dismissChromeMenus()
                    onEnterFullscreenPlayer()
                },
                onDismiss = { controller.appMenuOpen.value = false },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .zIndex(30f)
                    .padding(start = 14.dp, top = 52.dp),
            )
        }
        if (profileMenuOpen) {
            DesktopProfileMenuCard(
                controller = controller,
                onDismiss = { controller.profileMenuOpen.value = false },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .zIndex(30f)
                    .padding(start = 12.dp, bottom = 58.dp),
            )
        }
        if (devicesMenuOpen) {
            DesktopDevicesPopover(
                controller = controller,
                onClose = { controller.devicesMenuOpen.value = false },
                modifier = Modifier
                    .align(if (barStyle == DesktopBarStyle.FLOATING_BOTTOM_PILL) Alignment.BottomEnd else Alignment.TopEnd)
                    .zIndex(30f)
                    .padding(
                        end = if (barStyle == DesktopBarStyle.FLOATING_BOTTOM_PILL) 36.dp else 44.dp,
                        top = if (barStyle == DesktopBarStyle.FLOATING_BOTTOM_PILL) 0.dp else 62.dp,
                        bottom = if (barStyle == DesktopBarStyle.FLOATING_BOTTOM_PILL) 92.dp else 0.dp,
                    ),
            )
        }
    }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun NowPlayingOverlay(
    controller: DesktopAppController,
    isFullscreen: Boolean,
    onToggleFullscreen: (Boolean) -> Unit,
) {
    val open by controller.nowPlayingOpen.collectAsState()
    val song by controller.currentSong.collectAsState()
    val activeSong = song ?: return

    LaunchedEffect(open) {
        if (!open && isFullscreen) {
            onToggleFullscreen(false)
        }
    }

    val isPlaying by controller.audioEngine.isPlaying.collectAsState()
    val isLoading by controller.audioEngine.isLoading.collectAsState()
    val durationMs by controller.audioEngine.durationMs.collectAsState()
    val switching by controller.audioVersionSwitching.collectAsState()
    val queue by controller.queue.collectAsState()
    val queueIdx by controller.queueIndex.collectAsState()
    val repeatMode by controller.repeatMode.collectAsState()
    val shuffleEnabled by controller.shuffleEnabled.collectAsState()
    val autoplayEnabled by controller.autoplayEnabled.collectAsState()
    val signedIn by controller.signedIn.collectAsState()
    val account by controller.account.collectAsState()
    val userName by DesktopSettings.userName.collectAsState()
    val likeMap by controller.likeStatusMap.collectAsState()
    val lyrics by controller.lyricsLines.collectAsState()
    val lyricsSource by controller.lyricsSource.collectAsState()
    val lyricsStates by controller.lyricsProviderStates.collectAsState()
    val lyricsUnavailable by controller.lyricsUnavailable.collectAsState()
    val lyricsOffsetOpen by controller.lyricsOffsetOpen.collectAsState()
    val lyricsFocusRequest by controller.nowPlayingLyricsFocusRequest.collectAsState()
    val mainFocusRequest by controller.nowPlayingMainFocusRequest.collectAsState()

    var lyricsOpenNow by remember { mutableStateOf(controller.nowPlayingLyricsOpen.value || controller.mainRightDrawer.value == MainRightDrawer.LYRICS) }
    var paneNonce by remember { mutableIntStateOf(0) }
    val paneBridge = remember {
        NowPlayingPaneBridge(
            onLyricsOpenChanged = { openNow ->
                lyricsOpenNow = openNow
                controller.nowPlayingLyricsOpen.value = openNow
                if (openNow) {
                    controller.mainRightDrawer.value = MainRightDrawer.LYRICS
                } else if (controller.mainRightDrawer.value == MainRightDrawer.LYRICS) {
                    controller.mainRightDrawer.value = MainRightDrawer.NONE
                }
            },
            onBackRequested = {
                if (isFullscreen) onToggleFullscreen(false)
                if (lyricsOpenNow || controller.nowPlayingLyricsOpen.value) {
                    controller.mainRightDrawer.value = MainRightDrawer.LYRICS
                }
                controller.nowPlayingOpen.value = false
            },
            onToggleWindowFullscreen = {
                onToggleFullscreen(!isFullscreen)
            },
        )
    }
    LaunchedEffect(open, isFullscreen) {
        if (open && (controller.nowPlayingLyricsOpen.value || controller.mainRightDrawer.value == MainRightDrawer.LYRICS)) {
            paneNonce++
            paneBridge.paneSelectionRequest = paneNonce to "LYRICS"
        }
    }
    LaunchedEffect(lyricsFocusRequest, open) {
        if (lyricsFocusRequest > 0 && open) {
            paneNonce++
            paneBridge.lyricsFocusRequest = lyricsFocusRequest
            paneBridge.paneSelectionRequest = paneNonce to "LYRICS"
        }
    }
    LaunchedEffect(mainFocusRequest) {
        if (mainFocusRequest > 0) {
            paneNonce++
            paneBridge.paneSelectionRequest = paneNonce to "MAIN"
        }
    }
    LaunchedEffect(isFullscreen) {
        paneBridge.isFullscreen = isFullscreen
    }

    var overlaySize by remember { mutableStateOf(IntSize.Zero) }
    var hoverTop by remember { mutableStateOf(false) }
    var hoverBottomLeft by remember { mutableStateOf(false) }
    var introRevealTop by remember { mutableStateOf(false) }
    LaunchedEffect(open, isFullscreen) {
        if (open) {
            introRevealTop = true
            kotlinx.coroutines.delay(2400L)
            introRevealTop = false
        } else {
            introRevealTop = false
        }
    }
    val density = LocalDensity.current

    AnimatedVisibility(
        visible = open,
        enter = scaleIn(
            initialScale = 0.86f,
            transformOrigin = TransformOrigin(0.5f, 0.92f),
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        ) + slideInVertically(
            initialOffsetY = { it / 6 },
            animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
        ) + fadeIn(tween(200)),
        exit = scaleOut(
            targetScale = 0.86f,
            transformOrigin = TransformOrigin(0.5f, 0.92f),
            animationSpec = tween(220),
        ) + slideOutVertically(
            targetOffsetY = { it / 6 },
            animationSpec = tween(220),
        ) + fadeOut(tween(170)),
    ) {
        CompositionLocalProvider(LocalNowPlayingPaneBridge provides paneBridge) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { overlaySize = it }
                    .onPointerEvent(PointerEventType.Move, pass = PointerEventPass.Initial) { event ->
                        val pos = event.changes.firstOrNull()?.position
                        if (pos != null && overlaySize.width > 0 && overlaySize.height > 0) {
                            val topZonePx = with(density) { 120.dp.toPx() }
                            val blWidthPx = with(density) { 420.dp.toPx() }
                            val blTopPx = overlaySize.height - with(density) { 120.dp.toPx() }
                            hoverTop = pos.y <= topZonePx
                            hoverBottomLeft = pos.x <= blWidthPx && pos.y >= blTopPx
                        }
                    }
                    .onPointerEvent(PointerEventType.Exit, pass = PointerEventPass.Initial) {
                        hoverTop = false
                        hoverBottomLeft = false
                    },
            ) {
                NowPlayingScreen(
                    song = activeSong,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    position = controller.audioEngine.playbackPosition,
                    durationMs = durationMs,
                    audioVersionSwitching = switching,
                    qualityUpgraded = false,
                    queue = queue,
                    queueIndex = queueIdx.coerceAtLeast(0),
                    hasPrevious = queue.isNotEmpty(),
                    hasNext = queue.isNotEmpty(),
                    repeatMode = repeatMode,
                    shuffleEnabled = shuffleEnabled,
                    autoplayEnabled = autoplayEnabled,
                    signedIn = signedIn,
                    accountName = account?.name ?: userName.ifBlank { null },
                    likeStatus = likeMap[activeSong.videoId] ?: LikeStatus.INDIFFERENT,
                    onToggleLike = { controller.toggleLike(activeSong) },
                    onPlayPause = controller::togglePlayPause,
                    onNext = controller::nextTrack,
                    onPrevious = controller::previousTrack,
                    previousRestarts = { controller.audioEngine.playbackPosition.positionMs > 4_000L },
                    currentPlaybackSong = { controller.currentSong.value },
                    onBlockedControl = {},
                    onSeek = controller::seekTo,
                    onSeekFraction = controller::seekFraction,
                    onToggleShuffle = controller::toggleShuffle,
                    onCycleRepeat = controller::cycleRepeat,
                    onToggleAutoplay = controller::toggleAutoplay,
                    onJumpTo = controller::jumpToQueueIndex,
                    onRemoveFromQueue = controller::removeFromQueue,
                    onMoveInQueue = controller::moveInQueue,
                    onClearQueue = controller::clearQueue,
                    onQueueSongMenu = { _, s -> controller.openSongMenu(s) },
                    onQueueAddAllToPlaylist = { list ->
                        list.firstOrNull()?.let { controller.songForPlaylistPicker.value = it }
                    },
                    onOpenMenu = { controller.openSongMenu(activeSong) },
                    onOpenAlbum = controller::openAlbum,
                    onOpenArtist = controller::openArtist,
                    onOpenPlaybackSource = { controller.nowPlayingOpen.value = false },
                    onListenTogether = {
                        if (isFullscreen) onToggleFullscreen(false)
                        controller.nowPlayingOpen.value = false
                        controller.openSettingsCategory("LISTEN_TOGETHER")
                    },
                    lyrics = lyrics,
                    lyricsSource = lyricsSource,
                    lyricsProviderStates = lyricsStates,
                    onSelectLyricsProvider = controller::selectLyricsProvider,
                    lyricsUnavailable = lyricsUnavailable,
                    lyricsOffsetOpen = lyricsOffsetOpen,
                    onDismissLyricsOffset = { controller.lyricsOffsetOpen.value = false },
                    windowWidth = maxWidth,
                    windowHeight = maxHeight,
                    menuOpen = { controller.songMenuTarget.value != null },
                )

                // Top bar (back dropdown, fullscreen, close): hidden cleanly until the cursor hovers near the top edge.
                // In video mode, FullscreenVideoPlayer already renders VideoCornerControls (HD + Fullscreen) at TopEnd,
                // so omit Main's TopEnd PiP/Fullscreen buttons to prevent overlapping top-right icons.
                val preferMusicOnly by controller.preferMusicOnly.collectAsState()
                val videoModeNow = !preferMusicOnly && activeSong.isVideo
                val topControlsAlpha by animateFloatAsState(
                    targetValue = if ((hoverTop || introRevealTop) && !videoModeNow) 1f else 0f,
                    animationSpec = tween(200),
                    label = "overlayTopControlsAlpha",
                )
                if (topControlsAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .zIndex(10f)
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(
                                start = 20.dp,
                                end = 20.dp,
                                top = if (isFullscreen) 14.dp else 36.dp,
                                bottom = 14.dp,
                            )
                            .alpha(topControlsAlpha),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GlassOverlayIconButton(
                                icon = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Back",
                                onClick = {
                                    if (isFullscreen) onToggleFullscreen(false)
                                    if (lyricsOpenNow || controller.nowPlayingLyricsOpen.value) {
                                        controller.mainRightDrawer.value = MainRightDrawer.LYRICS
                                    }
                                    controller.nowPlayingOpen.value = false
                                },
                            )
                            if (!videoModeNow) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    GlassOverlayIconButton(
                                        icon = Icons.Rounded.PictureInPictureAlt,
                                        contentDescription = "Mini Player (PiP)",
                                        onClick = {
                                            if (isFullscreen) onToggleFullscreen(false)
                                            controller.nowPlayingOpen.value = false
                                            controller.miniPlayerOpen.value = true
                                        },
                                    )
                                    GlassOverlayIconButton(
                                        icon = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                        contentDescription = if (isFullscreen) "Exit Full Screen" else "Full Screen",
                                        onClick = {
                                            onToggleFullscreen(!isFullscreen)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom-left hover pills: ONLY shown when hovering bottom-left on the Lyrics page.
                AnimatedVisibility(
                    visible = lyricsOpenNow && hoverBottomLeft && !videoModeNow,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 24.dp, bottom = 20.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassOverlayActionButton(
                            icon = Icons.Rounded.MusicNote,
                            label = "Current Playing",
                            onClick = {
                                paneNonce++
                                paneBridge.paneSelectionRequest = paneNonce to "MAIN"
                            },
                        )
                        GlassOverlayActionButton(
                            icon = Icons.Rounded.Lyrics,
                            label = "Lyrics",
                            onClick = {
                                paneNonce++
                                paneBridge.paneSelectionRequest = paneNonce to "LYRICS"
                            },
                        )
                        GlassOverlayActionButton(
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            label = "Queue",
                            onClick = {
                                paneNonce++
                                paneBridge.paneSelectionRequest = paneNonce to "QUEUE"
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassOverlayIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun GlassOverlayActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

@Composable
private fun DesktopFullscreenPlayerWindow(
    controller: DesktopAppController,
    windowIcon: BitmapPainter?,
    bounds: java.awt.Rectangle,
    onToggleFullscreen: (Boolean) -> Unit,
) {
    val fsState = rememberWindowState(
        placement = WindowPlacement.Floating,
        position = WindowPosition(bounds.x.dp, bounds.y.dp),
        size = DpSize(bounds.width.coerceAtLeast(960).dp, bounds.height.coerceAtLeast(600).dp),
    )
    Window(
        onCloseRequest = { onToggleFullscreen(false) },
        state = fsState,
        title = "VetroWave",
        icon = windowIcon,
        undecorated = true,
        resizable = false,
        onPreviewKeyEvent = { event ->
            if (event.type == KeyEventType.KeyDown) {
                when {
                    event.key == Key.Escape || event.key == Key.F11 || event.key == Key.F10 -> {
                        onToggleFullscreen(false)
                        true
                    }
                    event.isCtrlPressed && event.isShiftPressed && event.key == Key.F -> {
                        onToggleFullscreen(false)
                        true
                    }
                    event.key == Key.Spacebar -> {
                        controller.togglePlayPause()
                        true
                    }
                    else -> false
                }
            } else {
                false
            }
        },
    ) {
        LaunchedEffect(Unit) {
            javax.swing.SwingUtilities.invokeLater {
                this@Window.window.toFront()
                this@Window.window.requestFocus()
                this@Window.window.requestFocusInWindow()
            }
        }
        val themeMode by DesktopSettings.themeMode.collectAsState()
        val preset by DesktopSettings.vetroThemePreset.collectAsState()
        val glassStyle by DesktopSettings.glassStyle.collectAsState()
        val appFont by DesktopSettings.appFont.collectAsState()
        val accentArgb by DesktopSettings.accentColorArgb.collectAsState()
        val liquidGlass by DesktopSettings.liquidGlass.collectAsState()
        val progressiveBlur by DesktopSettings.progressiveBlur.collectAsState()
        val followArt by DesktopSettings.followAlbumArt.collectAsState()
        val customIsDark by DesktopSettings.customThemeIsDark.collectAsState()
        val customPrimary by DesktopSettings.customPrimaryArgb.collectAsState()
        val customSecondary by DesktopSettings.customSecondaryArgb.collectAsState()
        val customBackdrop by DesktopSettings.customBackdropArgb.collectAsState()
        val currentSong by controller.currentSong.collectAsState()
        val systemDark = isSystemInDarkTheme()
        val darkTheme = when (themeMode) {
            DesktopThemeMode.DARK -> true
            DesktopThemeMode.LIGHT -> false
            DesktopThemeMode.SYSTEM -> systemDark
        }
        val artPalette = rememberArtworkPalette(
            imageUrl = currentSong?.thumbnailUrl?.artworkAt(CARD_ART_PX),
            dark = darkTheme,
            artPx = CARD_ART_PX,
        )
        val themeSpec = resolveDesktopThemeSpec(
            preset = preset,
            darkTheme = darkTheme,
            customIsDark = customIsDark,
            customPrimaryArgb = customPrimary,
            customSecondaryArgb = customSecondary,
            customBackdropArgb = customBackdrop,
            followAlbumArt = followArt,
            albumPalette = if (currentSong != null) artPalette else null,
        )
        VetroDesktopTheme(
            darkTheme = darkTheme,
            spec = themeSpec,
            glassStyle = glassStyle,
            accentColorArgb = accentArgb,
            appFont = appFont,
            liquidGlass = liquidGlass,
            progressiveBlur = progressiveBlur,
        ) {
            val fsAnim = remember { Animatable(0.91f) }
            val fsAlpha = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                launch {
                    fsAnim.animateTo(
                        1f,
                        spring(dampingRatio = 0.66f, stiffness = Spring.StiffnessMediumLow),
                    )
                }
                launch { fsAlpha.animateTo(1f, tween(170)) }
            }
            val fullscreenHaze = rememberDesktopHazeState()
            CompositionLocalProvider(
                LocalContentColor provides Color.White,
                LocalDesktopWorkspaceHaze provides fullscreenHaze,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .graphicsLayer {
                            scaleX = fsAnim.value
                            scaleY = fsAnim.value
                            alpha = fsAlpha.value
                            transformOrigin = TransformOrigin.Center
                        },
                ) {
                    Box(modifier = Modifier.fillMaxSize().hazeSource(state = fullscreenHaze, zIndex = 0f)) {
                        NowPlayingOverlay(
                            controller = controller,
                            isFullscreen = true,
                            onToggleFullscreen = onToggleFullscreen,
                        )
                    }
                    DesktopModals(controller = controller)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun androidx.compose.ui.window.FrameWindowScope.DesktopFramelessTitleBarOverlay(
    darkTheme: Boolean,
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
) {
    val captionInk = if (darkTheme) Color.White.copy(alpha = 0.88f) else Color(0xFF151820).copy(alpha = 0.86f)
    val hoverBg = if (darkTheme) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(90f),
    ) {
        WindowDraggableArea(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 138.dp)
                .height(22.dp)
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                    onDoubleClick = onToggleMaximize,
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .height(30.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DesktopWindowCaptionButton(
                kind = 0,
                tint = captionInk,
                hoverBg = hoverBg,
                isClose = false,
                onClick = onMinimize,
            )
            DesktopWindowCaptionButton(
                kind = if (isMaximized) 2 else 1,
                tint = captionInk,
                hoverBg = hoverBg,
                isClose = false,
                onClick = onToggleMaximize,
            )
            DesktopWindowCaptionButton(
                kind = 3,
                tint = captionInk,
                hoverBg = hoverBg,
                isClose = true,
                onClick = onClose,
            )
        }
    }
}

@Composable
private fun DesktopWindowCaptionButton(
    kind: Int, // 0 = min, 1 = max, 2 = restore, 3 = close
    tint: Color,
    hoverBg: Color,
    isClose: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bg = when {
        hovered && isClose -> Color(0xFFD93838).copy(alpha = 0.90f)
        hovered -> hoverBg
        else -> Color.Transparent
    }
    val fg = if (hovered && isClose) Color.White else tint
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(44.dp)
            .height(30.dp)
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Canvas(modifier = Modifier.size(10.dp)) {
            val s = 1.15.dp.toPx()
            when (kind) {
                0 -> drawLine(
                    fg,
                    androidx.compose.ui.geometry.Offset(0f, size.height * 0.5f),
                    androidx.compose.ui.geometry.Offset(size.width, size.height * 0.5f),
                    s,
                )
                1 -> drawRect(
                    fg,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = s),
                )
                2 -> {
                    val off = 2.dp.toPx()
                    drawRect(
                        fg,
                        topLeft = androidx.compose.ui.geometry.Offset(0f, off),
                        size = androidx.compose.ui.geometry.Size(size.width - off, size.height - off),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = s),
                    )
                    drawLine(fg, androidx.compose.ui.geometry.Offset(off, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), s)
                    drawLine(fg, androidx.compose.ui.geometry.Offset(size.width, 0f), androidx.compose.ui.geometry.Offset(size.width, size.height - off), s)
                }
                else -> {
                    drawLine(fg, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, size.height), s)
                    drawLine(fg, androidx.compose.ui.geometry.Offset(size.width, 0f), androidx.compose.ui.geometry.Offset(0f, size.height), s)
                }
            }
        }
    }
}
