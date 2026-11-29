package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AppPreferences
import com.example.engine.CrossNetworkSyncPayload
import com.example.engine.DesktopAppExporter
import com.example.engine.LocalPcWebServer
import com.example.engine.PcNetworkSyncManager
import com.example.engine.PublicPcTunnelManager
import com.example.engine.SyncConnectionStatus
import com.example.engine.TunnelStatus
import com.example.model.DEFAULT_CLOUD_RELAY_URL
import com.example.model.DEFAULT_REMOTE_WEBSITE_URL
import com.example.model.DetectedNetworkType
import com.example.model.PcSyncMode
import com.example.model.PcSyncSettings
import com.example.model.SurveyorProfile
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.neuClickable
import com.example.ui.theme.neuSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AnimatedCompassBadge(
    modifier: Modifier = Modifier,
    sizeDp: Int = 46
) {
    val infinite = rememberInfiniteTransition(label = "brandPulse")
    val pulse by infinite.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "brandScale"
    )

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .graphicsLayer {
                scaleX = pulse
                scaleY = pulse
            }
            .neuSurface(cornerRadius = 14.dp, elevation = 5.dp)
            .padding(2.dp)
            .clip(RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_launcher_art),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
        )
    }
}

@Composable
fun NeuFeatureCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    badge: String? = null,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .testTag(testTag)
            .neuClickable(cornerRadius = 22.dp, elevation = 6.dp, onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .neuSurface(
                        cornerRadius = 15.dp,
                        elevation = 4.dp,
                        backgroundColor = accentColor.copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(25.dp)
                )
            }

            if (!badge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun NeuPillChip(
    text: String,
    selected: Boolean,
    icon: ImageVector? = null,
    testTag: String = "",
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.02f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "chipScale"
    )
    val palette = LocalNeuPalette.current
    val bg = if (selected) MaterialTheme.colorScheme.primary else palette.surface
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .neuClickable(
                cornerRadius = 16.dp,
                elevation = if (selected) 2.dp else 5.dp,
                backgroundColor = bg,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun ExitConfirmationDialog(
    onDismiss: () -> Unit,
    onConfirmExit: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalNeuPalette.current.surface,
        shape = RoundedCornerShape(26.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .neuSurface(
                        cornerRadius = 28.dp,
                        elevation = 4.dp,
                        backgroundColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
            }
        },
        title = {
            Text(
                text = stringResource(R.string.exit_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = stringResource(R.string.exit_dialog_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmExit,
                modifier = Modifier.testTag("confirm_exit_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.exit_confirm))
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_exit_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.exit_cancel))
            }
        }
    )
}

@Composable
fun BottomSwipeToastBanner(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lastArtifact by com.example.engine.ExportStreamWriter.lastExport.collectAsStateWithLifecycle()
    val freshArtifact = remember(message, lastArtifact) {
        val art = lastArtifact
        val msg = message.orEmpty()
        val isExportMsg = msg.contains("সেভ") || msg.contains("সংরক্ষিত") || msg.contains("তৈরি") ||
            msg.contains("PDF", true) || msg.contains("PNG", true) || msg.contains("DOCX", true) ||
            msg.contains("ZIP", true) || msg.contains("CSV", true) || msg.contains("KMZ", true)
        if (art != null && art.uri != null && isExportMsg && (System.currentTimeMillis() - art.timestampMillis) <= 5000L) {
            art
        } else null
    }
    val effectiveActionLabel = actionLabel ?: if (freshArtifact != null) "খুলুন" else null
    val effectiveAction: (() -> Unit)? = onAction ?: freshArtifact?.let { art ->
        {
            art.uri?.let { u ->
                com.example.engine.ExportStreamWriter.openExportedUri(context, u, art.mimeType)
            }
            Unit
        }
    }

    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            delay(if (effectiveAction != null) 4200L else 2400L)
            onDismiss()
        }
    }

    var dragX by remember(message) { mutableFloatStateOf(0f) }

    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
        modifier = modifier
    ) {
        val text = message.orEmpty()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .offset { IntOffset(dragX.roundToInt(), 0) }
                .pointerInput(text) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, dragAmount ->
                            dragX += dragAmount
                            if (abs(dragX) > 95f) {
                                onDismiss()
                            }
                        },
                        onDragEnd = {
                            if (abs(dragX) > 70f) onDismiss() else dragX = 0f
                        },
                        onDragCancel = { dragX = 0f }
                    )
                }
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xEE18262E))
                .clickable { onDismiss() }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = Color(0xFF4CE0A8),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (effectiveActionLabel != null && effectiveAction != null) {
                Surface(
                    color = Color(0xFF4CE0A8),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            effectiveAction.invoke()
                            onDismiss()
                        }
                        .testTag("toast_open_exported_file")
                ) {
                    Text(
                        text = effectiveActionLabel,
                        color = Color(0xFF0B221D),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss",
                tint = Color(0xFFB0BEC5),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun PrecisionNudgePad(
    targetIsPoint: Boolean,
    hasAnyPoint: Boolean,
    activePointLabel: String,
    stepLevel: Int,
    onStepLevelChange: (Int) -> Unit,
    onToggleTargetMode: (Boolean) -> Unit,
    onCyclePoint: (Int) -> Unit,
    onNudge: (dxPx: Float, dyPx: Float) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Level 0 = ultra-fine 1% precision (0.06 screen px) so e.g. 27.11 -> 27.90 moves smoothly unit-by-unit
    val stepPx = when (stepLevel) {
        0 -> 0.06f
        1 -> 0.35f
        2 -> 2.0f
        else -> 8.0f
    }
    val stepLabel = when (stepLevel) {
        0 -> "১% অতি সূক্ষ্ম"
        1 -> "সূক্ষ্ম (১px)"
        2 -> "মাঝারি (৪px)"
        else -> "বেশি (১২px)"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xF215232C))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Row 1: Target Switch (পয়েন্টার / বিন্দু) + Point Cycler + Step Precision Selector + Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x28FFFFFF))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (!targetIsPoint) Color(0xFF0F6B54) else Color.Transparent)
                        .clickable { onToggleTargetMode(false) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "পয়েন্টার",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (targetIsPoint && hasAnyPoint) Color(0xFFE08A00) else Color.Transparent
                        )
                        .clickable(enabled = hasAnyPoint) { onToggleTargetMode(true) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "বিন্দু",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasAnyPoint) Color.White else Color.White.copy(alpha = 0.38f),
                        maxLines = 1
                    )
                }
            }

            if (hasAnyPoint) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x28FFFFFF))
                            .clickable { onCyclePoint(-1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("‹", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = activePointLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (targetIsPoint) Color(0xFFFFD54F) else Color(0xFF80CBC4),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x28FFFFFF))
                            .clickable { onCyclePoint(1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("›", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }

            // Step precision cycle pill
            Box(
                modifier = Modifier
                    .testTag("nudge_step_toggle")
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1E3A46))
                    .clickable { onStepLevelChange((stepLevel + 1) % 4) }
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stepLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFE082),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0x28FFFFFF))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close Nudge Pad",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        // Row 2: Dedicated horizontal D-Pad strip (placed below the map so the map stays 100% clear)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NudgeDirButton(
                symbol = "◀ বাম",
                desc = "Move Left",
                testTag = "nudge_left_btn",
                modifier = Modifier.weight(1f),
                onTrigger = { onNudge(-stepPx, 0f) }
            )
            NudgeDirButton(
                symbol = "▲ উপর",
                desc = "Move Up",
                testTag = "nudge_up_btn",
                modifier = Modifier.weight(1f),
                onTrigger = { onNudge(0f, -stepPx) }
            )
            NudgeDirButton(
                symbol = "▼ নিচ",
                desc = "Move Down",
                testTag = "nudge_down_btn",
                modifier = Modifier.weight(1f),
                onTrigger = { onNudge(0f, stepPx) }
            )
            NudgeDirButton(
                symbol = "ডান ▶",
                desc = "Move Right",
                testTag = "nudge_right_btn",
                modifier = Modifier.weight(1f),
                onTrigger = { onNudge(stepPx, 0f) }
            )
        }
    }
}

