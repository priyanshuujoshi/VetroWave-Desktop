package me.priyanshu.vetrowave.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.music.bitchord.data.model.Song
import me.priyanshu.vetrowave.desktop.connect.ConnectControlMsg
import me.priyanshu.vetrowave.desktop.connect.DesktopLanConnect
import me.priyanshu.vetrowave.desktop.connect.DesktopWifiAndConnect
import me.priyanshu.vetrowave.desktop.state.DesktopAppController
import me.priyanshu.vetrowave.desktop.state.DesktopListenTogether
import me.priyanshu.vetrowave.desktop.state.DesktopRoute
import kotlinx.coroutines.launch
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.awt.image.BufferedImage
import java.io.File
import javax.swing.JFileChooser

/**
 * TeamBitChord-style frosted glass Devices popover (matching user screenshot):
 * `CURRENT DEVICE`, `PHONES ON THIS NETWORK`, 6-digit Pairing Verification, `PAIRED, NOT HERE`,
 * and quick link to Phone Connect & Wi-Fi File Transfer.
 */
@Composable
fun DesktopDevicesPopover(
    controller: DesktopAppController,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val phones by DesktopLanConnect.phones.collectAsState()
    val pairedRecords by DesktopLanConnect.pairedRecords.collectAsState()
    val scanning by DesktopLanConnect.scanning.collectAsState()
    val activePairing by DesktopLanConnect.activePairing.collectAsState()
    val playingOnPhoneId by DesktopLanConnect.playingOnPhoneId.collectAsState()
    val currentSong by controller.currentSong.collectAsState()

    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val dividerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.10f else 0.12f)
    val offlinePaired = pairedRecords.filter { rec -> phones.none { it.id == rec.id && (it.connected || it.paired) } }

    LaunchedEffect(Unit) {
        DesktopLanConnect.scanAndReconnect()
        DesktopListenTogether.probeHealth()
    }
    val partyState by DesktopListenTogether.state.collectAsState()
    val partyHealth by DesktopListenTogether.serverHealth.collectAsState()
    val partyScope = rememberCoroutineScope()
    var joinCode by remember { mutableStateOf("") }
    var partyBusy by remember { mutableStateOf(false) }
    var partyMsg by remember { mutableStateOf<String?>(null) }

    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .width(340.dp)
            .shadow(22.dp, shape, clip = false)
            .desktopVetroGlass(
                shape = shape,
                tintColor = inWindowPopupGlassTint(),
                border = liquidPopupBorder(),
                blurRadius = 34.dp,
            ),
    ) {
        Surface(
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = shape,
            modifier = Modifier.fillMaxWidth(),
        ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "CURRENT DEVICE",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = "Scan phones",
                    tint = if (scanning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .clickable { DesktopLanConnect.scanAndReconnect() },
                )
            }

            // Current PC row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = playingOnPhoneId != null) {
                        playingOnPhoneId?.let { DesktopLanConnect.claimPlaybackBackToPc(it) }
                    }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    Icons.Rounded.Computer,
                    contentDescription = null,
                    tint = if (playingOnPhoneId == null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "This computer",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = DesktopLanConnect.ownDeviceName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (playingOnPhoneId == null) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = "Active",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Text(
                        text = "Switch here",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            activePairing?.let { prompt ->
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Accept on ${prompt.phoneName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = prompt.code.chunked(3).joinToString(" "),
                            style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 2.sp),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Text(
                text = "PHONES ON THIS NETWORK",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp),
            )

            if (phones.isEmpty()) {
                Text(
                    text = if (scanning) "Searching local Wi-Fi..." else "Open VetroWave on Android on this network",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            } else {
                phones.forEach { phone ->
                    val isPhoneSpeaking = playingOnPhoneId == phone.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Smartphone,
                            contentDescription = null,
                            tint = if (phone.connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = phone.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = when {
                                phone.connecting -> "Connecting..."
                                phone.connected && isPhoneSpeaking -> "Playing: ${phone.remoteState?.track?.title ?: "Audio"}"
                                phone.connected -> "Connected · Ready to hand off"
                                else -> "Pair to play on it · ${phone.host}"
                            }
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        when {
                            phone.connected && phone.id != null -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (isPhoneSpeaking) {
                                        val phonePlaying = phone.remoteState?.playing == true
                                        IconButton(
                                            onClick = {
                                                DesktopLanConnect.sendRemoteControl(
                                                    phone.id,
                                                    ConnectControlMsg(action = if (phonePlaying) "pause" else "play"),
                                                )
                                            },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(
                                                if (phonePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                            shape = CircleShape,
                                            modifier = Modifier.clip(CircleShape).clickable {
                                                DesktopLanConnect.claimPlaybackBackToPc(phone.id)
                                                onClose()
                                            },
                                        ) {
                                            Text(
                                                "Pull to PC",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    } else {
                                        Surface(
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                                            shape = CircleShape,
                                            modifier = Modifier.clip(CircleShape).clickable(enabled = currentSong != null) {
                                                DesktopLanConnect.transferPlaybackToPhone(phone.id)
                                                onClose()
                                            },
                                        ) {
                                            Text(
                                                if (currentSong != null) "Play here" else "Ready",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            else -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                                    shape = CircleShape,
                                    modifier = Modifier.clip(CircleShape).clickable {
                                        DesktopLanConnect.pairPhone(phone)
                                    },
                                ) {
                                    Text(
                                        text = if (phone.connecting) "..." else "Pair",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (offlinePaired.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 12.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "PAIRED, NOT HERE",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (offlinePaired.size > 1) {
                        Text(
                            text = "Forget all",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    offlinePaired.forEach { DesktopLanConnect.forgetPhone(it.id) }
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                offlinePaired.forEach { rec ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Smartphone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                            Text("Open VetroWave on it, on this network", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f))
                        }
                        IconButton(
                            onClick = { DesktopLanConnect.forgetPhone(rec.id) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Forget ${rec.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = dividerColor, modifier = Modifier.padding(top = 4.dp))

            // Listen Together / Party section (cross-sync with friends)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = if (partyState.inParty) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "LISTEN TOGETHER · PARTY",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    val dotColor = when {
                        partyState.inParty -> Color(0xFF34C759)
                        partyHealth == DesktopListenTogether.ServerHealth.ONLINE -> Color(0xFF34C759)
                        partyHealth == DesktopListenTogether.ServerHealth.OFFLINE -> Color(0xFFFF453A)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    }
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                }
                if (partyState.inParty) {
                    val liveCode = partyState.code.orEmpty()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Code: $liveCode",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "${partyState.members.size} listening · ${partyState.connection.name.lowercase().replaceFirstChar { it.uppercase() }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                            shape = CircleShape,
                            modifier = Modifier.clip(CircleShape).clickable {
                                runCatching {
                                    Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(liveCode), null)
                                    partyMsg = "Copied code $liveCode"
                                }
                            },
                        ) {
                            Text("Copy", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                        Surface(
                            color = Color(0xFFFF453A).copy(alpha = 0.18f),
                            shape = CircleShape,
                            modifier = Modifier.clip(CircleShape).clickable {
                                partyScope.launch { DesktopListenTogether.leaveParty() }
                            },
                        ) {
                            Text("Leave", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFF6961), modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = joinCode,
                            onValueChange = { joinCode = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(6) },
                            placeholder = { Text("6-char code", style = MaterialTheme.typography.labelSmall) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                            shape = CircleShape,
                            modifier = Modifier.clip(CircleShape).clickable(enabled = !partyBusy && joinCode.length == 6) {
                                partyBusy = true
                                partyMsg = null
                                partyScope.launch {
                                    val acct = controller.account.value
                                    val displayName = acct?.name?.takeIf { it.isNotBlank() } ?: "VetroWave Desktop"
                                    val res = DesktopListenTogether.joinParty(joinCode, displayName, acct?.thumbnailUrl)
                                    partyBusy = false
                                    partyMsg = res.fold(
                                        onSuccess = { "Joined $it" },
                                        onFailure = { e -> e.message?.replace("503", "503 — party server unavailable") ?: "Could not join" },
                                    )
                                }
                            },
                        ) {
                            Text("Join", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            shape = CircleShape,
                            modifier = Modifier.clip(CircleShape).clickable(enabled = !partyBusy) {
                                partyBusy = true
                                partyMsg = null
                                partyScope.launch {
                                    val acct = controller.account.value
                                    val displayName = acct?.name?.takeIf { it.isNotBlank() } ?: "VetroWave Desktop"
                                    val res = DesktopListenTogether.createParty(displayName, acct?.thumbnailUrl)
                                    partyBusy = false
                                    partyMsg = res.fold(
                                        onSuccess = { "Created party $it" },
                                        onFailure = { e -> e.message?.let { m -> if (m.contains("503")) "Party server offline (HTTP 503). Self-host URL needed." else m } ?: "Could not create party" },
                                    )
                                }
                            },
                        ) {
                            Text(if (partyBusy) "..." else "Create", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                    val statusLine = partyMsg ?: partyState.error ?: if (partyHealth == DesktopListenTogether.ServerHealth.OFFLINE) {
                        "Default party server is currently offline (HTTP 503)."
                    } else null
                    if (!statusLine.isNullOrBlank()) {
                        Text(
                            text = statusLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (statusLine.contains("503") || statusLine.contains("offline") || statusLine.contains("Could not")) Color(0xFFFF6961) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = dividerColor, modifier = Modifier.padding(top = 4.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onClose()
                        controller.navigate(DesktopRoute.TRANSFER)
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Column {
                    Text("Connect to Phone & Wi-Fi Transfer", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("Pair by IP, Handoff playback, or Transfer files", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        }
    }
}

/**
 * Dedicated `Wi-Fi & Connect` workspace screen matching VetroWave Mobile:
 * - Direct Phone <-> Desktop Playback Handoff (VetroWave Connect v1)
 * - Two-way Local Wi-Fi File Transfer (`Receive Files` | `Send Files`) with crisp QR Code + Music/VetroWave export
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopTransferAndConnectScreen(controller: DesktopAppController) {
    val wifiRunning by DesktopWifiAndConnect.running.collectAsState()
    val wifiUrl by DesktopWifiAndConnect.url.collectAsState()
    val stagedFiles by DesktopWifiAndConnect.stagedFiles.collectAsState()
    val dropPeers by DesktopWifiAndConnect.nearbyPeers.collectAsState()
    val discovering by DesktopWifiAndConnect.discovering.collectAsState()
    val transferring by DesktopWifiAndConnect.transferring.collectAsState()
    val transferProgress by DesktopWifiAndConnect.transferProgress.collectAsState()
    val receivedFiles by DesktopWifiAndConnect.receivedFiles.collectAsState()

    val connectPhones by DesktopLanConnect.phones.collectAsState()
    val pairedRecords by DesktopLanConnect.pairedRecords.collectAsState()
    val scanning by DesktopLanConnect.scanning.collectAsState()
    val activePairing by DesktopLanConnect.activePairing.collectAsState()
    val playingOnPhoneId by DesktopLanConnect.playingOnPhoneId.collectAsState()
    val currentSong by controller.currentSong.collectAsState()

    var transferModeIsSend by remember { mutableStateOf(false) }
    var manualIp by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        DesktopWifiAndConnect.attachController(controller)
        if (!wifiRunning) DesktopWifiAndConnect.start(controller)
        DesktopWifiAndConnect.refreshReceivedFiles()
        DesktopLanConnect.scanAndReconnect()
    }

    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val cardFill = if (dark) Color(0x14FFFFFF) else Color(0xFFEEF1F6)
    val cardEdge = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.12f else 0.14f)

    Box(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 124.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "Wi-Fi Transfer & Phone Connect",
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Direct same-Wi-Fi playback handoff and offline track transfers between Windows and Android",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = {
                        DesktopLanConnect.scanAndReconnect()
                        DesktopWifiAndConnect.discoverPeers()
                    },
                    enabled = !scanning && !discovering,
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (scanning || discovering) "Scanning..." else "Scan Network",
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            // ---- Section 1: Phone <-> PC Direct Playback Handoff ----
            Surface(
                color = cardFill,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.5.dp, cardEdge),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Phone <-> Desktop Playback Handoff", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("Switch music instantly between This PC (${DesktopLanConnect.ownDeviceName}) and VetroWave Android.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (playingOnPhoneId != null) {
                            Button(onClick = { playingOnPhoneId?.let { DesktopLanConnect.claimPlaybackBackToPc(it) } }) {
                                Text("Bring Back to PC")
                            }
                        }
                    }

                    activePairing?.let { prompt ->
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text("Pairing with ${prompt.phoneName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text("Confirm that your phone shows this 6-digit code and tap Accept.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = prompt.code.chunked(3).joinToString(" "),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = manualIp,
                            onValueChange = { manualIp = it },
                            label = { Text("Phone LAN / Hotspot IP (e.g. 192.168.1.41 or 192.168.43.1)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { DesktopLanConnect.connectOrPairManual(manualIp) },
                            enabled = manualIp.isNotBlank(),
                        ) {
                            Text("Connect IP")
                        }
                    }

                    if (connectPhones.isEmpty() && pairedRecords.isEmpty()) {
                        Text(
                            text = "No VetroWave Android phones connected yet. Open VetroWave on Android on the same Wi-Fi (or phone hotspot) and tap Pair / Connect IP.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    connectPhones.forEach { phone ->
                        val isPhoneSpeaking = playingOnPhoneId == phone.id
                        Surface(
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Smartphone,
                                    contentDescription = null,
                                    tint = if (phone.connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(phone.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = when {
                                            isPhoneSpeaking -> "Active Speaker · ${phone.remoteState?.track?.title ?: "Playing"}"
                                            phone.connected -> "Connected via ${phone.host}"
                                            phone.connecting -> "Connecting..."
                                            else -> "Found on ${phone.host}:${phone.port}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (phone.connected && phone.id != null) {
                                    if (isPhoneSpeaking) {
                                        OutlinedButton(onClick = { DesktopLanConnect.claimPlaybackBackToPc(phone.id) }) {
                                            Text("Switch to PC")
                                        }
                                    } else {
                                        Button(
                                            onClick = { DesktopLanConnect.transferPlaybackToPhone(phone.id) },
                                            enabled = currentSong != null,
                                        ) {
                                            Text("Switch to Phone")
                                        }
                                    }
                                    IconButton(onClick = { DesktopLanConnect.forgetPhone(phone.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Forget", modifier = Modifier.size(18.dp))
                                    }
                                } else {
                                    Button(onClick = { DesktopLanConnect.pairPhone(phone) }) {
                                        Text("Pair")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ---- Section 2: Offline Same-Network Wi-Fi Transfer ----
            Surface(
                color = cardFill,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.5.dp, cardEdge),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.WifiTethering, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Offline Local Wi-Fi File Transfer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("Send & receive MP3, FLAC, M4A, WAV, OPUS offline — zero internet required.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ModeTogglePill("Receive Files", selected = !transferModeIsSend) { transferModeIsSend = false }
                            ModeTogglePill("Send Files", selected = transferModeIsSend) { transferModeIsSend = true }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val qrBitmap = remember(wifiUrl) { wifiUrl?.let { generateQrImageBitmap(it, 180) } }
                        if (qrBitmap != null) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.size(144.dp),
                            ) {
                                Image(
                                    bitmap = qrBitmap,
                                    contentDescription = "Wi-Fi Transfer QR",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize().padding(8.dp),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = wifiUrl ?: "Starting local LAN server...",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (transferModeIsSend) {
                                    "Stage audio files below, then scan for your phone or scan the QR code in any browser on the same Wi-Fi to download them directly."
                                } else {
                                    "Open this link on your phone (or drag/upload tracks from VetroWave Mobile). Received songs save straight to Music/VetroWave."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    if (wifiRunning) DesktopWifiAndConnect.stop() else DesktopWifiAndConnect.start(controller)
                                }) {
                                    Text(if (wifiRunning) "Stop Server" else "Start Server")
                                }
                                if (wifiUrl != null) {
                                    OutlinedButton(onClick = {
                                        runCatching {
                                            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(wifiUrl), null)
                                            controller.showToast("Copied $wifiUrl")
                                        }
                                    }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Copy Link")
                                    }
                                }
                                OutlinedButton(onClick = {
                                    runCatching {
                                        Desktop.getDesktop().open(DesktopWifiAndConnect.receivedDir.apply { mkdirs() })
                                    }
                                }) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Show Received (${receivedFiles.size})")
                                }
                            }
                        }
                    }

                    transferProgress?.let { tp ->
                        val actionLabel = if (tp.direction == DesktopWifiAndConnect.TransferDirection.RECEIVE) "Receiving" else "Sending"
                        val transferredText = DesktopWifiAndConnect.formatTransferBytes(tp.bytesTransferred)
                        val totalText = if (tp.totalBytes > 0L) DesktopWifiAndConnect.formatTransferBytes(tp.totalBytes) else "..."
                        val speedText = if (tp.bytesPerSec > 0L) " · ${DesktopWifiAndConnect.formatTransferBytes(tp.bytesPerSec)}/s" else ""
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (tp.fileCount > 1) {
                                            "$actionLabel (${tp.fileIndex}/${tp.fileCount}): ${tp.fileName}"
                                        } else {
                                            "$actionLabel: ${tp.fileName}"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (transferring) {
                                        TextButton(onClick = { DesktopWifiAndConnect.cancelTransfer() }) {
                                            Text("Cancel")
                                        }
                                    }
                                }
                                if (tp.totalBytes > 0L) {
                                    LinearProgressIndicator(
                                        progress = { tp.fraction },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = if (tp.totalBytes > 0L) {
                                            "$transferredText / $totalText · ${tp.percent}%$speedText"
                                        } else {
                                            "$transferredText transferred$speedText"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (tp.fileCount > 1 && tp.batchTotalBytes > 0L) {
                                        Text(
                                            text = "Batch: ${DesktopWifiAndConnect.formatTransferBytes(tp.batchTransferredBytes)} / ${DesktopWifiAndConnect.formatTransferBytes(tp.batchTotalBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (transferModeIsSend) {
                        HorizontalDivider(thickness = 0.5.dp, color = cardEdge)
                        val stagedTotalSize = DesktopWifiAndConnect.formatTransferBytes(stagedFiles.sumOf { it.file.length().coerceAtLeast(0L) })
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (stagedFiles.isNotEmpty()) {
                                    "Staged Tracks to Send (${stagedFiles.size} · $stagedTotalSize)"
                                } else {
                                    "Staged Tracks to Send (0)"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    val chooser = JFileChooser().apply { isMultiSelectionEnabled = true }
                                    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                                        DesktopWifiAndConnect.stageFiles(chooser.selectedFiles.toList())
                                    }
                                }) {
                                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Select Audio Files")
                                }
                            }
                        }
                        stagedFiles.forEach { sf ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "${sf.file.name} · ${DesktopWifiAndConnect.formatTransferBytes(sf.file.length())}",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { DesktopWifiAndConnect.removeStagedFile(sf.id) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }

                    if (dropPeers.isNotEmpty()) {
                        HorizontalDivider(thickness = 0.5.dp, color = cardEdge)
                        Text("Nearby VetroWave Wi-Fi Drop Receivers", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        dropPeers.forEach { peer ->
                            val peerTotalSize = DesktopWifiAndConnect.formatTransferBytes(peer.files.sumOf { it.sizeBytes.coerceAtLeast(0L) })
                            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(peer.deviceName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text("${peer.files.size} tracks staged ($peerTotalSize) · ${peer.baseUrl}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (stagedFiles.isNotEmpty()) {
                                            Button(
                                                onClick = {
                                                    DesktopWifiAndConnect.pushStagedToPeer(peer) { sent, total ->
                                                        controller.showToast("Sent $sent/$total tracks to ${peer.deviceName}")
                                                    }
                                                },
                                                enabled = !transferring,
                                            ) {
                                                Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text("Send (${stagedFiles.size})")
                                            }
                                        }
                                        if (peer.files.isNotEmpty()) {
                                            OutlinedButton(
                                                onClick = {
                                                    DesktopWifiAndConnect.pullAllFromPeer(peer) { saved, total ->
                                                        controller.showToast("Saved $saved/$total tracks to Music/VetroWave")
                                                    }
                                                },
                                                enabled = !transferring,
                                            ) {
                                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text("Receive All (${peer.files.size})")
                                            }
                                        }
                                    }
                                }
                                peer.files.forEach { remote ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "${remote.name} · ${DesktopWifiAndConnect.formatTransferBytes(remote.sizeBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = {
                                                DesktopWifiAndConnect.pullSingleFromPeer(peer, remote) { ok, msg ->
                                                    controller.showToast(if (ok) "Saved $msg" else msg)
                                                }
                                            },
                                            enabled = !transferring,
                                            modifier = Modifier.size(26.dp),
                                        ) {
                                            Icon(Icons.Rounded.Download, contentDescription = "Download track", modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (receivedFiles.isNotEmpty()) {
                        HorizontalDivider(thickness = 0.5.dp, color = cardEdge)
                        Text("Received in Music/VetroWave (Ordered Newest First)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        receivedFiles.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${idx + 1}. ${item.file.name} · ${DesktopWifiAndConnect.formatTransferBytes(item.sizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        runCatching { Desktop.getDesktop().open(item.file) }
                                    },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Open file", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeTogglePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        shape = CircleShape,
        border = BorderStroke(0.85.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
        modifier = Modifier.clip(CircleShape).clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

private fun generateQrImageBitmap(text: String, sizePx: Int): ImageBitmap? = runCatching {
    val hints = mapOf(EncodeHintType.MARGIN to 1)
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    val img = BufferedImage(sizePx, sizePx, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until sizePx) {
        for (x in 0 until sizePx) {
            img.setRGB(x, y, if (matrix[x, y]) 0xFF111318.toInt() else 0xFFFFFFFF.toInt())
        }
    }
    img.toComposeImageBitmap()
}.getOrNull()
