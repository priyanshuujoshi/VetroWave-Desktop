package me.priyanshu.vetrowave.desktop

import me.priyanshu.vetrowave.desktop.connect.DesktopWifiAndConnect
import me.priyanshu.vetrowave.desktop.state.DesktopBarStyle
import me.priyanshu.vetrowave.desktop.state.DesktopPlayerLayout
import me.priyanshu.vetrowave.desktop.state.PersistedDesktopConfig
import me.priyanshu.vetrowave.desktop.tray.DesktopTrayManager
import me.priyanshu.vetrowave.desktop.ui.DesktopWindowsMedia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopParityAndBridgeTest {

    @Test
    fun `persisted config defaults match desktop centered player and top bar options`() {
        val defaults = PersistedDesktopConfig()
        assertEquals(DesktopPlayerLayout.CENTERED.name, defaults.playerLayout)
        assertEquals(DesktopBarStyle.TOP_BAR.name, defaults.barStyle)
        assertTrue(defaults.minimizeToTray)
        assertFalse(defaults.vetroPerfectOutput)
    }

    @Test
    fun `bundled smtc native bridge resource exists for Windows WacOS integration`() {
        val stream = DesktopWindowsMedia::class.java.getResourceAsStream("/native/win-x86_64/vetrowave_smtc.dll")
        assertNotNull("Expected vetrowave_smtc.dll bundled resource", stream)
        stream?.close()
    }

    @Test
    fun `wifi connect received directory points to Music VetroWave`() {
        val dir = DesktopWifiAndConnect.receivedDir
        assertEquals("VetroWave", dir.name)
        assertEquals("Music", dir.parentFile?.name)
    }

    @Test
    fun `tray manager support probe does not throw`() {
        // Return value depends on headless CI/desktop session, but probing must never throw.
        DesktopTrayManager.isSupported()
    }

    @Test
    fun `wifi connect formatTransferBytes formats B KB MB and GB accurately`() {
        assertEquals("0 B", DesktopWifiAndConnect.formatTransferBytes(-5L))
        assertEquals("0 B", DesktopWifiAndConnect.formatTransferBytes(0L))
        assertEquals("256 B", DesktopWifiAndConnect.formatTransferBytes(256L))
        assertEquals("2.0 KB", DesktopWifiAndConnect.formatTransferBytes(2048L))
        assertEquals("1.0 MB", DesktopWifiAndConnect.formatTransferBytes(1024L * 1024L))
        assertEquals("2.25 GB", DesktopWifiAndConnect.formatTransferBytes((2.25 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun `wifi connect transferProgress calculates bounded fraction and percent`() {
        val tp = DesktopWifiAndConnect.TransferProgress(
            fileId = "id1",
            fileName = "master.flac",
            direction = DesktopWifiAndConnect.TransferDirection.SEND,
            bytesTransferred = 50_000_000L,
            totalBytes = 200_000_000L,
            fileIndex = 1,
            fileCount = 3,
            batchTransferredBytes = 50_000_000L,
            batchTotalBytes = 400_000_000L,
        )
        assertEquals(0.25f, tp.fraction, 0.001f)
        assertEquals(25, tp.percent)
        assertEquals(0.125f, tp.batchFraction, 0.001f)
    }
}
