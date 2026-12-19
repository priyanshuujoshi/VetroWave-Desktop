package me.priyanshu.vetrowave.desktop.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import me.priyanshu.vetrowave.desktop.state.DesktopReleaseInfo
import java.io.File
import java.util.Locale
import java.util.zip.ZipFile

/**
 * Self-contained Windows Desktop self-updater utilities:
 * - Selects the best self-updatable GitHub Release asset (`portable.zip` first, `.exe`/`.msi` fallback)
 * - Extracts `.zip` releases safely into a verified staging directory while the app is still running
 * - Formats raw GitHub Markdown changelogs into clean native dialog text
 * - Launches a hidden PowerShell swap script that waits for app exit, swaps runtime files cleanly,
 *   updates HKCU Windows uninstall metadata, cleans temp files, and relaunches `VetroWave.exe`.
 */
object DesktopSelfUpdater {

    data class StagedUpdate(
        val archiveFile: File,
        val stagedDir: File?,
        val kind: Kind,
    ) {
        enum class Kind { PORTABLE_ZIP, SETUP_EXE, MSI, OTHER }
    }

    private val markdownImageRegex = Regex("!\\[[^\\]]*]\\([^)]*\\)")
    private val markdownLinkRegex = Regex("\\[([^\\]]+)]\\([^)]+\\)")
    private val htmlTagRegex = Regex("</?[a-zA-Z][^>]*>")
    private val headingPrefixRegex = Regex("^#{1,6}\\s*")
    private val bulletPrefixRegex = Regex("^[-*]\\s+")

