package me.priyanshu.vetrowave.desktop.connect

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import me.priyanshu.vetrowave.desktop.state.DesktopAppController
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Offline 2-way LAN Wi-Fi File Transfer & VetroWave Connect bridge for Windows Desktop.
 *
 * Compatible 1:1 with VetroWave Mobile `v2.0.3` (`WifiDropServer`):
 * - Listens/answers UDP LAN discovery (`8786` `VETROWAVE_DROP_DISCOVER_V1`) without internet.
 * - Serves `/api/info`, `/api/file/{id}`, `/upload`, and `/connect/...` remote playback control.
 * - Saves incoming files directly into `%USERPROFILE%\Music\VetroWave` sorted newest-first.
 */
object DesktopWifiAndConnect {

    private const val DISCOVERY_UDP_PORT = 8786
    private const val UDP_PROBE_MAGIC = "VETROWAVE_DROP_DISCOVER_V1"
    private const val UDP_REPLY_PREFIX = "VETROWAVE_DROP_PEER_V1:"
    private val PORT_RANGE = 8787..8799
    private val ALLOWED_EXTENSIONS = setOf("mp3", "flac", "m4a", "mp4", "ogg", "opus", "wav", "aac", "dsf", "dff")
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    data class RemoteSharedFile(
        val id: String,
        val name: String,
        val sizeBytes: Long,
    )

    @Serializable
    data class ApiInfoPayload(
        val deviceId: String,
        val deviceName: String,
        val platform: String = "windows",
        val files: List<RemoteSharedFile> = emptyList(),
        val playingTitle: String? = null,
        val playingArtist: String? = null,
        val playingVideoId: String? = null,
        val isPlaying: Boolean = false,
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
    )

    @Serializable
    data class ConnectCommandPayload(
        val action: String,
        val valueMs: Long? = null,
        val volume: Float? = null,
    )

    data class NearbyPhonePeer(
        val deviceId: String,
        val deviceName: String,
        val baseUrl: String,
        val files: List<RemoteSharedFile>,
        val playingTitle: String? = null,
        val playingArtist: String? = null,
        val isPlaying: Boolean = false,
    )

    data class StagedLocalFile(
        val id: String,
        val file: File,
    )

    data class ReceivedDesktopFile(
        val file: File,
        val sizeBytes: Long,
        val timestampMs: Long,
    )

    private val localDeviceId = UUID.randomUUID().toString().take(12)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var server: HttpServer? = null
    private var udpJob: Job? = null
    private var discoveryJob: Job? = null
    private var controllerRef: DesktopAppController? = null

    val receivedDir: File
        get() = File(File(System.getProperty("user.home"), "Music"), "VetroWave").apply { mkdirs() }

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _url = MutableStateFlow<String?>(null)
    val url: StateFlow<String?> = _url.asStateFlow()

    private val _stagedFiles = MutableStateFlow<List<StagedLocalFile>>(emptyList())
    val stagedFiles: StateFlow<List<StagedLocalFile>> = _stagedFiles.asStateFlow()

    private val _nearbyPeers = MutableStateFlow<List<NearbyPhonePeer>>(emptyList())
    val nearbyPeers: StateFlow<List<NearbyPhonePeer>> = _nearbyPeers.asStateFlow()

    private val _discovering = MutableStateFlow(false)
    val discovering: StateFlow<Boolean> = _discovering.asStateFlow()

    private val _receivedFiles = MutableStateFlow<List<ReceivedDesktopFile>>(emptyList())
    val receivedFiles: StateFlow<List<ReceivedDesktopFile>> = _receivedFiles.asStateFlow()

    private val _transferring = MutableStateFlow(false)
    val transferring: StateFlow<Boolean> = _transferring.asStateFlow()

    fun attachController(controller: DesktopAppController) {
        controllerRef = controller
        refreshReceivedFiles()
    }