@Composable
private fun NudgeDirButton(
    symbol: String,
    desc: String,
    testTag: String,
    modifier: Modifier = Modifier,
    onTrigger: () -> Unit
) {
    val latestTrigger by androidx.compose.runtime.rememberUpdatedState(onTrigger)
    Box(
        modifier = modifier
            .height(38.dp)
            .testTag(testTag)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x36FFFFFF))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val downEvent = awaitPointerEvent()
                        val down = downEvent.changes.firstOrNull { it.pressed } ?: continue
                        down.consume()
                        latestTrigger()
                        var elapsed = 0L
                        var nextFire = 280L
                        while (true) {
                            val res = withTimeoutOrNull(45L) { awaitPointerEvent() }
                            if (res != null) {
                                val stillPressed = res.changes.any { it.pressed }
                                res.changes.forEach { it.consume() }
                                if (!stillPressed) break
                            } else {
                                elapsed += 45L
                                if (elapsed >= nextFire) {
                                    latestTrigger()
                                    nextFire += 75L
                                }
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun PcInstallLinkCard(
    surveyorProfile: SurveyorProfile = SurveyorProfile(),
    onPreviewPcMode: (String) -> Unit = {},
    onCopySuccess: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val appPrefs = remember(context) { AppPreferences(context) }

    val serverState by LocalPcWebServer.state.collectAsStateWithLifecycle()
    val tunnelState by PublicPcTunnelManager.state.collectAsStateWithLifecycle()
    val pcSyncSettings by appPrefs.pcSyncSettingsFlow.collectAsStateWithLifecycle(initialValue = PcSyncSettings())
    val savedKhatians by appPrefs.customKhatiansFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val syncState by PcNetworkSyncManager.state.collectAsStateWithLifecycle()

    var showSyncSettingsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(serverState, tunnelState, pcSyncSettings, savedKhatians, surveyorProfile) {
        PcNetworkSyncManager.refreshState(context, pcSyncSettings, serverState, tunnelState)
        val payloadJson = Json { encodeDefaults = true }.encodeToString(
            CrossNetworkSyncPayload(
                exportedAtMillis = System.currentTimeMillis(),
                surveyorProfile = surveyorProfile.copy(photoUri = null),
                khatians = savedKhatians.take(15).map { it.copy(referenceDocPath = null) }
            )
        )
        LocalPcWebServer.updateSyncPayload(payloadJson)
    }

    val pulseTransition = rememberInfiniteTransition(label = "sync_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sync_pulse_alpha"
    )

    val statusTint = when (syncState.syncStatus) {
        SyncConnectionStatus.LOCAL_CONNECTED -> Color(0xFF0F6B54)
        SyncConnectionStatus.REMOTE_READY, SyncConnectionStatus.CLOUD_RELAY_READY -> Color(0xFF1A73E8)
        SyncConnectionStatus.NETWORK_MISMATCH_PROMPT -> Color(0xFFD49A17)
        SyncConnectionStatus.CHECKING -> Color(0xFF1B7B8C)
        SyncConnectionStatus.ERROR -> MaterialTheme.colorScheme.error
        SyncConnectionStatus.IDLE -> Color(0xFF0F6B54)
    }

    val networkBadgeText = when (syncState.detectedNetwork) {
        DetectedNetworkType.LOCAL_WIFI -> "Wi-Fi / Hotspot"
        DetectedNetworkType.CELLULAR_REMOTE -> "মোবাইল ডাটা (ভিন্ন নেটওয়ার্ক)"
        DetectedNetworkType.OFFLINE -> "অফলাইন"
    }

    val modeBadgeText = when {
        tunnelState.status == TunnelStatus.CONNECTED -> "পাবলিক HTTPS টানেল (${tunnelState.providerName})"
        syncState.activeMode == PcSyncMode.REMOTE_ACCESS && syncState.useCloudRelay -> "ক্লাউড-রিলে (${syncState.relayRoomCode})"
        syncState.activeMode == PcSyncMode.REMOTE_ACCESS -> "রিমোট অ্যাক্সেস মোড"
        else -> "লোকাল Wi-Fi মোড"
    }

    val toggleRemoteMode: (Boolean) -> Unit = { enabled ->
        val updated = pcSyncSettings.copy(
            mode = if (enabled) PcSyncMode.REMOTE_ACCESS else PcSyncMode.LOCAL_WIFI
        )
        scope.launch {
            appPrefs.savePcSyncSettings(updated)
            if (enabled) {
                if (updated.autoStartPublicTunnel) {
                    PublicPcTunnelManager.start(context, surveyorProfile)
                }
                PcNetworkSyncManager.refreshState(context, updated, serverState, PublicPcTunnelManager.state.value)
                onCopySuccess("রিমোট অ্যাক্সেস চালু হয়েছে — পাবলিক URL তৈরি হচ্ছে")
            } else {
                PublicPcTunnelManager.stop()
                PcNetworkSyncManager.refreshState(context, updated, serverState, PublicPcTunnelManager.state.value)
                onCopySuccess("লোকাল Wi-Fi মোডে ফিরে আসা হয়েছে")
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .neuSurface(cornerRadius = 22.dp, elevation = 6.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1A73E8).copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Computer,
                    contentDescription = "PC / Laptop Version",
                    tint = Color(0xFF1A73E8),
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ভূমি সেবা ডিজিটাল — একক সিস্টেম (PC ও Android)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "কাছে (একই Wi-Fi) বা দূরে (ফোন ডাটা + বাসার PC Wi-Fi) — যেকোনো নেটওয়ার্কে কাস্টম খতিয়ান ও PNG/PDF ডাউনলোড চালু রাখুন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { showSyncSettingsDialog = true },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("pc_sync_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "PC সিঙ্ক ও রিমোট অ্যাক্সেস সেটিংস",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Visual Connectivity Status Indicator Banner + Switch to Remote Access Toggle
        Surface(
            color = statusTint.copy(alpha = 0.10f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pc_connectivity_status_banner")
        ) {
            Column(
                modifier = Modifier.padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .alpha(if (syncState.syncStatus == SyncConnectionStatus.ERROR) 1f else pulseAlpha)
                            .clip(CircleShape)
                            .background(statusTint)
                    )
                    Icon(
                        imageVector = when {
                            syncState.activeMode == PcSyncMode.REMOTE_ACCESS -> Icons.Rounded.Public
                            syncState.detectedNetwork == DetectedNetworkType.CELLULAR_REMOTE -> Icons.Rounded.SignalCellularAlt
                            syncState.detectedNetwork == DetectedNetworkType.OFFLINE -> Icons.Rounded.WifiOff
                            else -> Icons.Rounded.Wifi
                        },
                        contentDescription = null,
                        tint = statusTint,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = syncState.statusLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = statusTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (syncState.statusSubtext.isNotBlank()) {
                            Text(
                                text = syncState.statusSubtext,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            PcNetworkSyncManager.refreshState(context, pcSyncSettings, serverState, tunnelState)
                            if (syncState.activeMode == PcSyncMode.REMOTE_ACCESS) {
                                scope.launch {
                                    val target = tunnelState.publicUrl.ifBlank { pcSyncSettings.cloudRelayUrl }
                                    val res = PcNetworkSyncManager.probeRemoteEndpoint(target)
                                    onCopySuccess(res.message)
                                }
                            } else {
                                LocalPcWebServer.refreshNetworkUrl()
                                onCopySuccess("নেটওয়ার্ক স্ট্যাটাস আপডেট হয়েছে")
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pc_status_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "সংযোগ স্ট্যাটাস রিফ্রেশ",
                            tint = statusTint
                        )
                    }
                }

                // Network vs Mode pills + real-time latency badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "নেটওয়ার্ক: $networkBadgeText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1
                        )
                    }
                    Surface(
                        color = statusTint.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = modeBadgeText + (syncState.lastLatencyMs?.let { " • ${it}ms" } ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusTint,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Instant Toggle: Switch to Remote Access (Cross-Network Mode)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                        .clickable {
                            toggleRemoteMode(pcSyncSettings.mode != PcSyncMode.REMOTE_ACCESS)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (syncState.activeMode == PcSyncMode.REMOTE_ACCESS) {
                                "রিমোট অ্যাক্সেস চালু (যেকোনো নেটওয়ার্ক)"
                            } else {
                                "রিমোট অ্যাক্সেসে সুইচ করুন"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (tunnelState.publicUrl.isNotBlank()) {
                                "লাইভ লিংক: ${tunnelState.publicUrl}"
                            } else if (syncState.detectedNetwork == DetectedNetworkType.CELLULAR_REMOTE) {
                                "ফোনে ডাটা ও PC-তে Wi-Fi থাকলে এটি চালু করুন — পাবলিক লিংক ও ক্লাউড-রিলে দেবে"
                            } else {
                                "নিজস্ব ওয়েবসাইট ছাড়াই যেকোনো নেটওয়ার্কে PC চালাতে এটি অন করুন"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = syncState.activeMode == PcSyncMode.REMOTE_ACCESS,
                        onCheckedChange = { enabled -> toggleRemoteMode(enabled) },
                        modifier = Modifier.testTag("pc_remote_switch_toggle")
                    )
                }
            }
        }

        // Cross-Network Built-in Public Tunnel + Live Cloud Relay Card (Works on ANY network without user hosting)
        if (syncState.activeMode == PcSyncMode.REMOTE_ACCESS) {
            val relayTopicUrl = PcNetworkSyncManager.buildCloudRelayTopicUrl(
                pcSyncSettings.cloudRelayUrl,
                syncState.relayRoomCode
            )
            val livePublicWithRelay = if (tunnelState.publicUrl.isNotBlank()) {
                "${tunnelState.publicUrl}/#relay=${syncState.relayRoomCode}"
            } else {
                ""
            }
            val displayUrl = livePublicWithRelay.ifBlank {
                syncState.lastSyncUrl.ifBlank {
                    pcSyncSettings.customRemoteUrl.ifBlank { relayTopicUrl }
                }
            }
            Surface(
                color = Color(0xFF1A73E8).copy(alpha = 0.08f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 1) Built-in Public Internet URL Tunnel Control
                    Button(
                        onClick = {
                            if (tunnelState.status == TunnelStatus.CONNECTED || tunnelState.status == TunnelStatus.CONNECTING) {
                                PublicPcTunnelManager.stop()
                                onCopySuccess("পাবলিক ইন্টারনেট URL বন্ধ হয়েছে")
                            } else {
                                PublicPcTunnelManager.start(context, surveyorProfile)
                                onCopySuccess("যেকোনো নেটওয়ার্কের জন্য পাবলিক HTTPS URL তৈরি হচ্ছে...")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when (tunnelState.status) {
                                TunnelStatus.CONNECTED -> Color(0xFFC93B52)
                                TunnelStatus.CONNECTING -> Color(0xFF1B7B8C)
                                else -> Color(0xFF1A73E8)
                            }
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pc_tunnel_toggle_button")
                    ) {
                        if (tunnelState.status == TunnelStatus.CONNECTING) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("পাবলিক HTTPS URL তৈরি হচ্ছে... (বাতিল)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            Icon(
                                imageVector = if (tunnelState.status == TunnelStatus.CONNECTED) Icons.Rounded.Stop else Icons.Rounded.Public,
                                contentDescription = "Toggle Public Internet URL",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (tunnelState.status == TunnelStatus.CONNECTED) {
                                    "পাবলিক HTTPS URL চালু আছে (বন্ধ করুন)"
                                } else {
                                    "পাবলিক ইন্টারনেট URL চালু করুন (Any Network)"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (tunnelState.status == TunnelStatus.CONNECTED && livePublicWithRelay.isNotBlank()) {
                        Surface(
                            color = Color(0xFF0F6B54).copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(livePublicWithRelay))
                                    onCopySuccess("পাবলিক HTTPS লিংক কপি হয়েছে!")
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = Color(0xFF0F6B54),
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "লাইভ পাবলিক URL (${tunnelState.providerName}) — ট্যাপ করে কপি করুন:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF0F6B54),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = livePublicWithRelay,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    } else if (!tunnelState.errorMessage.isNullOrBlank()) {
                        Text(
                            text = "${tunnelState.statusMessage} (${tunnelState.errorMessage})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    // 2) Always-Available HTTPS Cloud Relay Room Code (Works even if carrier blocks SSH)
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = Color(0xFF1A73E8),
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ক্লাউড-রিলে রুম কোড (যেকোনো নেটওয়ার্ক)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = syncState.relayRoomCode,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1A73E8)
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(syncState.relayRoomCode))
                                    onCopySuccess("ক্লাউড কোড (${syncState.relayRoomCode}) কপি হয়েছে!")
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("pc_relay_code_copy_button")
                            ) {
                                Text("কোড কপি", maxLines = 1)
                            }
                        }
                    }

                    Text(
                        text = "যেকোনো নেটওয়ার্কে PC চালাতে: উপরের পাবলিক URL PC ব্রাউজারে খুলুন, অথবা PC-তে অফলাইন HTML খুলে '${syncState.relayRoomCode}' কোড দিন ও 'খতিয়ান সিঙ্ক' চাপুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val res = PcNetworkSyncManager.syncKhatiansToRemoteEndpoint(
                                        context = context,
                                        settings = pcSyncSettings,
                                        profile = surveyorProfile,
                                        khatians = savedKhatians,
                                        publicTunnelUrl = tunnelState.publicUrl
                                    )
                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(res.shareableSyncUrl))
                                    onCopySuccess(res.statusMessage)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A73E8)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pc_remote_sync_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudSync,
                                contentDescription = "Sync Khatians via Cloud Relay",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("খতিয়ান সিঙ্ক ও লিংক কপি", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val target = tunnelState.publicUrl.ifBlank { pcSyncSettings.cloudRelayUrl }
                                    val res = PcNetworkSyncManager.probeRemoteEndpoint(target)
                                    onCopySuccess(res.message)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("pc_remote_probe_button")
                        ) {
                            Text("যাচাই", maxLines = 1)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(displayUrl))
                                onCopySuccess("ক্রস-নেটওয়ার্ক URL কপি হয়েছে!")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pc_remote_copy_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Remote URL", modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("কপি", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                val targetShare = if (tunnelState.publicUrl.isNotBlank()) {
                                    PcNetworkSyncManager.buildCrossNetworkSyncUrl(
                                        baseUrl = tunnelState.publicUrl,
                                        profile = surveyorProfile,
                                        khatians = savedKhatians,
                                        relayRoomCode = syncState.relayRoomCode
                                    )
                                } else {
                                    displayUrl
                                }
                                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_SUBJECT, "ভূমি সেবা ডিজিটাল — যেকোনো নেটওয়ার্কে PC অ্যাক্সেস")
                                    putExtra(
                                        android.content.Intent.EXTRA_TEXT,
                                        if (tunnelState.publicUrl.isNotBlank()) {
                                            "যেকোনো নেটওয়ার্ক থেকে কম্পিউটার বা মোবাইলের ব্রাউজারে খুলুন:\n$targetShare\n\nক্লাউড-রিলে কোড: ${syncState.relayRoomCode}"
                                        } else {
                                            "PC-তে BhumiSebaDigital_PC.html খুলে ক্লাউড-রিলে কোড দিন: ${syncState.relayRoomCode}\nরিলে চ্যানেল: $relayTopicUrl"
                                        }
                                    )
                                }
                                context.startActivity(
                                    android.content.Intent.createChooser(shareIntent, "ক্রস-নেটওয়ার্ক লিংক শেয়ার করুন")
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pc_remote_share_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share Remote URL", modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("শেয়ার", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                val previewTarget = livePublicWithRelay.ifBlank {
                                    pcSyncSettings.customRemoteUrl.ifBlank {
                                        serverState.loopbackUrl.ifBlank { relayTopicUrl }
                                    }
                                }
                                onPreviewPcMode(previewTarget)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pc_remote_preview_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open Remote URL", modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("খুলুন", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Method 1: Live Phone Wi-Fi / Hotspot Server for PC Browser (Real working local HTTP server)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    if (serverState.isRunning) {
                        LocalPcWebServer.stop()
                        onCopySuccess("PC লাইভ সার্ভার বন্ধ হয়েছে")
                    } else {
                        LocalPcWebServer.start(context, surveyorProfile)
                        onCopySuccess("PC লাইভ সার্ভার চালু হচ্ছে...")
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (serverState.isRunning) Color(0xFFC93B52) else Color(0xFF0F6B54)
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("pc_server_toggle_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = if (serverState.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (serverState.isRunning) "PC সার্ভার চালু আছে (বন্ধ করুন)"
                    else "PC লাইভ Wi-Fi সার্ভার চালু করুন",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (serverState.isRunning) {
                IconButton(
                    onClick = {
                        LocalPcWebServer.refreshNetworkUrl()
                        onCopySuccess("Wi-Fi / Hotspot IP আপডেট হয়েছে")
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh IP"
                    )
                }
            }
        }

        if (serverState.isRunning && serverState.lanUrl.isNotBlank()) {
            Surface(
                color = Color(0xFF0F6B54).copy(alpha = 0.09f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = Color(0xFF0F6B54),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = serverState.lanUrl,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(serverState.lanUrl))
                                    onCopySuccess("PC সার্ভার লিংক কপি হয়েছে!")
                                }
                        )
                    }

                    Text(
                        text = serverState.networkHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(serverState.lanUrl))
                                onCopySuccess("PC সার্ভার লিংক কপি হয়েছে!")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pc_link_copy_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("কপি", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_SUBJECT, "ভূমি সেবা ডিজিটাল — PC লাইভ সার্ভার")
                                    putExtra(
                                        android.content.Intent.EXTRA_TEXT,
                                        "কম্পিউটারের Chrome/Edge ব্রাউজারে এই ঠিকানা লিখে খুলুন (একই Wi-Fi বা Hotspot):\n${serverState.lanUrl}"
                                    )
                                }
                                context.startActivity(
                                    android.content.Intent.createChooser(shareIntent, "PC সার্ভার লিংক শেয়ার করুন")
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pc_link_share_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("শেয়ার", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                if (serverState.loopbackUrl.isNotBlank()) {
                                    onPreviewPcMode(serverState.loopbackUrl)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pc_preview_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInBrowser,
                                contentDescription = "Preview PC Version",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("প্রিভিউ", maxLines = 1)
                        }
                    }
                }
            }
        }

        if (!serverState.errorMessage.isNullOrBlank()) {
            Text(
                text = serverState.errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        // Method 2: Guaranteed 100% Offline Standalone PC Software File (.html) — also uploadable to salam.whf.bz
        OutlinedButton(
            onClick = {
                runCatching {
                    val res = DesktopAppExporter.saveStandalonePcHtmlApp(context, surveyorProfile)
                    onCopySuccess("অফলাইন PC সফটওয়্যার সেভ হয়েছে: ${res.displayPath}")
                    if (res.uri != null) {
                        val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/html"
                            putExtra(android.content.Intent.EXTRA_STREAM, res.uri)
                            putExtra(android.content.Intent.EXTRA_SUBJECT, "BhumiSebaDigital_PC.html — কম্পিউটার ভার্সন")
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(
                            android.content.Intent.createChooser(sendIntent, "PC-তে পাঠান (WhatsApp/Telegram/Email)")
                        )
                    }
                }.onFailure { err ->
                    onCopySuccess("PC ফাইল তৈরি ব্যর্থ: ${err.localizedMessage ?: "ত্রুটি"}")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pc_download_html_app_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = "Save Offline PC Software",
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text("অফলাইন PC সফটওয়্যার (.html) সেভ ও PC-তে পাঠান", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        Text(
            text = "টিপস: এই .html ফাইলটি যেকোনো PC-তে রাখলে '${syncState.relayRoomCode}' কোড দিয়ে যেকোনো নেটওয়ার্ক (ফোন ডাটা + বাসার Wi-Fi) থেকে খতিয়ান সিঙ্ক ও PNG/PDF ডাউনলোড করতে পারবেন।",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (showSyncSettingsDialog) {
        PcSyncSettingsDialog(
            initialSettings = pcSyncSettings,
            defaultRoomCode = syncState.relayRoomCode,
            onDismiss = { showSyncSettingsDialog = false },
            onSave = { updated ->
                scope.launch {
                    appPrefs.savePcSyncSettings(updated)
                    if (updated.mode == PcSyncMode.REMOTE_ACCESS && updated.autoStartPublicTunnel) {
                        PublicPcTunnelManager.start(context, surveyorProfile)
                    } else if (updated.mode == PcSyncMode.LOCAL_WIFI) {
                        PublicPcTunnelManager.stop()
                    }
                    PcNetworkSyncManager.refreshState(context, updated, serverState, PublicPcTunnelManager.state.value)
                    showSyncSettingsDialog = false
                    onCopySuccess(
                        if (updated.mode == PcSyncMode.REMOTE_ACCESS) {
                            "রিমোট ও ক্লাউড-রিলে মোড সংরক্ষিত (কোড: ${updated.relayRoomCode})"
                        } else {
                            "লোকাল Wi-Fi মোড সংরক্ষিত হয়েছে"
                        }
                    )
                }
            }
        )
    }
}

@Composable
fun PcSyncSettingsDialog(
    initialSettings: PcSyncSettings,
    defaultRoomCode: String = "",
    onDismiss: () -> Unit,
    onSave: (PcSyncSettings) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedMode by remember(initialSettings) { mutableStateOf(initialSettings.mode) }
    var relayRoomCode by remember(initialSettings, defaultRoomCode) {
        mutableStateOf(
            initialSettings.relayRoomCode.ifBlank {
                defaultRoomCode.ifBlank { PcNetworkSyncManager.ensureRelayRoomCode(context) }
            }
        )
    }
    var customRemoteUrl by remember(initialSettings) { mutableStateOf(initialSettings.customRemoteUrl) }
    var cloudRelayUrl by remember(initialSettings) { mutableStateOf(initialSettings.cloudRelayUrl) }
    var useCloudRelay by remember(initialSettings) { mutableStateOf(initialSettings.useCloudRelay) }
    var autoStartPublicTunnel by remember(initialSettings) { mutableStateOf(initialSettings.autoStartPublicTunnel) }
    var autoSwitchOnCellular by remember(initialSettings) { mutableStateOf(initialSettings.autoSwitchToRemoteOnCellular) }
    var probeFeedback by remember { mutableStateOf<String?>(null) }
    var probing by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("PC সিঙ্ক ও রিমোট অ্যাক্সেস সেটিংস", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "নিজস্ব ওয়েবসাইট হোস্টিং ছাড়াই ফোন ডাটা ও বাসার PC Wi-Fi-র মধ্যে সংযোগ করতে পাবলিক টানেল ও ক্লাউড-রিলে ব্যবহার করুন:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Mode selector row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UtilityBarChip(
                        label = "লোকাল Wi-Fi",
                        icon = Icons.Rounded.Wifi,
                        selected = selectedMode == PcSyncMode.LOCAL_WIFI,
                        testTag = "pc_settings_mode_local",
                        onClick = { selectedMode = PcSyncMode.LOCAL_WIFI }
                    )
                    UtilityBarChip(
                        label = "রিমোট / Any Network",
                        icon = Icons.Rounded.Public,
                        selected = selectedMode == PcSyncMode.REMOTE_ACCESS,
                        testTag = "pc_settings_mode_remote",
                        onClick = { selectedMode = PcSyncMode.REMOTE_ACCESS }
                    )
                }

                // Cloud Relay Room Code
                OutlinedTextField(
                    value = relayRoomCode,
                    onValueChange = { relayRoomCode = PcNetworkSyncManager.sanitizeRoomCode(it) },
                    label = { Text("ক্লাউড-রিলে রুম কোড (যেকোনো নেটওয়ার্ক)") },
                    placeholder = { Text("bhumi-seba-xxxxxx") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pc_settings_room_code_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val chars = "abcdefghjkmnpqrstuvwxyz23456789"
                            val suffix = (1..6).map { chars.random() }.joinToString("")
                            relayRoomCode = "bhumi-seba-$suffix"
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pc_settings_regenerate_room_button")
                    ) {
                        Text("নতুন কোড তৈরি", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            if (probing) return@OutlinedButton
                            probing = true
                            probeFeedback = "সংযোগ যাচাই হচ্ছে..."
                            scope.launch {
                                val target = if (useCloudRelay) cloudRelayUrl else customRemoteUrl
                                val res = PcNetworkSyncManager.probeRemoteEndpoint(target)
                                probeFeedback = res.message
                                probing = false
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("pc_settings_probe_button")
                    ) {
                        Text(if (probing) "যাচাই..." else "সংযোগ পরীক্ষা")
                    }
                }

                if (!probeFeedback.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = probeFeedback.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "রিমোট মোডে অটো পাবলিক HTTPS URL",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "নিজস্ব ওয়েবসাইট ছাড়াই যেকোনো নেটওয়ার্কে লাইভ লিংক দেবে",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoStartPublicTunnel,
                        onCheckedChange = { autoStartPublicTunnel = it },
                        modifier = Modifier.testTag("pc_settings_auto_tunnel_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "পাবলিক ক্লাউড-রিলে (ntfy.sh) চালু রাখুন",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "মোবাইল ডাটা থেকে PC Wi-Fi-তে লাইভ খতিয়ান সিঙ্কের জন্য",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = useCloudRelay,
                        onCheckedChange = { useCloudRelay = it },
                        modifier = Modifier.testTag("pc_settings_cloud_relay_switch")
                    )
                }

                if (useCloudRelay) {
                    OutlinedTextField(
                        value = cloudRelayUrl,
                        onValueChange = { cloudRelayUrl = it },
                        label = { Text("ক্লাউড-রিলে সার্ভার URL") },
                        placeholder = { Text(DEFAULT_CLOUD_RELAY_URL) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pc_settings_relay_url_input")
                    )
                }

                OutlinedTextField(
                    value = customRemoteUrl,
                    onValueChange = { customRemoteUrl = it },
                    label = { Text("ঐচ্ছিক: নিজস্ব ওয়েবসাইট URL (যদি হোস্ট করেন)") },
                    placeholder = { Text(DEFAULT_REMOTE_WEBSITE_URL) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pc_settings_remote_url_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ডাটা নেটওয়ার্কে অটো রিমোট সুইচ",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "ফোন মোবাইল ডাটায় থাকলে স্বয়ংক্রিয় রিমোট মোড হবে",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoSwitchOnCellular,
                        onCheckedChange = { autoSwitchOnCellular = it },
                        modifier = Modifier.testTag("pc_settings_auto_remote_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalizedCustom = if (customRemoteUrl.isBlank()) {
                        ""
                    } else {
                        PcNetworkSyncManager.normalizeEndpointUrl(customRemoteUrl, "")
                    }
                    val normalizedRelay = PcNetworkSyncManager.normalizeEndpointUrl(
                        cloudRelayUrl,
                        DEFAULT_CLOUD_RELAY_URL
                    )
                    val finalRoom = PcNetworkSyncManager.ensureRelayRoomCode(context, relayRoomCode)
                    onSave(
                        PcSyncSettings(
                            mode = selectedMode,
                            customRemoteUrl = normalizedCustom,
                            cloudRelayUrl = normalizedRelay,
                            relayRoomCode = finalRoom,
                            useCloudRelay = useCloudRelay,
                            autoStartPublicTunnel = autoStartPublicTunnel,
                            autoSwitchToRemoteOnCellular = autoSwitchOnCellular
                        )
                    )
                },
                modifier = Modifier.testTag("pc_settings_save_button")
            ) {
                Text("সংরক্ষণ করুন")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("pc_settings_cancel_button")
            ) {
                Text("বাতিল")
            }
        }
    )
}

@Composable
fun UtilityBarChip(
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val palette = LocalNeuPalette.current
    Row(
        modifier = Modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) Color(0xFF0F6B54)
                else palette.surface.copy(alpha = 0.92f)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