    fun formatReleaseNotes(rawNotes: String): String {
        if (rawNotes.isBlank()) return "Latest VetroWave Desktop release on GitHub."
        val cleanedLines = mutableListOf<String>()
        var previousBlank = true
        for (rawLine in rawNotes.lines()) {
            var line = rawLine.trim()
            if (markdownImageRegex.matches(line)) continue
            line = markdownImageRegex.replace(line, "").trim()
            if (line.isEmpty()) {
                if (!previousBlank && cleanedLines.isNotEmpty()) {
                    cleanedLines += ""
                    previousBlank = true
                }
                continue
            }
            line = markdownLinkRegex.replace(line, "$1")
            line = htmlTagRegex.replace(line, "")
            line = headingPrefixRegex.replace(line, "")
            line = bulletPrefixRegex.replace(line, "• ")
            line = line.replace("**", "").replace("__", "").replace("`", "")
            line = line.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").trim()
            if (line.isNotEmpty()) {
                cleanedLines += line
                previousBlank = false
            }
        }
        return cleanedLines.joinToString("\n").trim().ifBlank { "Latest VetroWave Desktop release on GitHub." }
    }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
            safe >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
            safe >= 1024L -> String.format(Locale.US, "%.0f KB", safe / 1024.0)
            else -> "$safe B"
        }
    }

    fun selectPreferredAsset(assets: List<JsonObject>): JsonObject? {
        val eligible = assets.filter { asset ->
            val name = asset["name"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.ROOT).orEmpty()
            !name.endsWith(".apk") && (
                (name.endsWith(".zip") && (name.contains("win") || name.contains("desktop") || name.contains("vetrowave"))) ||
                    name.endsWith(".exe") ||
                    name.endsWith(".msi")
                )
        }
        if (eligible.isEmpty()) return null
        return eligible.firstOrNull { a ->
            val n = a["name"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.ROOT).orEmpty()
            n.endsWith("-portable.zip") || n.endsWith(".zip")
        } ?: eligible.firstOrNull { a ->
            a["name"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.ROOT).orEmpty().endsWith(".exe")
        } ?: eligible.first()
    }

    fun parseReleaseFromGitHubJson(jsonBody: String, fallbackVersion: String): DesktopReleaseInfo? {
        val parser = Json { ignoreUnknownKeys = true }
        val releases = parser.parseToJsonElement(jsonBody).jsonArray.map { it.jsonObject }
        val desktopRelease = releases.firstOrNull { relObj ->
            val assets = relObj["assets"]?.jsonArray.orEmpty().map { it.jsonObject }
            selectPreferredAsset(assets) != null
        } ?: return null

        val tag = desktopRelease["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val htmlUrl = desktopRelease["html_url"]?.jsonPrimitive?.contentOrNull
            ?: "https://github.com/priyanshuujoshi/VetroWave-Desktop/releases"
        val notes = desktopRelease["body"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val assets = desktopRelease["assets"]?.jsonArray.orEmpty().map { it.jsonObject }
        val picked = selectPreferredAsset(assets) ?: return null

        return DesktopReleaseInfo(
            version = tag.ifBlank { fallbackVersion },
            releaseUrl = htmlUrl,
            assetName = picked["name"]?.jsonPrimitive?.contentOrNull,
            assetUrl = picked["browser_download_url"]?.jsonPrimitive?.contentOrNull,
            assetSize = picked["size"]?.jsonPrimitive?.longOrNull,
            notes = formatReleaseNotes(notes),
        )
    }

    fun detectInstallDir(
        processCommand: String? = runCatching { ProcessHandle.current().info().command().orElse(null) }.getOrNull(),
        appDirProperty: String? = System.getProperty("app.dir"),
        localAppDataEnv: String? = System.getenv("LOCALAPPDATA"),
    ): File? {
        val candidates = buildList {
            processCommand?.takeIf { it.isNotBlank() }?.let { cmd ->
                val f = File(cmd)
                if (f.name.equals("VetroWave.exe", ignoreCase = true)) {
                    f.parentFile?.let(::add)
                }
            }
            appDirProperty?.takeIf { it.isNotBlank() }?.let { prop ->
                val f = File(prop)
                f.parentFile?.let(::add)
                add(f)
            }
            localAppDataEnv?.takeIf { it.isNotBlank() }?.let { lad ->
                add(File(lad, "VetroWave"))
            }
        }
        return candidates.firstOrNull { dir ->
            File(dir, "VetroWave.exe").isFile
        }
    }

    fun extractStagedZip(zipFile: File, targetStageDir: File): File {
        if (targetStageDir.exists()) targetStageDir.deleteRecursively()
        targetStageDir.mkdirs()
        val rootCanonical = targetStageDir.canonicalPath.trimEnd(File.separatorChar) + File.separator
        ZipFile(zipFile).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                var rel = entry.name.replace('\\', '/')
                if (rel.startsWith("VetroWave/", ignoreCase = true)) {
                    rel = rel.substring("VetroWave/".length)
                }
                if (rel.isEmpty() || rel == "/") continue
                val isDir = entry.isDirectory || rel.endsWith("/")
                val cleanRel = rel.trimEnd('/')
                if (cleanRel.isEmpty()) continue
                val dest = File(targetStageDir, cleanRel.replace('/', File.separatorChar))
                val destCanonical = dest.canonicalPath
                if (!destCanonical.startsWith(rootCanonical, ignoreCase = true) && destCanonical != targetStageDir.canonicalPath) {
                    throw SecurityException("Blocked unsafe zip entry: ${entry.name}")
                }
                if (isDir) {
                    if (dest.isFile) dest.delete()
                    dest.mkdirs()
                } else {
                    dest.parentFile?.let { parent ->
                        if (parent.isFile) parent.delete()
                        parent.mkdirs()
                    }
                    zip.getInputStream(entry).use { input ->
                        dest.outputStream().use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
                    }
                }
            }
        }
        val exe = File(targetStageDir, "VetroWave.exe")
        val appFolder = File(targetStageDir, "app")
        check(exe.isFile && appFolder.isDirectory) {
            "Update package is incomplete (VetroWave.exe or app runtime missing)."
        }
        return targetStageDir
    }

    fun prepareDownloadedUpdate(file: File, version: String, updatesDir: File): StagedUpdate {
        val lower = file.name.lowercase(Locale.ROOT)
        return when {
            lower.endsWith(".zip") -> {
                val cleanTag = version.replace(Regex("[^A-Za-z0-9._-]"), "_")
                val stageDir = File(updatesDir, "staged-$cleanTag")
                extractStagedZip(file, stageDir)
                StagedUpdate(file, stageDir, StagedUpdate.Kind.PORTABLE_ZIP)
            }
            lower.endsWith(".exe") -> StagedUpdate(file, null, StagedUpdate.Kind.SETUP_EXE)
            lower.endsWith(".msi") -> StagedUpdate(file, null, StagedUpdate.Kind.MSI)
            else -> StagedUpdate(file, null, StagedUpdate.Kind.OTHER)
        }
    }

    fun escapePsSingleQuoted(value: String): String = value.replace("'", "''")

    fun buildApplyUpdatePowerShellScript(
        targetPid: Long,
        installDir: File,
        stagedDir: File,
        archiveFile: File,
        newVersion: String,
        logFile: File,
    ): String {
        val cleanVersion = escapePsSingleQuoted(newVersion.removePrefix("v").trim())
        val inst = escapePsSingleQuoted(installDir.absolutePath)
        val stage = escapePsSingleQuoted(stagedDir.absolutePath)
        val zip = escapePsSingleQuoted(archiveFile.absolutePath)
        val log = escapePsSingleQuoted(logFile.absolutePath)
        return buildString {
            appendLine("\$ErrorActionPreference = 'Stop'")
            appendLine("\$targetPid = $targetPid")
            appendLine("\$installDir = '$inst'")
            appendLine("\$stagedDir = '$stage'")
            appendLine("\$zipFile = '$zip'")
            appendLine("\$newVersion = '$cleanVersion'")
            appendLine("\$exePath = Join-Path \$installDir 'VetroWave.exe'")
            appendLine("\$logFile = '$log'")
            appendLine("try { Start-Transcript -Path \$logFile -Force | Out-Null } catch {}")
            appendLine("try {")
            appendLine("    \$deadline = (Get-Date).AddSeconds(18)")
            appendLine("    while ((Get-Date) -lt \$deadline) {")
            appendLine("        \$proc = Get-Process -Id \$targetPid -ErrorAction SilentlyContinue")
            appendLine("        if (-not \$proc) { break }")
            appendLine("        Start-Sleep -Milliseconds 250")
            appendLine("    }")
            appendLine("    Get-Process -Name 'VetroWave' -ErrorAction SilentlyContinue | ForEach-Object {")
            appendLine("        try { if (\$_.Id -eq \$targetPid -or (\$_.Path -and \$_.Path -like \"\$installDir*\")) { Stop-Process -Id \$_.Id -Force -ErrorAction SilentlyContinue } } catch {}")
            appendLine("    }")
            appendLine("    Start-Sleep -Milliseconds 500")
            appendLine("    foreach (\$sub in @('app', 'runtime')) {")
            appendLine("        \$srcSub = Join-Path \$stagedDir \$sub")
            appendLine("        \$dstSub = Join-Path \$installDir \$sub")
            appendLine("        if ((Test-Path \$srcSub) -and (Test-Path \$dstSub)) {")
            appendLine("            for (\$attempt = 0; \$attempt -lt 8; \$attempt++) {")
            appendLine("                try { Remove-Item -Path \$dstSub -Recurse -Force; break } catch { Start-Sleep -Milliseconds 400 }")
            appendLine("            }")
            appendLine("        }")
            appendLine("    }")
            appendLine("    Get-ChildItem -Path \$stagedDir -Force | ForEach-Object {")
            appendLine("        \$dstItem = Join-Path \$installDir \$_.Name")
            appendLine("        for (\$attempt = 0; \$attempt -lt 5; \$attempt++) {")
            appendLine("            try { Copy-Item -Path \$_.FullName -Destination \$dstItem -Recurse -Force; break } catch { Start-Sleep -Milliseconds 350 }")
            appendLine("        }")
            appendLine("    }")
            appendLine("    foreach (\$regPath in @('HKCU:\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\VetroWave', 'HKCU:\\Software\\VetroWave')) {")
            appendLine("        if (Test-Path \$regPath) {")
            appendLine("            if (\$regPath -like '*Uninstall*') { try { Set-ItemProperty -Path \$regPath -Name 'DisplayVersion' -Value \$newVersion } catch {} }")
            appendLine("            else { try { Set-ItemProperty -Path \$regPath -Name 'MsiInstalledVersion' -Value \$newVersion } catch {} }")
            appendLine("        }")
            appendLine("    }")
            appendLine("    if (Test-Path \$exePath) {")
            appendLine("        Start-Process -FilePath \$exePath -WorkingDirectory \$installDir")
            appendLine("    }")
            appendLine("    try { Remove-Item -Path \$stagedDir -Recurse -Force -ErrorAction SilentlyContinue } catch {}")
            appendLine("    try { if (\$zipFile -and (Test-Path \$zipFile)) { Remove-Item -Path \$zipFile -Force -ErrorAction SilentlyContinue } } catch {}")
            appendLine("} finally {")
            appendLine("    try { Stop-Transcript | Out-Null } catch {}")
            appendLine("}")
        }
    }

    fun launchStagedUpdateAndScheduleRestart(
        staged: StagedUpdate,
        newVersion: String,
        updatesDir: File,
        onBeforeExit: () -> Unit,
    ): Result<Unit> = runCatching {
        val os = System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT)
        require(os.contains("win")) { "Self-update installer requires Windows." }
        val installDir = detectInstallDir()
        when (staged.kind) {
            StagedUpdate.Kind.PORTABLE_ZIP -> {
                val stagedDir = requireNotNull(staged.stagedDir) { "Staged directory is missing." }
                val targetDir = installDir ?: File(
                    System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"),
                    "VetroWave",
                ).apply { mkdirs() }
                val pid = ProcessHandle.current().pid()
                val psFile = File(updatesDir, "apply_update.ps1")
                val logFile = File(updatesDir, "apply_update.log")
                psFile.writeText(
                    buildApplyUpdatePowerShellScript(
                        targetPid = pid,
                        installDir = targetDir,
                        stagedDir = stagedDir,
                        archiveFile = staged.archiveFile,
                        newVersion = newVersion,
                        logFile = logFile,
                    ),
                    Charsets.UTF_8,
                )
                val vbsFile = File(updatesDir, "launch_updater.vbs")
                val safePsPath = psFile.absolutePath.replace("\"", "\"\"")
                vbsFile.writeText(
                    "Set sh = CreateObject(\"WScript.Shell\")\r\n" +
                        "sh.Run \"powershell.exe -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File \" & Chr(34) & \"$safePsPath\" & Chr(34), 0, False\r\n",
                    Charsets.UTF_8,
                )
                val started = runCatching {
                    ProcessBuilder("wscript.exe", "//B", "//NOLOGO", vbsFile.absolutePath)
                        .directory(updatesDir)
                        .start()
                }.getOrElse {
                    ProcessBuilder(
                        "powershell.exe",
                        "-NoProfile",
                        "-ExecutionPolicy",
                        "Bypass",
                        "-WindowStyle",
                        "Hidden",
                        "-File",
                        psFile.absolutePath,
                    ).directory(updatesDir).start()
                }
                check(started.isAlive || runCatching { started.exitValue() == 0 }.getOrDefault(false)) {
                    "Could not start VetroWave updater worker."
                }
                onBeforeExit()
            }
            StagedUpdate.Kind.SETUP_EXE -> {
                ProcessBuilder(staged.archiveFile.absolutePath, "--silent", "--launch")
                    .directory(staged.archiveFile.parentFile)
                    .start()
                onBeforeExit()
            }
            StagedUpdate.Kind.MSI -> {
                ProcessBuilder("msiexec.exe", "/i", staged.archiveFile.absolutePath, "/qn")
                    .directory(staged.archiveFile.parentFile)
                    .start()
                onBeforeExit()
            }
            StagedUpdate.Kind.OTHER -> {
                error("Unsupported update package: ${staged.archiveFile.name}")
            }
        }
    }
}
