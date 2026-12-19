package me.priyanshu.vetrowave.desktop

import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.UserPlaylist
import me.priyanshu.vetrowave.desktop.connect.DesktopWifiAndConnect
import me.priyanshu.vetrowave.desktop.state.DesktopAppController
import me.priyanshu.vetrowave.desktop.state.DesktopBarStyle
import me.priyanshu.vetrowave.desktop.state.DesktopPlayerLayout
import me.priyanshu.vetrowave.desktop.state.PersistedDesktopConfig
import me.priyanshu.vetrowave.desktop.tray.DesktopTrayManager
import me.priyanshu.vetrowave.desktop.ui.DesktopWindowsMedia
import me.priyanshu.vetrowave.desktop.update.DesktopSelfUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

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

    @Test
    fun `detailPageGradient defaults to true`() {
        val defaults = PersistedDesktopConfig()
        assertTrue(defaults.detailPageGradient)
    }

    @Test
    fun `self updater strips markdown images and formatting from release notes`() {
        val raw = """
            ## VetroWave Desktop v2.0.3

            ![VetroWave Feature Highlights](https://raw.githubusercontent.com/org/repo/main/banner.png)

            ### What's New in v2.0.3
            - **Live Wi-Fi Sizes:** Shows sizes in `GB / MB`.
            - See [GitHub](https://github.com/org/repo) for details.
        """.trimIndent()
        val formatted = DesktopSelfUpdater.formatReleaseNotes(raw)
        assertFalse(formatted.contains("!["))
        assertFalse(formatted.contains("https://"))
        assertFalse(formatted.contains("**"))
        assertFalse(formatted.contains("##"))
        assertTrue(formatted.contains("• Live Wi-Fi Sizes: Shows sizes in GB / MB."))
        assertTrue(formatted.contains("• See GitHub for details."))
    }

    @Test
    fun `self updater prefers portable zip asset over setup or msi for zero-prompt install`() {
        val payload = """
            [
              {
                "tag_name": "v2.0.4",
                "html_url": "https://github.com/priyanshuujoshi/VetroWave-Desktop/releases/tag/v2.0.4",
                "body": "### What's New\n- Self update",
                "assets": [
                  { "name": "VetroWave-Desktop-v2.0.4-win-x64.msi", "browser_download_url": "https://example/app.msi", "size": 760000 },
                  { "name": "VetroWave-Desktop-v2.0.4-win-x64-portable.zip", "browser_download_url": "https://example/app.zip", "size": 150000000 },
                  { "name": "VetroWave-Desktop-v2.0.4-win-x64-setup.exe", "browser_download_url": "https://example/setup.exe", "size": 154000 }
                ]
              }
            ]
        """.trimIndent()
        val parsed = DesktopSelfUpdater.parseReleaseFromGitHubJson(payload, "2.0.3")
        assertNotNull(parsed)
        assertEquals("VetroWave-Desktop-v2.0.4-win-x64-portable.zip", parsed!!.assetName)
        assertEquals("https://example/app.zip", parsed.assetUrl)
        assertTrue(parsed.notes.contains("• Self update"))
    }

    @Test
    fun `self updater extracts staged zip with VetroWave prefix and builds updater script`() {
        val tmpRoot = Files.createTempDirectory("vw_updater_test").toFile()
        try {
            val zipFile = File(tmpRoot, "update.zip")
            ZipOutputStream(zipFile.outputStream()).use { zos ->
                zos.putNextEntry(ZipEntry("VetroWave/VetroWave.exe"))
                zos.write("exe-bytes".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("VetroWave/app/desktop-2.0.4.jar"))
                zos.write("jar-bytes".toByteArray())
                zos.closeEntry()
            }
            val stageDir = DesktopSelfUpdater.extractStagedZip(zipFile, File(tmpRoot, "staged"))
            assertTrue(File(stageDir, "VetroWave.exe").isFile)
            assertTrue(File(stageDir, "app/desktop-2.0.4.jar").isFile)

            val script = DesktopSelfUpdater.buildApplyUpdatePowerShellScript(
                targetPid = 12345L,
                installDir = File(tmpRoot, "install"),
                stagedDir = stageDir,
                archiveFile = zipFile,
                newVersion = "v2.0.4",
                logFile = File(tmpRoot, "apply.log"),
            )
            assertTrue(script.contains("\$targetPid = 12345"))
            assertTrue(script.contains("\$newVersion = '2.0.4'"))
            assertTrue(script.contains("Start-Process -FilePath \$exePath"))
        } finally {
            tmpRoot.deleteRecursively()
        }
    }

    @Test
    fun `mergeYouTubePlaylistCards combines libraryPlaylists userPlaylists and shelves with VL normalization`() {
        val likedMusic = ShelfItem("Liked Music", "Auto playlist", null, null, "VLLM")
        val savedMix = ShelfItem("Late Night Mix", "24 songs", null, null, "VLRDCLAK5uy_abc")
        val createdFull = UserPlaylist("PL_CREATED_1", "Road Trip", "20 songs", null)
        val duplicateWithBareId = ShelfItem("Road Trip", "20 songs", null, null, "PL_CREATED_1")
        val shelfPlaylist = ShelfItem("Focus Beats", "15 songs", null, null, "VLPL_FOCUS")

        val mergedBeforeLibrary = DesktopAppController.mergeYouTubePlaylistCards(
            libraryPlaylists = listOf(likedMusic, savedMix),
            userPlaylists = listOf(createdFull),
            libraryPage = null,
        )
        assertEquals(listOf("VLLM", "VLRDCLAK5uy_abc", "VLPL_CREATED_1"), mergedBeforeLibrary.map { it.browseId })

        val libraryPage = LibraryPage(
            likedSongs = emptyList(),
            librarySongs = emptyList(),
            shelves = listOf(HomeShelf(YtMusicRepository.PLAYLISTS_SHELF, listOf(duplicateWithBareId, shelfPlaylist))),
        )
        val mergedWithLibrary = DesktopAppController.mergeYouTubePlaylistCards(
            libraryPlaylists = listOf(likedMusic, savedMix),
            userPlaylists = listOf(createdFull),
            libraryPage = libraryPage,
        )
        assertEquals(
            listOf("VLLM", "VLRDCLAK5uy_abc", "VLPL_CREATED_1", "VLPL_FOCUS"),
            mergedWithLibrary.map { it.browseId },
        )
    }

    @Test
    fun `persisted config stores optional selected google channel fields`() {
        val defaults = PersistedDesktopConfig()
        assertEquals(null, defaults.channelPageId)
        assertEquals(null, defaults.channelDataSyncId)
        assertEquals(null, defaults.channelAuthUser)
    }

    @Test
    fun `self updater extracts backslash directory entries and strips inline kbd html tags`() {
        val tmpRoot = Files.createTempDirectory("vw_backslash_zip_test").toFile()
        try {
            val zipFile = File(tmpRoot, "backslash-update.zip")
            ZipOutputStream(zipFile.outputStream()).use { zos ->
                zos.putNextEntry(ZipEntry("VetroWave\\"))
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("VetroWave\\VetroWave.exe"))
                zos.write("exe-bytes".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("VetroWave\\app\\"))
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("VetroWave\\app\\desktop-2.0.6.jar"))
                zos.write("jar-bytes".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("VetroWave\\runtime\\"))
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("VetroWave\\runtime\\legal\\"))
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("VetroWave\\runtime\\legal\\java.base\\"))
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("VetroWave\\runtime\\legal\\java.base\\ADDITIONAL_LICENSE_INFO"))
                zos.write("GPLv2+CPE".toByteArray())
                zos.closeEntry()
            }
            val stageDir = DesktopSelfUpdater.extractStagedZip(zipFile, File(tmpRoot, "staged"))
            val licenseFile = File(stageDir, "runtime/legal/java.base/ADDITIONAL_LICENSE_INFO")
            assertTrue(licenseFile.isFile)
            assertEquals("GPLv2+CPE", licenseFile.readText())

            val notes = DesktopSelfUpdater.formatReleaseNotes(
                "- Press <kbd>F1</kbd> or go to Settings -> Updates.",
            )
            assertFalse(notes.contains("<kbd>"))
            assertFalse(notes.contains("</kbd>"))
            assertTrue(notes.contains("• Press F1 or go to Settings -> Updates."))
        } finally {
            tmpRoot.deleteRecursively()
        }
    }
}