    fun start(controller: DesktopAppController? = controllerRef) {
        if (controller != null) controllerRef = controller
        if (_running.value) return
        scope.launch {
            val host = localLanIpv4()
            for (port in PORT_RANGE) {
                val created = runCatching {
                    HttpServer.create(InetSocketAddress(port), 0).apply {
                        executor = Executors.newCachedThreadPool()
                        createContext("/") { handleRoot(it) }
                        createContext("/api/info") { handleInfo(it) }
                        createContext("/api/file/") { handleDownloadFile(it) }
                        createContext("/upload") { handleUpload(it) }
                        createContext("/connect/command") { handleConnectCommand(it) }
                        start()
                    }
                }.getOrNull()
                if (created != null) {
                    server = created
                    val baseUrl = "http://$host:$port"
                    _url.value = baseUrl
                    _running.value = true
                    startUdpResponder(baseUrl)
                    refreshReceivedFiles()
                    return@launch
                }
            }
        }
    }

    fun stop() {
        udpJob?.cancel()
        udpJob = null
        server?.stop(0)
        server = null
        _running.value = false
        _url.value = null
    }

    fun refreshReceivedFiles() {
        val list = receivedDir.listFiles()
            ?.asSequence()
            ?.filter { it.isFile && !it.name.endsWith(".part") && it.length() > 0L }
            ?.sortedWith(compareByDescending<File> { it.lastModified() }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            ?.map { ReceivedDesktopFile(it, it.length(), it.lastModified()) }
            ?.toList()
            ?: emptyList()
        _receivedFiles.value = list
    }

    fun stageFiles(files: List<File>) {
        val valid = files.filter { it.isFile && it.canRead() }
        if (valid.isEmpty()) return
        val existingPaths = _stagedFiles.value.map { it.file.absolutePath }.toSet()
        val added = valid.filter { it.absolutePath !in existingPaths }.map {
            StagedLocalFile(UUID.randomUUID().toString().take(8), it)
        }
        if (added.isNotEmpty()) {
            _stagedFiles.value = _stagedFiles.value + added
            if (!_running.value) start()
        }
    }

    fun removeStagedFile(id: String) {
        _stagedFiles.value = _stagedFiles.value.filterNot { it.id == id }
    }

    fun discoverPeers() {
        discoveryJob?.cancel()
        _discovering.value = true
        _nearbyPeers.value = emptyList()
        discoveryJob = scope.launch {
            runCatching {
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    socket.soTimeout = 1400
                    val probe = UDP_PROBE_MAGIC.toByteArray(Charsets.UTF_8)
                    val targets = linkedSetOf(InetAddress.getByName("255.255.255.255"))
                    NetworkInterface.getNetworkInterfaces()?.toList()?.forEach { nif ->
                        if (nif.isUp && !nif.isLoopback) {
                            nif.interfaceAddresses.mapNotNull { it.broadcast }.let(targets::addAll)
                        }
                    }
                    targets.forEach { target ->
                        runCatching { socket.send(DatagramPacket(probe, probe.size, target, DISCOVERY_UDP_PORT)) }
                    }
                    val deadline = System.currentTimeMillis() + 2600L
                    val buf = ByteArray(512)
                    while (isActive && System.currentTimeMillis() < deadline) {
                        val pkt = DatagramPacket(buf, buf.size)
                        runCatching { socket.receive(pkt) }.onSuccess {
                            val text = String(pkt.data, 0, pkt.length, Charsets.UTF_8).trim()
                            if (text.startsWith(UDP_REPLY_PREFIX)) {
                                fetchPeerInfo(text.removePrefix(UDP_REPLY_PREFIX).trim())
                            }
                        }
                    }
                }
            }
            _discovering.value = false
        }
    }

