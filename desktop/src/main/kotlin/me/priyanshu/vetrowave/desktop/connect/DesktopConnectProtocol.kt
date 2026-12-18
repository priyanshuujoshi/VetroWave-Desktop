package me.priyanshu.vetrowave.desktop.connect

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * TeamBitChord / VetroWave Connect v1 wire protocol — exact field-for-field match with
 * `VetroWave-Mobile/app/.../connect/ConnectProtocol.kt`.
 */
object DesktopConnectProtocol {
    const val VERSION = 1
    const val SERVICE_TYPE = "_bitchord._tcp"
    const val DEFAULT_PORT = 47231
    const val PATH = "/connect"

    const val QUEUE_AHEAD = 150
    const val QUEUE_BEHIND = 20

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        classDiscriminator = "t"
    }
}

@Serializable
sealed interface ConnectMsg

@Serializable
@SerialName("hello")
data class ConnectHello(
    val v: Int = DesktopConnectProtocol.VERSION,
    val id: String,
    val name: String,
    val platform: String,
    val form: String,
    val app: String = "",
    val nonce: String,
    val known: Boolean? = null,
) : ConnectMsg

@Serializable
@SerialName("pair")
data class ConnectPairOffer(
    val pub: String,
) : ConnectMsg

@Serializable
@SerialName("ready")
data class ConnectReady(val name: String? = null) : ConnectMsg

@Serializable
@SerialName("error")
data class ConnectWireError(
    val code: String,
    val message: String? = null,
) : ConnectMsg

@Serializable
@SerialName("ping")
data class ConnectPing(val at: Long) : ConnectMsg

@Serializable
@SerialName("pong")
data class ConnectPong(val at: Long) : ConnectMsg

@Serializable
data class WireTrack(
    val id: String,
    val title: String,
    val artist: String = "",
    val artistId: String? = null,
    val album: String? = null,
    val albumId: String? = null,
    val durationMs: Long? = null,
    val thumbnail: String? = null,
    val explicit: Boolean = false,
    val video: Boolean = false,
)

@Serializable
@SerialName("state")
data class ConnectStateMsg(
    val active: Boolean,
    val playing: Boolean,
    val buffering: Boolean = false,
    val ended: Boolean = false,
    val track: WireTrack? = null,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val volume: Float = 1f,
    val repeat: String = "off",
    val shuffle: Boolean = false,
    val rate: Float = 1f,
) : ConnectMsg

@Serializable
@SerialName("queue")
data class ConnectQueueMsg(
    val tracks: List<WireTrack>,
    val index: Int,
) : ConnectMsg

@Serializable
@SerialName("load")
data class ConnectLoadMsg(
    val tracks: List<WireTrack>,
    val index: Int,
    val positionMs: Long,
    val playing: Boolean,
    val repeat: String = "off",
    val shuffle: Boolean = false,
) : ConnectMsg

@Serializable
@SerialName("control")
data class ConnectControlMsg(
    val action: String,
    val positionMs: Long? = null,
    val id: String? = null,
    val index: Int? = null,
    val volume: Float? = null,
    val repeat: String? = null,
    val shuffle: Boolean? = null,
    val autoplay: Boolean? = null,
) : ConnectMsg

@Serializable
@SerialName("release")
data class ConnectReleaseMsg(val stop: Boolean = true) : ConnectMsg

@Serializable
@SerialName("device")
data class ConnectDeviceMsg(val name: String) : ConnectMsg

@Serializable
@SerialName("addonsRequest")
data object ConnectAddonsRequestMsg : ConnectMsg

@Serializable
data class WireAddon(
    val url: String,
    val name: String,
    val kind: String = "addon",
)

@Serializable
@SerialName("addons")
data class ConnectAddonsMsg(val addons: List<WireAddon>) : ConnectMsg

@Serializable
@SerialName("favorite")
data class ConnectFavoriteMsg(val id: String, val liked: Boolean) : ConnectMsg
