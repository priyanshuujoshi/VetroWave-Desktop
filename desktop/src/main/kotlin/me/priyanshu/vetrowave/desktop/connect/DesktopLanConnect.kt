package me.priyanshu.vetrowave.desktop.connect

import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.durationMillis
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import me.priyanshu.vetrowave.desktop.state.DesktopAppController
import me.priyanshu.vetrowave.desktop.state.DesktopSettings
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.nio.ByteBuffer
import java.security.KeyPair
import java.security.interfaces.ECPublicKey
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Full TeamBitChord / VetroWave Connect v1 client for Windows Desktop.
 *
 * Discovers Android devices running `VetroWave Mobile` (`LanConnect` WebSocket on `_bitchord._tcp` /
 * port `47231`, path `/connect`) via one-shot mDNS PTR multicast, remembered IPs, hotspot gateways,
 * and UDP drop peers (`8786`). Performs P-256 ECDH pairing with 6-digit verification code and
 * AES-256-GCM sealed two-way playback handoff (`Load` / `Release` / `State` / `Queue` / `Control`).
 */
object DesktopLanConnect {

    @Serializable
    data class PairedPhoneRecord(
        val id: String,
        val name: String,
        val platform: String = "android",
        val form: String = "phone",
        val keyBase64: String,
        val lastHost: String? = null,
        val lastPort: Int = DesktopConnectProtocol.DEFAULT_PORT,
        val pairedAtMs: Long = System.currentTimeMillis(),
    )

    @Serializable
    data class StoredConnectConfig(
        val deviceId: String = DesktopConnectCrypto.randomId(),
        val deviceName: String = defaultHostName(),
        val pairedPhones: List<PairedPhoneRecord> = emptyList(),
    )

    data class DiscoveredPhone(
        val id: String? = null,
        val name: String,
        val host: String,
        val port: Int = DesktopConnectProtocol.DEFAULT_PORT,
        val via: String = "lan",
        val paired: Boolean = false,
        val connected: Boolean = false,
        val connecting: Boolean = false,
        val remoteState: ConnectStateMsg? = null,
        val remoteQueue: ConnectQueueMsg? = null,
        val lastError: String? = null,
    )

    data class ActivePairingPrompt(
        val phoneId: String,
        val phoneName: String,
        val host: String,
        val port: Int,
        val code: String,
    )

    private val storageFile = File(File(System.getProperty("user.home"), ".vetrowave"), "connect_phones.json")
    private val jsonStore = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val scopeExceptionHandler = CoroutineExceptionHandler { _, err ->
        System.err.println("[DesktopLanConnect] Background error: ${err.message}")
        _scanning.value = false
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + scopeExceptionHandler)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(12, TimeUnit.SECONDS)
        .build()

    private var controllerRef: DesktopAppController? = null
    private var config: StoredConnectConfig = loadStoredConfig()
    private val liveSessions = ConcurrentHashMap<String, LivePhoneSession>()
    private var publishJob: Job? = null
    private var scanJob: Job? = null
    private var activeSpeakerPhoneId: String? = null

    private val _phones = MutableStateFlow<List<DiscoveredPhone>>(emptyList())
    val phones: StateFlow<List<DiscoveredPhone>> = _phones.asStateFlow()

    private val _pairedRecords = MutableStateFlow<List<PairedPhoneRecord>>(config.pairedPhones)
    val pairedRecords: StateFlow<List<PairedPhoneRecord>> = _pairedRecords.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _activePairing = MutableStateFlow<ActivePairingPrompt?>(null)
    val activePairing: StateFlow<ActivePairingPrompt?> = _activePairing.asStateFlow()

    /** Non-null when this PC has handed playback over to a phone and is currently acting as its remote. */
    private val _playingOnPhoneId = MutableStateFlow<String?>(null)
    val playingOnPhoneId: StateFlow<String?> = _playingOnPhoneId.asStateFlow()

    val ownDeviceName: String
        get() = config.deviceName

    fun init(controller: DesktopAppController) {
        controllerRef = controller
        refreshDiscoveredBaseline()
        scanAndReconnect()
    }

    fun shutdown() {
        publishJob?.cancel()
        publishJob = null
        scanJob?.cancel()
        scanJob = null
        liveSessions.values.forEach { it.close() }
        liveSessions.clear()
    }