    fun pushStagedToPeer(peer: NearbyPhonePeer, onDone: (Int, Int) -> Unit) {
        val staged = _stagedFiles.value
        if (staged.isEmpty()) {
            onDone(0, 0)
            return
        }
        scope.launch {
            _transferring.value = true
            var sent = 0
            staged.forEach { item ->
                val ok = runCatching {
                    val encoded = URLEncoder.encode(item.file.name, "UTF-8").replace("+", "%20")
                    val conn = (URL("${peer.baseUrl}/upload").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        doOutput = true
                        connectTimeout = 5000
                        readTimeout = 30000
                        setRequestProperty("X-File-Name", encoded)
                        setFixedLengthStreamingMode(item.file.length())
                    }
                    conn.outputStream.use { out -> item.file.inputStream().use { it.copyTo(out) } }
                    conn.responseCode in 200..299
                }.getOrDefault(false)
                if (ok) sent++
            }
            _transferring.value = false
            onDone(sent, staged.size)
        }
    }

    fun pullAllFromPeer(peer: NearbyPhonePeer, onDone: (Int, Int) -> Unit) {
        scope.launch {
            _transferring.value = true
            var saved = 0
            peer.files.forEach { remote ->
                val ok = runCatching {
                    val target = uniqueFileIn(receivedDir, sanitizeFileName(remote.name))
                    val conn = (URL("${peer.baseUrl}/api/file/${remote.id}").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 5000
                        readTimeout = 30000
                    }
                    conn.inputStream.use { input ->
                        target.outputStream().use { out -> input.copyTo(out) }
                    }
                    true
                }.getOrDefault(false)
                if (ok) saved++
            }
            refreshReceivedFiles()
            _transferring.value = false
            onDone(saved, peer.files.size)
        }
    }

