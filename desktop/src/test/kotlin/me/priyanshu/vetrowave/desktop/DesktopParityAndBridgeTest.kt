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
}