    fun scanAndReconnect() {
        if (scanJob?.isActive == true) return
        _scanning.value = true
        scanJob = scope.launch {
            try {
                val foundCandidates = linkedMapOf<String, Pair<String, Int>>()
                // 1. Remembered hosts
                config.pairedPhones.forEach { rec ->
                    rec.lastHost?.takeIf { it.isNotBlank() }?.let { h ->
                        foundCandidates["$h:${rec.lastPort}"] = h to rec.lastPort
                    }
                }
                // 2. UDP Wi-Fi drop peers already discovered
                DesktopWifiAndConnect.nearbyPeers.value.forEach { peer ->
                    val host = runCatching { java.net.URI(peer.baseUrl).host }.getOrNull()
                    if (!host.isNullOrBlank()) {
                        foundCandidates["$host:${DesktopConnectProtocol.DEFAULT_PORT}"] = host to DesktopConnectProtocol.DEFAULT_PORT
                    }
                }
                // 3. One-shot mDNS PTR browse for `_bitchord._tcp.local` (QU unicast reply + full PTR/SRV/TXT/A decode)
                browseMdns(1500L).forEach { (host, port, nameHint) ->
                    foundCandidates["$host:$port"] = host to port
                    upsertCandidate(name = nameHint ?: "Android Phone", host = host, port = port, via = "mDNS")
                }
                // 4. Hotspot / USB tether gateways + Windows routing table default gateways
                subnetGateways().forEach { gw ->
                    val key = "$gw:${DesktopConnectProtocol.DEFAULT_PORT}"
                    if (!foundCandidates.containsKey(key)) {
                        foundCandidates[key] = gw to DesktopConnectProtocol.DEFAULT_PORT
                    }
                }
                // 5. Fast bounded TCP scan on local /24 subnets for port 47231 when Windows firewall/AP drops mDNS
                scanLocalSubnetPort(DesktopConnectProtocol.DEFAULT_PORT).forEach { host ->
                    val key = "$host:${DesktopConnectProtocol.DEFAULT_PORT}"
                    if (!foundCandidates.containsKey(key)) {
                        foundCandidates[key] = host to DesktopConnectProtocol.DEFAULT_PORT
                    }
                }
                // Probe each candidate cleanly via lightweight hello/probe
                foundCandidates.values.forEach { (host, port) ->
                    val paired = config.pairedPhones.firstOrNull { it.lastHost == host && it.lastPort == port }
                    if (paired != null && liveSessions.values.none { it.host == host && it.port == port }) {
                        dial(host, port, pairIfUnknown = false)
                    } else if (liveSessions.values.none { it.host == host && it.port == port }) {
                        probeHost(host, port)
                    }
                }
            } finally {
                _scanning.value = false
            }
        }
    }

    fun connectOrPairManual(hostInput: String, port: Int = DesktopConnectProtocol.DEFAULT_PORT) {
        val cleanHost = hostInput.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .removePrefix("ws://")
            .substringBefore("/")
            .substringBefore(":")
            .trim()
        if (cleanHost.isBlank()) return
        upsertCandidate(name = cleanHost, host = cleanHost, port = port, via = "manual", connecting = true)
        scope.launch {
            dial(cleanHost, port, pairIfUnknown = true)
        }
    }

    fun pairPhone(phone: DiscoveredPhone) {
        upsertCandidate(name = phone.name, host = phone.host, port = phone.port, via = phone.via, connecting = true)
        scope.launch {
            dial(phone.host, phone.port, pairIfUnknown = true)
        }
    }

    fun forgetPhone(id: String) {
        config = config.copy(pairedPhones = config.pairedPhones.filterNot { it.id == id })
        saveStoredConfig()
        _pairedRecords.value = config.pairedPhones
        liveSessions.remove(id)?.close()
        if (_playingOnPhoneId.value == id) _playingOnPhoneId.value = null
        refreshDiscoveredBaseline()
    }

    fun transferPlaybackToPhone(phoneId: String) {
        val session = liveSessions[phoneId] ?: return
        val c = controllerRef ?: return
        val queue = c.queue.value
        val activeSong = c.currentSong.value ?: return
        if (queue.isEmpty()) return
        val idx = c.queueIndex.value.coerceIn(0, queue.lastIndex)
        val start = (idx - DesktopConnectProtocol.QUEUE_BEHIND).coerceAtLeast(0)
        val end = (idx + DesktopConnectProtocol.QUEUE_AHEAD).coerceAtMost(queue.lastIndex)
        val window = queue.subList(start, end + 1).map { it.toWireTrack() }
        val relIdx = idx - start
        val posMs = c.audioEngine.playbackPosition.positionMs
        val wasPlaying = c.audioEngine.isPlaying.value
        val repeatStr = repeatString(c.repeatMode.value)
        val shuffle = c.shuffleEnabled.value

        session.send(
            ConnectLoadMsg(
                tracks = window,
                index = relIdx,
                positionMs = posMs,
                playing = wasPlaying,
                repeat = repeatStr,
                shuffle = shuffle,
            ),
        )
        // Pause local PC playback cleanly; Phone becomes the active speaker
        c.audioEngine.pause()
        _playingOnPhoneId.value = phoneId
        activeSpeakerPhoneId = null
        stopPublishingLocalPlayback()
        c.showToast("Switched playback of \"${activeSong.title}\" to ${session.name}")
    }