    private fun fetchPeerInfo(baseUrl: String) {
        val clean = baseUrl.trimEnd('/')
        if (clean == _url.value?.trimEnd('/')) return
        runCatching {
            val conn = (URL("$clean/api/info").openConnection() as HttpURLConnection).apply {
                connectTimeout = 2000
                readTimeout = 2500
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val info = json.decodeFromString<ApiInfoPayload>(body)
            if (info.deviceId == localDeviceId) return
            val peer = NearbyPhonePeer(
                deviceId = info.deviceId,
                deviceName = info.deviceName.ifBlank { "VetroWave Device" },
                baseUrl = clean,
                files = info.files,
                playingTitle = info.playingTitle,
                playingArtist = info.playingArtist,
                isPlaying = info.isPlaying,
            )
            _nearbyPeers.value = _nearbyPeers.value.filterNot { it.deviceId == peer.deviceId || it.baseUrl == clean } + peer
        }
    }

    private fun startUdpResponder(baseUrl: String) {
        udpJob?.cancel()
        udpJob = scope.launch {
            runCatching {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(DISCOVERY_UDP_PORT))
                }.use { socket ->
                    val buf = ByteArray(512)
                    while (isActive && _running.value) {
                        val packet = DatagramPacket(buf, buf.size)
                        socket.receive(packet)
                        val msg = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                        if (msg == UDP_PROBE_MAGIC) {
                            val reply = "$UDP_REPLY_PREFIX$baseUrl".toByteArray(Charsets.UTF_8)
                            socket.send(DatagramPacket(reply, reply.size, packet.address, packet.port))
                        }
                    }
                }
            }
        }
    }

    private fun handleInfo(exchange: HttpExchange) {
        val c = controllerRef
        val song = c?.currentSong?.value
        val hostName = runCatching { InetAddress.getLocalHost().hostName }.getOrDefault("VetroWave PC")
        val payload = ApiInfoPayload(
            deviceId = localDeviceId,
            deviceName = "$hostName (PC)",
            files = _stagedFiles.value.map { RemoteSharedFile(it.id, it.file.name, it.file.length()) },
            playingTitle = song?.title,
            playingArtist = song?.artist,
            playingVideoId = song?.videoId,
            isPlaying = c?.audioEngine?.isPlaying?.value == true,
            positionMs = c?.audioEngine?.playbackPosition?.positionMs ?: 0L,
            durationMs = c?.audioEngine?.durationMs?.value ?: 0L,
        )
        respondJson(exchange, 200, json.encodeToString(payload))
    }

    private fun handleDownloadFile(exchange: HttpExchange) {
        val id = exchange.requestURI.path.substringAfterLast('/')
        val match = _stagedFiles.value.firstOrNull { it.id == id }?.file
        if (match == null || !match.isFile) {
            respondText(exchange, 404, "File not found")
            return
        }
        exchange.responseHeaders.add("Content-Disposition", "attachment; filename=\"${match.name}\"")
        exchange.responseHeaders.add("Content-Type", "application/octet-stream")
        exchange.sendResponseHeaders(200, match.length())
        exchange.responseBody.use { out -> match.inputStream().use { it.copyTo(out) } }
    }

    private fun handleUpload(exchange: HttpExchange) {
        if (!exchange.requestMethod.equals("POST", ignoreCase = true)) {
            respondText(exchange, 405, "Method Not Allowed")
            return
        }
        val rawHeader = exchange.requestHeaders.getFirst("X-File-Name")
        val decoded = rawHeader?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
        val fileName = sanitizeFileName(decoded ?: "track.mp3")
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext !in ALLOWED_EXTENSIONS) {
            respondText(exchange, 415, "Unsupported extension: .$ext")
            return
        }
        val target = uniqueFileIn(receivedDir, fileName)
        var bytes = 0L
        val buf = ByteArray(16 * 1024)
        target.outputStream().use { out ->
            exchange.requestBody.use { input ->
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                    bytes += read
                }
            }
        }
        refreshReceivedFiles()
        controllerRef?.showToast("Received $fileName (${bytes / 1024} KB)")
        respondText(exchange, 200, "Saved ${target.name}")
    }

    private fun handleConnectCommand(exchange: HttpExchange) {
        if (!exchange.requestMethod.equals("POST", ignoreCase = true)) {
            respondText(exchange, 405, "Method Not Allowed")
            return
        }
        val c = controllerRef ?: run {
            respondText(exchange, 503, "Player unavailable")
            return
        }
        val body = exchange.requestBody.bufferedReader().use { it.readText() }
        val cmd = runCatching { json.decodeFromString<ConnectCommandPayload>(body) }.getOrNull() ?: run {
            respondText(exchange, 400, "Invalid command")
            return
        }
        when (cmd.action.lowercase(Locale.ROOT)) {
            "playpause", "toggle" -> c.togglePlayPause()
            "next" -> c.nextTrack()
            "previous", "prev" -> c.previousTrack()
            "seek" -> cmd.valueMs?.let { c.seekTo(it) }
            "volume" -> cmd.volume?.let { c.playerHost.volume.set(it.coerceIn(0f, 1f)) }
        }
        respondJson(exchange, 200, """{"ok":true}""")
    }

    private fun handleRoot(exchange: HttpExchange) {
        val hostHeader = exchange.requestHeaders.getFirst("Host") ?: (_url.value?.removePrefix("http://") ?: "127.0.0.1:8787")
        val fallbackEncoded = URLEncoder.encode("http://$hostHeader/", "UTF-8")
        val appIntentUrl = "intent:#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;package=me.priyanshu.vetrowave;S.browser_fallback_url=$fallbackEncoded;end"
        val html = """
            <!doctype html>
            <html>
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
            <title>VetroWave Offline Wi-Fi Transfer</title>
            <style>
            :root{color-scheme:dark;--bg:#0b0d13;--card:rgba(28,31,42,.86);--line:rgba(255,255,255,.12);--fg:#f5f7ff;--mut:rgba(245,247,255,.62);--acc:#3b82f6;--ok:#10b981;--err:#ef4444}
            *{box-sizing:border-box}
            body{margin:0;min-height:100vh;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;background:radial-gradient(circle at 20% 0%,rgba(59,130,246,.22),transparent 48%),var(--bg);color:var(--fg);padding:20px 16px 40px}
            .wrap{max-width:540px;margin:0 auto;display:flex;flex-direction:column;gap:14px}
            .card{background:var(--card);border:1px solid var(--line);border-radius:18px;padding:18px;backdrop-filter:blur(18px)}
            h1{margin:0 0 6px;font-size:20px;font-weight:700;letter-spacing:-.2px}
            h2{margin:0 0 10px;font-size:15px;font-weight:600}
            p{margin:0;font-size:13px;line-height:1.45;color:var(--mut)}
            .badge{display:inline-flex;align-items:center;gap:6px;font-size:11px;font-weight:600;padding:4px 10px;border-radius:999px;background:rgba(16,185,129,.16);color:#6ee7b7;margin-bottom:10px}
            .btn{display:inline-flex;align-items:center;justify-content:center;gap:8px;width:100%;padding:12px 16px;border-radius:12px;border:none;font-size:14px;font-weight:600;cursor:pointer;text-decoration:none;transition:opacity .15s}
            .btn:active{opacity:.8}
            .btn-primary{background:var(--acc);color:#fff}
            .btn-ghost{background:rgba(255,255,255,.08);color:var(--fg);border:1px solid var(--line)}
            .row{display:flex;align-items:center;justify-content:space-between;gap:10px;padding:10px 12px;border-radius:12px;background:rgba(255,255,255,.04);border:1px solid rgba(255,255,255,.06);margin-top:8px}
            .name{font-size:13px;font-weight:500;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
            .meta{font-size:11px;color:var(--mut)}
            .dl{padding:6px 12px;border-radius:8px;background:rgba(59,130,246,.18);color:#93c5fd;text-decoration:none;font-size:12px;font-weight:600;flex-shrink:0}
            #status{margin-top:10px;font-size:12.5px;color:var(--mut)}
            .bar-wrap{width:100%;height:6px;background:rgba(255,255,255,.1);border-radius:999px;overflow:hidden;margin-top:8px;display:none}
            .bar{height:100%;width:0;background:var(--acc);transition:width .12s}
            </style>
            </head>
            <body>
            <div class="wrap">
              <div class="card">
                <div class="badge">Local Wi-Fi · No Internet Required</div>
                <h1>VetroWave Desktop Transfer</h1>
                <p id="pcInfo">Connecting to your Windows PC...</p>
                <div style="margin-top:12px;display:flex;flex-direction:column;gap:8px">
                  <a id="openAppBtn" class="btn btn-ghost" href="$appIntentUrl">Open VetroWave Android App</a>
                </div>
              </div>

              <div class="card">
                <h2>Send Music to PC</h2>
                <p style="margin-bottom:12px">Pick songs from your phone (MP3, FLAC, M4A, WAV, OGG, OPUS, AAC, MP4). Saved directly to Music\VetroWave on Windows.</p>
                <input id="fileInput" type="file" multiple accept="audio/*,.mp3,.flac,.m4a,.mp4,.ogg,.opus,.wav,.aac,.dsf,.dff" style="display:none">
                <button class="btn btn-primary" type="button" onclick="document.getElementById('fileInput').click()">Choose Audio Files to Send</button>
                <div id="barWrap" class="bar-wrap"><div id="bar" class="bar"></div></div>
                <div id="status">Ready to transfer over Wi-Fi.</div>
              </div>

              <div class="card">
                <h2>Receive Files from PC</h2>
                <p>Files staged on VetroWave Desktop appear below for instant local download.</p>
                <div id="pcFiles"><div class="meta" style="margin-top:10px">Checking staged files...</div></div>
              </div>
            </div>
            <script>
            (function(){
              var isAndroid = /Android/i.test(navigator.userAgent || '');
              var openBtn = document.getElementById('openAppBtn');
              if (!isAndroid) openBtn.style.display = 'none';
              var params = new URLSearchParams(location.search);
              if (isAndroid && params.get('app') !== '1') {
                try {
                  history.replaceState(null, '', location.pathname + '?app=1');
                  location.href = '$appIntentUrl';
                } catch(e) {}
              }
              function fmtSize(b){
                if (!b) return '0 B';
                if (b < 1024) return b + ' B';
                if (b < 1048576) return (b / 1024).toFixed(1) + ' KB';
                return (b / 1048576).toFixed(2) + ' MB';
              }
              function refreshInfo(){
                fetch('/api/info').then(function(r){ return r.json(); }).then(function(info){
                  var pc = document.getElementById('pcInfo');
                  var playing = info.playingTitle ? (' · Playing: ' + info.playingTitle) : '';
                  pc.textContent = (info.deviceName || 'Windows PC') + playing;
                  var box = document.getElementById('pcFiles');
                  if (!info.files || info.files.length === 0) {
                    box.innerHTML = '<div class="meta" style="margin-top:10px">No files currently staged on PC.</div>';
                    return;
                  }
                  box.innerHTML = '';
                  info.files.forEach(function(f){
                    var row = document.createElement('div');
                    row.className = 'row';
                    var left = document.createElement('div');
                    left.style.minWidth = '0';
                    var n = document.createElement('div'); n.className = 'name'; n.textContent = f.name;
                    var m = document.createElement('div'); m.className = 'meta'; m.textContent = fmtSize(f.sizeBytes);
                    left.appendChild(n); left.appendChild(m);
                    var a = document.createElement('a'); a.className = 'dl'; a.textContent = 'Download';
                    a.href = '/api/file/' + encodeURIComponent(f.id);
                    a.setAttribute('download', f.name);
                    row.appendChild(left); row.appendChild(a);
                    box.appendChild(row);
                  });
                }).catch(function(){
                  document.getElementById('pcInfo').textContent = 'Connected on local Wi-Fi.';
                });
              }
              refreshInfo();
              document.getElementById('fileInput').addEventListener('change', async function(ev){
                var files = Array.from(ev.target.files || []);
                if (!files.length) return;
                var st = document.getElementById('status');
                var bw = document.getElementById('barWrap');
                var bar = document.getElementById('bar');
                bw.style.display = 'block';
                var okCount = 0;
                for (var i = 0; i < files.length; i++) {
                  var f = files[i];
                  st.textContent = 'Sending (' + (i+1) + '/' + files.length + '): ' + f.name;
                  bar.style.width = Math.round(((i + 0.5) / files.length) * 100) + '%';
                  try {
                    var resp = await fetch('/upload', {
                      method: 'POST',
                      headers: { 'X-File-Name': encodeURIComponent(f.name) },
                      body: f
                    });
                    if (resp.ok) okCount++;
                    else st.textContent = 'Skipped ' + f.name + ': HTTP ' + resp.status;
                  } catch (err) {
                    st.textContent = 'Error uploading ' + f.name;
                  }
                  bar.style.width = Math.round(((i + 1) / files.length) * 100) + '%';
                }
                st.textContent = 'Sent ' + okCount + ' of ' + files.length + ' file(s) to PC.';
                ev.target.value = '';
              });
            })();
            </script>
            </body>
            </html>
        """.trimIndent()
        exchange.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
        val bytes = html.toByteArray(Charsets.UTF_8)
        exchange.sendResponseHeaders(200, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun respondJson(exchange: HttpExchange, status: Int, body: String) {
        exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
        val bytes = body.toByteArray(Charsets.UTF_8)
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun respondText(exchange: HttpExchange, status: Int, body: String) {
        exchange.responseHeaders.add("Content-Type", "text/plain; charset=utf-8")
        val bytes = body.toByteArray(Charsets.UTF_8)
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun sanitizeFileName(raw: String): String =
        raw.substringAfterLast('/').substringAfterLast('\\').replace(Regex("""[\\/:*?"<>|\x00-\x1F]"""), " ").trim().ifBlank { "track.mp3" }

    private fun uniqueFileIn(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 2
        while (candidate.exists()) {
            candidate = File(dir, "$stem ($i)$ext")
            i++
        }
        return candidate
    }

    private fun localLanIpv4(): String =
        runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList()
                ?.asSequence()
                ?.filter { it.isUp && !it.isLoopback }
                ?.flatMap { it.inetAddresses.toList().asSequence() }
                ?.filterIsInstance<Inet4Address>()
                ?.firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
                ?.hostAddress
        }.getOrNull() ?: "127.0.0.1"
}