    fun claimPlaybackBackToPc(phoneId: String) {
        val session = liveSessions[phoneId] ?: return
        val c = controllerRef ?: return
        val phoneEntry = _phones.value.firstOrNull { it.id == phoneId }
        val rState = phoneEntry?.remoteState
        val rQueue = phoneEntry?.remoteQueue

        session.send(ConnectReleaseMsg(stop = true))
        _playingOnPhoneId.value = null
        if (rQueue != null && rQueue.tracks.isNotEmpty()) {
            val songs = rQueue.tracks.map { it.toSong() }
            val idx = rQueue.index.coerceIn(0, songs.lastIndex)
            val posMs = rState?.positionMs ?: 0L
            c.playQueueFromConnect(
                songs = songs,
                startIndex = idx,
                positionMs = posMs,
                playNow = rState?.playing ?: true,
                repeatMode = repeatInt(rState?.repeat),
                shuffle = rState?.shuffle ?: false,
            )
        } else if (rState?.track != null) {
            val song = rState.track.toSong()
            c.playQueueFromConnect(
                songs = listOf(song),
                startIndex = 0,
                positionMs = rState.positionMs,
                playNow = rState.playing,
                repeatMode = repeatInt(rState.repeat),
                shuffle = rState.shuffle,
            )
        } else {
            c.audioEngine.resume()
        }
        activeSpeakerPhoneId = phoneId
        startPublishingLocalPlayback()
        c.showToast("Playing on This PC")
    }

    fun sendRemoteControl(phoneId: String, control: ConnectControlMsg) {
        liveSessions[phoneId]?.send(control)
    }

    fun notifyPlaybackStateChanged() {
        val targetId = activeSpeakerPhoneId ?: liveSessions.keys.firstOrNull()?.takeIf { _playingOnPhoneId.value == null } ?: return
        publishSnapshotNow(targetId)
    }

    fun notifyLikeChanged(videoId: String, liked: Boolean) {
        liveSessions.values.forEach { it.send(ConnectFavoriteMsg(videoId, liked)) }
    }

    // ---- Internal WebSocket dial / probe / session --------------------------------------

    private fun probeHost(host: String, port: Int) {
        val req = Request.Builder().url("ws://$host:$port${DesktopConnectProtocol.PATH}").build()
        val nonceBytes = DesktopConnectCrypto.nonce()
        val nonceB64 = Base64.getEncoder().withoutPadding().encodeToString(nonceBytes)
        httpClient.newWebSocket(
            req,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val hello = ConnectHello(
                        id = config.deviceId,
                        name = config.deviceName,
                        platform = "windows",
                        form = "desktop",
                        app = "2.0.3",
                        nonce = nonceB64,
                    )
                    webSocket.send(DesktopConnectProtocol.json.encodeToString<ConnectMsg>(hello))
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    val msg = runCatching { DesktopConnectProtocol.json.decodeFromString<ConnectMsg>(text) }.getOrNull()
                    if (msg is ConnectHello) {
                        val isKnown = msg.known == true && config.pairedPhones.any { it.id == msg.id }
                        upsertCandidate(
                            id = msg.id,
                            name = msg.name.ifBlank { host },
                            host = host,
                            port = port,
                            via = "lan",
                            paired = isKnown,
                        )
                        webSocket.close(1000, "probe")
                        if (isKnown) {
                            scope.launch { dial(host, port, pairIfUnknown = false) }
                        }
                    } else {
                        webSocket.close(1000, "probe-end")
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = Unit
            },
        )
    }

    private fun dial(host: String, port: Int, pairIfUnknown: Boolean) {
        val clientNonce = DesktopConnectCrypto.nonce()
        val clientNonceB64 = Base64.getEncoder().encodeToString(clientNonce)
        var serverHello: ConnectHello? = null
        var keyPair: KeyPair? = null
        var channel: DesktopConnectCrypto.Channel? = null
        var registeredId: String? = null
        var registeredSession: LivePhoneSession? = null

        val req = Request.Builder().url("ws://$host:$port${DesktopConnectProtocol.PATH}").build()
        httpClient.newWebSocket(
            req,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val hello = ConnectHello(
                        id = config.deviceId,
                        name = config.deviceName,
                        platform = "windows",
                        form = "desktop",
                        app = "2.0.3",
                        nonce = clientNonceB64,
                    )
                    webSocket.send(DesktopConnectProtocol.json.encodeToString<ConnectMsg>(hello))
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    val msg = runCatching { DesktopConnectProtocol.json.decodeFromString<ConnectMsg>(text) }.getOrNull() ?: return
                    when (msg) {
                        is ConnectHello -> {
                            serverHello = msg
                            val serverNonce = runCatching { Base64.getDecoder().decode(msg.nonce) }.getOrNull()
                            if (serverNonce == null) {
                                webSocket.close(1002, "bad-nonce")
                                return
                            }
                            val saved = config.pairedPhones.firstOrNull { it.id == msg.id }
                            if (msg.known == true && saved != null) {
                                val key = Base64.getDecoder().decode(saved.keyBase64)
                                val (c2s, s2c) = DesktopConnectCrypto.sessionKeys(key, clientNonce, serverNonce)
                                channel = DesktopConnectCrypto.Channel(sendKey = c2s, receiveKey = s2c)
                                val sealedReady = channel!!.seal(
                                    DesktopConnectProtocol.json.encodeToString<ConnectMsg>(ConnectReady(config.deviceName)).toByteArray(),
                                )
                                webSocket.send(sealedReady.toByteString())
                            } else if (pairIfUnknown) {
                                val kp = DesktopConnectCrypto.generateKeyPair()
                                keyPair = kp
                                val pubB64 = Base64.getEncoder().encodeToString(
                                    DesktopConnectCrypto.encodePublic(kp.public as ECPublicKey),
                                )
                                webSocket.send(DesktopConnectProtocol.json.encodeToString<ConnectMsg>(ConnectPairOffer(pubB64)))
                            } else {
                                upsertCandidate(id = msg.id, name = msg.name, host = host, port = port, paired = false, connecting = false)
                                webSocket.close(1000, "not-paired")
                            }
                        }

                        is ConnectPairOffer -> {
                            val sh = serverHello ?: return
                            val kp = keyPair ?: return
                            val serverNonce = Base64.getDecoder().decode(sh.nonce)
                            val clientPub = DesktopConnectCrypto.encodePublic(kp.public as ECPublicKey)
                            val serverPub = Base64.getDecoder().decode(msg.pub)
                            val peerKey = runCatching {
                                DesktopConnectCrypto.decodePublic(serverPub, kp.public as ECPublicKey)
                            }.getOrNull() ?: return
                            val shared = DesktopConnectCrypto.agree(kp, peerKey)
                            val transcript = DesktopConnectCrypto.transcript(
                                clientId = config.deviceId,
                                serverId = sh.id,
                                clientNonce = clientNonce,
                                serverNonce = serverNonce,
                                clientPub = clientPub,
                                serverPub = serverPub,
                            )
                            val code = DesktopConnectCrypto.pairingCode(shared, transcript)
                            val derivedKey = DesktopConnectCrypto.pairingKey(shared, transcript)
                            val (c2s, s2c) = DesktopConnectCrypto.sessionKeys(derivedKey, clientNonce, serverNonce)
                            channel = DesktopConnectCrypto.Channel(sendKey = c2s, receiveKey = s2c)
                            _activePairing.value = ActivePairingPrompt(
                                phoneId = sh.id,
                                phoneName = sh.name,
                                host = host,
                                port = port,
                                code = code,
                            )
                            // Cache pending pairing key so when server sends sealed Ready, we commit it
                            pendingPairingKeys[sh.id] = derivedKey to PairedPhoneRecord(
                                id = sh.id,
                                name = sh.name,
                                platform = sh.platform,
                                form = sh.form,
                                keyBase64 = Base64.getEncoder().encodeToString(derivedKey),
                                lastHost = host,
                                lastPort = port,
                            )
                        }

                        is ConnectWireError -> {
                            _activePairing.value = null
                            serverHello?.id?.let { pendingPairingKeys.remove(it) }
                            upsertCandidate(
                                id = serverHello?.id,
                                name = serverHello?.name ?: host,
                                host = host,
                                port = port,
                                connecting = false,
                                lastError = msg.message ?: msg.code,
                            )
                            webSocket.close(1000, msg.code)
                        }

                        else -> Unit
                    }
                }

                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                    val ch = channel ?: return
                    val plain = ch.open(bytes.toByteArray()) ?: return
                    val msg = runCatching {
                        DesktopConnectProtocol.json.decodeFromString<ConnectMsg>(plain.decodeToString())
                    }.getOrNull() ?: return

                    val sh = serverHello ?: return
                    if (registeredSession == null) {
                        if (msg is ConnectReady) {
                            _activePairing.value = null
                            pendingPairingKeys.remove(sh.id)?.let { (_, rec) ->
                                savePairedPhone(rec)
                            } ?: run {
                                config.pairedPhones.firstOrNull { it.id == sh.id }?.let { old ->
                                    savePairedPhone(old.copy(lastHost = host, lastPort = port, name = sh.name))
                                }
                            }
                            val sess = LivePhoneSession(
                                id = sh.id,
                                name = sh.name,
                                host = host,
                                port = port,
                                ws = webSocket,
                                channel = ch,
                            )
                            registeredId = sh.id
                            registeredSession = sess
                            liveSessions.put(sh.id, sess)?.close()
                            // When completing a fresh pair, send sealed Ready back to finalize if server hadn't gotten ours yet
                            if (keyPair != null) {
                                sess.send(ConnectReady(config.deviceName))
                            }
                            upsertCandidate(id = sh.id, name = sh.name, host = host, port = port, paired = true, connected = true, connecting = false)
                            controllerRef?.showToast("Connected to ${sh.name}")
                        }
                        return
                    }
                    handleSessionMessage(sh.id, msg)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    cleanupSession(registeredId, registeredSession, host, port)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    _activePairing.value = null
                    cleanupSession(registeredId, registeredSession, host, port)
                }
            },
        )
    }

    private fun cleanupSession(id: String?, sess: LivePhoneSession?, host: String, port: Int) {
        if (id != null && sess != null) {
            liveSessions.remove(id, sess)
        }
        if (_playingOnPhoneId.value == id) _playingOnPhoneId.value = null
        if (activeSpeakerPhoneId == id) activeSpeakerPhoneId = null
        if (liveSessions.isEmpty()) stopPublishingLocalPlayback()
        _phones.update { list ->
            list.map {
                if ((id != null && it.id == id) || (it.host == host && it.port == port)) {
                    it.copy(connected = false, connecting = false)
                } else it
            }
        }
    }

    private fun handleSessionMessage(fromPhoneId: String, message: ConnectMsg) {
        val c = controllerRef ?: return
        when (message) {
            is ConnectStateMsg -> {
                _phones.update { list ->
                    list.map { if (it.id == fromPhoneId) it.copy(remoteState = message) else it }
                }
            }
            is ConnectQueueMsg -> {
                _phones.update { list ->
                    list.map { if (it.id == fromPhoneId) it.copy(remoteQueue = message) else it }
                }
            }
            is ConnectLoadMsg -> {
                // Phone handed playback over to This PC!
                _playingOnPhoneId.value = null
                activeSpeakerPhoneId = fromPhoneId
                val songs = message.tracks.map { it.toSong() }
                if (songs.isNotEmpty()) {
                    c.playQueueFromConnect(
                        songs = songs,
                        startIndex = message.index.coerceIn(0, songs.lastIndex),
                        positionMs = message.positionMs,
                        playNow = message.playing,
                        repeatMode = repeatInt(message.repeat),
                        shuffle = message.shuffle,
                    )
                    startPublishingLocalPlayback()
                    c.showToast("Playback handed off from phone")
                }
            }
            is ConnectControlMsg -> {
                when (message.action) {
                    "play" -> c.audioEngine.resume()
                    "pause" -> c.audioEngine.pause()
                    "seek" -> message.positionMs?.let { c.seekTo(it) }
                    "next" -> c.nextTrack()
                    "previous" -> c.previousTrack()
                    "jump" -> message.index?.let { c.jumpToQueueIndex(it) }
                    "volume" -> message.volume?.let { c.playerHost.volume.set(it.coerceIn(0f, 1f)) }
                    "repeat" -> message.repeat?.let { r -> c.setRepeatModeFromConnect(repeatInt(r)) }
                    "shuffle" -> message.shuffle?.let { s -> if (c.shuffleEnabled.value != s) c.toggleShuffle() }
                    "autoplay" -> message.autoplay?.let { a -> if (c.autoplayEnabled.value != a) c.toggleAutoplay() }
                    "stop" -> {
                        c.audioEngine.pause()
                        activeSpeakerPhoneId = null
                        stopPublishingLocalPlayback()
                    }
                }
                publishSnapshotNow(fromPhoneId)
            }
            is ConnectReleaseMsg -> {
                if (message.stop) {
                    c.audioEngine.pause()
                    if (activeSpeakerPhoneId == fromPhoneId) {
                        activeSpeakerPhoneId = null
                        stopPublishingLocalPlayback()
                    }
                }
            }
            is ConnectFavoriteMsg -> {
                c.applyRemoteLikeState(message.id, if (message.liked) LikeStatus.LIKE else LikeStatus.INDIFFERENT)
            }
            else -> Unit
        }
    }

    private fun startPublishingLocalPlayback() {
        if (publishJob?.isActive == true) return
        publishJob = scope.launch {
            while (isActive && liveSessions.isNotEmpty() && _playingOnPhoneId.value == null) {
                val target = activeSpeakerPhoneId ?: liveSessions.keys.firstOrNull()
                if (target != null) {
                    publishSnapshotNow(target)
                }
                delay(400L)
            }
        }
    }

    private fun stopPublishingLocalPlayback() {
        publishJob?.cancel()
        publishJob = null
    }

    private fun publishSnapshotNow(phoneId: String) {
        val sess = liveSessions[phoneId] ?: return
        val c = controllerRef ?: return
        val active = c.currentSong.value
        val q = c.queue.value
        val idx = c.queueIndex.value.coerceAtLeast(0)
        val state = ConnectStateMsg(
            active = active != null && _playingOnPhoneId.value == null,
            playing = c.audioEngine.isPlaying.value,
            buffering = c.audioEngine.isLoading.value,
            track = active?.toWireTrack(),
            positionMs = c.audioEngine.playbackPosition.positionMs,
            durationMs = c.audioEngine.durationMs.value,
            volume = DesktopSettings.volume.value,
            repeat = repeatString(c.repeatMode.value),
            shuffle = c.shuffleEnabled.value,
        )
        sess.send(state)
        if (q.isNotEmpty()) {
            val start = (idx - DesktopConnectProtocol.QUEUE_BEHIND).coerceAtLeast(0)
            val end = (idx + DesktopConnectProtocol.QUEUE_AHEAD).coerceAtMost(q.lastIndex)
            sess.send(ConnectQueueMsg(tracks = q.subList(start, end + 1).map { it.toWireTrack() }, index = idx - start))
        }
    }

    private class LivePhoneSession(
        val id: String,
        val name: String,
        val host: String,
        val port: Int,
        private val ws: WebSocket,
        private val channel: DesktopConnectCrypto.Channel,
    ) {
        fun send(message: ConnectMsg) {
            val raw = DesktopConnectProtocol.json.encodeToString<ConnectMsg>(message).toByteArray()
            val sealed = channel.seal(raw)
            ws.send(sealed.toByteString())
        }

        fun close() {
            runCatching { ws.close(1000, "bye") }
        }
    }

    private val pendingPairingKeys = ConcurrentHashMap<String, Pair<ByteArray, PairedPhoneRecord>>()

    private fun savePairedPhone(record: PairedPhoneRecord) {
        config = config.copy(
            pairedPhones = config.pairedPhones.filterNot { it.id == record.id } + record,
        )
        saveStoredConfig()
        _pairedRecords.value = config.pairedPhones
    }

    private fun upsertCandidate(
        id: String? = null,
        name: String,
        host: String,
        port: Int,
        via: String = "lan",
        paired: Boolean = false,
        connected: Boolean = false,
        connecting: Boolean = false,
        lastError: String? = null,
    ) {
        _phones.update { list ->
            val existingIdx = list.indexOfFirst { (id != null && it.id == id) || (it.host == host && it.port == port) }
            val isPaired = paired || (id != null && config.pairedPhones.any { it.id == id })
            if (existingIdx >= 0) {
                val cur = list[existingIdx]
                list.toMutableList().also {
                    it[existingIdx] = cur.copy(
                        id = id ?: cur.id,
                        name = if (name != host) name else cur.name,
                        paired = isPaired,
                        connected = connected || cur.connected,
                        connecting = connecting,
                        lastError = lastError,
                    )
                }
            } else {
                list + DiscoveredPhone(
                    id = id,
                    name = name,
                    host = host,
                    port = port,
                    via = via,
                    paired = isPaired,
                    connected = connected,
                    connecting = connecting,
                    lastError = lastError,
                )
            }
        }
    }

    private fun refreshDiscoveredBaseline() {
        _pairedRecords.value = config.pairedPhones
    }

    // ---- One-shot mDNS PTR Query (RFC 6762 §6.7 QU) + Route Gateways + Subnet Port Probe ----

    private fun browseMdns(waitMs: Long): List<Triple<String, Int, String?>> {
        val found = linkedMapOf<String, Triple<String, Int, String?>>()
        val service = "${DesktopConnectProtocol.SERVICE_TYPE}.local"
        val query = encodePtrQuery(service)
        val group = InetAddress.getByName("224.0.0.251")
        val ipv4s = localIpv4Addresses()

        val threads = ipv4s.map { local ->
            Thread {
                runCatching {
                    java.net.MulticastSocket(null).use { sock ->
                        sock.reuseAddress = true
                        sock.bind(java.net.InetSocketAddress(local, 0))
                        runCatching { sock.networkInterface = NetworkInterface.getByInetAddress(local) }
                        runCatching { sock.timeToLive = 255 }
                        sock.soTimeout = 350
                        sock.send(DatagramPacket(query, query.size, group, 5353))
                        val deadline = System.currentTimeMillis() + waitMs
                        var resent = false
                        val sentAt = System.currentTimeMillis()
                        val buf = ByteArray(4096)
                        while (System.currentTimeMillis() < deadline) {
                            if (!resent && System.currentTimeMillis() - sentAt >= 280L) {
                                resent = true
                                runCatching { sock.send(DatagramPacket(query, query.size, group, 5353)) }
                            }
                            val pkt = DatagramPacket(buf, buf.size)
                            runCatching { sock.receive(pkt) }.onSuccess {
                                val parsed = parseMdnsResponse(
                                    packet = pkt.data,
                                    length = pkt.length,
                                    fromHost = pkt.address.hostAddress ?: "",
                                    service = service,
                                )
                                synchronized(found) {
                                    parsed.forEach { entry ->
                                        found.putIfAbsent("${entry.first}:${entry.second}", entry)
                                    }
                                    if (parsed.isEmpty()) {
                                        val txt = String(pkt.data, 0, pkt.length, Charsets.ISO_8859_1)
                                        if (txt.contains("_bitchord", ignoreCase = true)) {
                                            val h = pkt.address.hostAddress
                                            if (!h.isNullOrBlank()) {
                                                found.putIfAbsent(
                                                    "$h:${DesktopConnectProtocol.DEFAULT_PORT}",
                                                    Triple(h, DesktopConnectProtocol.DEFAULT_PORT, null),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }.apply { isDaemon = true; start() }
        }
        threads.forEach { runCatching { it.join(waitMs + 400L) } }
        return found.values.toList()
    }

    private fun localIpv4Addresses(): List<Inet4Address> =
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .filterNot { it.isLoopbackAddress || it.isLinkLocalAddress }

    private fun parseMdnsResponse(
        packet: ByteArray,
        length: Int,
        fromHost: String,
        service: String,
    ): List<Triple<String, Int, String?>> = runCatching {
        if (length < 12) return emptyList()
        val flags = ((packet[2].toInt() and 0xFF) shl 8) or (packet[3].toInt() and 0xFF)
        if ((flags and 0x8000) == 0) return emptyList()
        fun u16(o: Int): Int = ((packet[o].toInt() and 0xFF) shl 8) or (packet[o + 1].toInt() and 0xFF)
        val qd = u16(4)
        val total = u16(6) + u16(8) + u16(10)

        fun readName(start: Int, depth: Int = 0): Pair<String, Int> {
            val parts = mutableListOf<String>()
            var pos = start
            var jumpEnd = -1
            while (pos < length) {
                val len = packet[pos].toInt() and 0xFF
                if (len == 0) {
                    pos += 1
                    break
                }
                if ((len and 0xC0) == 0xC0) {
                    if (depth > 10 || pos + 1 >= length) return parts.joinToString(".") to (pos + 2)
                    val ptr = ((len and 0x3F) shl 8) or (packet[pos + 1].toInt() and 0xFF)
                    if (jumpEnd < 0) jumpEnd = pos + 2
                    val (rest, _) = readName(ptr, depth + 1)
                    if (rest.isNotEmpty()) parts.add(rest)
                    pos = -1
                    break
                }
                val end = (pos + 1 + len).coerceAtMost(length)
                parts.add(String(packet, pos + 1, end - (pos + 1), Charsets.UTF_8))
                pos = end
            }
            return parts.joinToString(".") to if (jumpEnd >= 0) jumpEnd else pos
        }

        var at = 12
        repeat(qd) {
            if (at >= length) return emptyList()
            at = readName(at).second + 4
        }
        data class DnsRec(val name: String, val type: Int, val dataAt: Int, val len: Int)
        val recs = mutableListOf<DnsRec>()
        for (i in 0 until total) {
            if (at + 10 > length) break
            val (name, next) = readName(at)
            if (next + 10 > length) break
            val type = u16(next)
            val rdLen = u16(next + 8)
            val dataAt = next + 10
            if (dataAt + rdLen > length) break
            recs.add(DnsRec(name.lowercase(), type, dataAt, rdLen))
            at = dataAt + rdLen
        }

        val svcLower = service.lowercase()
        val instances = recs.filter { it.type == 12 && it.name == svcLower }
            .map { readName(it.dataAt).first }
        instances.mapNotNull { instance ->
            val key = instance.lowercase()
            val srv = recs.firstOrNull { it.type == 33 && it.name == key && it.len >= 6 } ?: return@mapNotNull null
            val port = u16(srv.dataAt + 4)
            val target = readName(srv.dataAt + 6).first.lowercase()
            val aRec = recs.firstOrNull { it.type == 1 && it.name == target && it.len == 4 }
            val host = if (aRec != null) {
                (0 until 4).joinToString(".") { (packet[aRec.dataAt + it].toInt() and 0xFF).toString() }
            } else fromHost.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val rawName = instance.removeSuffix(".$service").takeIf { it.isNotBlank() && it != instance }
            Triple(host, port, rawName)
        }
    }.getOrDefault(emptyList())

    private fun subnetGateways(): List<String> {
        val own = localIpv4Addresses().map { it.hostAddress }.toSet()
        val gateways = linkedSetOf<String>()
        // 1. Read Windows default route gateways (`route print -4 0.0.0.0`), matching BitChord-PC
        runCatching {
            val proc = ProcessBuilder("route", "print", "-4", "0.0.0.0").redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader().readText()
            proc.waitFor(2, TimeUnit.SECONDS)
            out.lineSequence().forEach { line ->
                val cols = line.trim().split(Regex("\\s+"))
                if (cols.size >= 3 && cols[0] == "0.0.0.0" && cols[1] == "0.0.0.0") {
                    val gw = cols[2]
                    if (gw.matches(Regex("\\d{1,3}(\\.\\d{1,3}){3}"))) gateways.add(gw)
                }
            }
        }
        // 2. Fallback `.1` per active interface subnet
        own.forEach { host ->
            val parts = host.split(".")
            if (parts.size == 4) {
                val gw = "${parts[0]}.${parts[1]}.${parts[2]}.1"
                if (gw != host) gateways.add(gw)
            }
        }
        return gateways.filter { it !in own && !it.startsWith("0.") && !it.startsWith("127.") && !it.startsWith("255.") }
    }

    private fun scanLocalSubnetPort(port: Int): List<String> {
        val own = localIpv4Addresses().map { it.hostAddress }.toSet()
        // Scan private Wi-Fi/hotspot /24 subnets (skip virtual Hyper-V/WSL switches when Wi-Fi is present if needed)
        val targets = own.flatMap { local ->
            val p = local.split(".")
            if (p.size != 4) emptyList()
            else {
                val prefix = "${p[0]}.${p[1]}.${p[2]}"
                (1..254).map { "$prefix.$it" }.filter { it !in own }
            }
        }.distinct().take(510)
        if (targets.isEmpty()) return emptyList()
        val hits = java.util.Collections.synchronizedList(mutableListOf<String>())
        val pool = java.util.concurrent.Executors.newFixedThreadPool(48)
        val futures = targets.map { ip ->
            pool.submit {
                runCatching {
                    java.net.Socket().use { sock ->
                        sock.connect(java.net.InetSocketAddress(ip, port), 320)
                        hits.add(ip)
                    }
                }
            }
        }
        futures.forEach { runCatching { it.get(900, TimeUnit.MILLISECONDS) } }
        pool.shutdownNow()
        return hits.toList()
    }

    private fun encodePtrQuery(name: String): ByteArray {
        val labels = name.split(".").filter { it.isNotEmpty() }
        val buf = mutableListOf<Byte>()
        // Header: ID=0, Flags=0, QDCOUNT=1, AN=0, NS=0, AR=0
        repeat(4) { buf.add(0) }
        buf.add(0); buf.add(1)
        repeat(6) { buf.add(0) }
        labels.forEach { label ->
            val bytes = label.toByteArray(Charsets.UTF_8)
            buf.add(bytes.size.toByte())
            bytes.forEach { buf.add(it) }
        }
        buf.add(0)
        // QTYPE=PTR(12), QCLASS=UNICAST_RESPONSE(0x8000) | IN(1) -> answers return straight to our ephemeral UDP socket
        buf.add(0); buf.add(12)
        buf.add(0x80.toByte()); buf.add(1)
        return buf.toByteArray()
    }

    private fun loadStoredConfig(): StoredConnectConfig {
        return runCatching {
            if (storageFile.exists()) jsonStore.decodeFromString<StoredConnectConfig>(storageFile.readText())
            else StoredConnectConfig()
        }.getOrDefault(StoredConnectConfig())
    }

    private fun saveStoredConfig() {
        runCatching {
            storageFile.parentFile?.mkdirs()
            storageFile.writeText(jsonStore.encodeToString(config))
        }
    }

    private fun Song.toWireTrack() = WireTrack(
        id = videoId,
        title = title,
        artist = artist,
        artistId = artistId,
        album = albumName,
        albumId = albumId,
        durationMs = durationMillis(),
        thumbnail = thumbnailUrl,
        video = isVideo,
    )

    private fun WireTrack.toSong() = Song(
        videoId = id,
        title = title,
        artist = artist,
        albumName = album,
        albumId = albumId,
        artistId = artistId,
        durationText = durationMs?.takeIf { it > 0L }?.let { ms ->
            val sec = ms / 1000L
            "%d:%02d".format(sec / 60L, sec % 60L)
        },
        thumbnailUrl = thumbnail,
        isVideo = video,
        fromAutoplay = false,
    )

    private fun repeatString(mode: Int): String = when (mode) {
        1 -> "one"
        2 -> "all"
        else -> "off"
    }

    private fun repeatInt(str: String?): Int = when (str) {
        "one" -> 1
        "all" -> 2
        else -> 0
    }

    private fun defaultHostName(): String =
        runCatching { InetAddress.getLocalHost().hostName }.getOrNull()?.ifBlank { null } ?: "Windows PC"
}
