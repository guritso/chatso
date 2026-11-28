package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import com.example.R
import com.example.data.DiscoveredPeer
import com.example.data.IrohRelayMode
import com.example.data.IrohRelayState
import com.example.data.IrohRelayStatus
import com.example.data.LocalIdentity
import com.example.data.NetworkEndpointInfo
import com.example.network.IrohRelayUrlUtils
import com.example.network.QrCodeHelper
import com.example.ui.components.ChatsoAvatar
import com.example.ui.theme.AppIconManager
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.WarningAmber
import java.io.File

private data class InviteRouteOption(
    val badge: String,
    val ipAddress: String,
    val isIrohOnly: Boolean
)

@Composable
fun ConnectScreen(
    identity: LocalIdentity,
    endpoints: List<NetworkEndpointInfo>,
    boundPort: Int,
    discoveredPeers: List<DiscoveredPeer>,
    isScanning: Boolean,
    isConnecting: Boolean,
    irohStatus: IrohRelayStatus = IrohRelayStatus(),
    onConnectManualIp: (ip: String, port: String) -> Unit,
    onConnectIroh: (input: String, relayUrl: String) -> Unit = { _, _ -> },
    onConnectSmart: (raw: String, relayUrl: String) -> Unit = { raw, relay ->
        val trimmed = raw.trim()
        if (trimmed.contains(':') &&
            !trimmed.contains("://") &&
            !trimmed.contains('@') &&
            trimmed.substringBefore(':').any { it.isDigit() }
        ) {
            onConnectManualIp(trimmed.substringBefore(':'), trimmed.substringAfter(':'))
        } else {
            onConnectIroh(trimmed, relay)
        }
    },
    onConnectDiscoveredPeer: (DiscoveredPeer) -> Unit,
    onConnectQrRaw: (String) -> Unit,
    onDecodeQrFromImage: (Uri) -> Unit,
    onScanNetwork: () -> Unit,
    onRotateQrToken: () -> Unit,
    onToggleDiscoverable: (Boolean) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = rememberClipboard()
    val copiedMsg = stringResource(R.string.msg_copied)
    val emptyClipboardMsg = stringResource(R.string.msg_clipboard_empty)
    val cameraUnavailableMsg = stringResource(R.string.msg_camera_unavailable)

    var smartInput by rememberSaveable { mutableStateOf("") }
    var relayUrlInput by rememberSaveable { mutableStateOf("") }
    var showFullscreenQr by rememberSaveable { mutableStateOf(false) }
    var selectedRouteIndex by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        if (discoveredPeers.isEmpty() && !isScanning) {
            onScanNetwork()
        }
    }

    val trimmedInput = smartInput.trim()
    val looksLikeIrohInput = remember(trimmedInput) {
        trimmedInput.startsWith("iroh://", ignoreCase = true) ||
            trimmedInput.contains('@') ||
            IrohRelayUrlUtils.looksLikeIrohEndpointId(trimmedInput) ||
            (trimmedInput.length >= 20 &&
                !trimmedInput.startsWith("chatso://", ignoreCase = true) &&
                !trimmedInput.contains('.') &&
                !trimmedInput.contains(':'))
    }

    val localIrohId = if (irohStatus.mode != IrohRelayMode.DISABLED) {
        irohStatus.endpointId.ifBlank { identity.irohEndpointId }
    } else {
        ""
    }
    val localIrohRelay = if (irohStatus.mode != IrohRelayMode.DISABLED) {
        irohStatus.activeRelayUrl.ifBlank { irohStatus.configuredRelayUrl }
    } else {
        ""
    }

    val irohChipLabel = stringResource(R.string.iroh_qr_chip)
    val routeOptions = remember(endpoints, localIrohId, irohChipLabel) {
        buildList {
            endpoints.forEach { ep ->
                add(
                    InviteRouteOption(
                        badge = ep.kind.badge,
                        ipAddress = ep.ipAddress,
                        isIrohOnly = false
                    )
                )
            }
            if (localIrohId.isNotBlank()) {
                add(
                    InviteRouteOption(
                        badge = irohChipLabel,
                        ipAddress = "",
                        isIrohOnly = true
                    )
                )
            }
            if (isEmpty()) {
                add(
                    InviteRouteOption(
                        badge = "Localhost",
                        ipAddress = "127.0.0.1",
                        isIrohOnly = false
                    )
                )
            }
        }
    }
    val safeRouteIndex = selectedRouteIndex.coerceIn(0, (routeOptions.size - 1).coerceAtLeast(0))
    val activeRoute = routeOptions[safeRouteIndex]
    val activeIp = activeRoute.ipAddress

    val inviteUri = remember(
        activeIp,
        boundPort,
        identity.publicKeyBase64,
        identity.username,
        identity.qrInviteToken,
        identity.instanceId,
        localIrohId,
        localIrohRelay
    ) {
        QrCodeHelper.buildInviteUri(
            ip = activeIp,
            port = if (activeIp.isNotBlank()) boundPort else 0,
            publicKeyBase64 = identity.publicKeyBase64,
            username = identity.username,
            inviteToken = identity.qrInviteToken,
            instanceId = identity.instanceId,
            irohNodeId = localIrohId,
            irohRelayUrl = localIrohRelay
        )
    }

    val qrBitmap = remember(inviteUri) {
        QrCodeHelper.generateQrBitmap(inviteUri, 640)
    }
    val blurredPreviewBitmap = remember(qrBitmap) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            qrBitmap
        } else {
            qrBitmap?.let(QrCodeHelper::softBlurBitmap)
        }
    }

    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCaptureFile by remember { mutableStateOf<File?>(null) }

    val systemCameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCaptureUri
        if (success && capturedUri != null) {
            pendingCaptureUri = null
            pendingCaptureFile = null
            onDecodeQrFromImage(capturedUri)
        } else {
            runCatching { pendingCaptureFile?.delete() }
            pendingCaptureUri = null
            pendingCaptureFile = null
        }
    }

    fun launchSystemCameraCapture() {
        val camDir = File(context.cacheDir, "cam_photos").apply { if (!exists()) mkdirs() }
        val outFile = File(camDir, "qr_capture_${System.currentTimeMillis()}.jpg")
        val uri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()
        if (uri == null) {
            onNotify(cameraUnavailableMsg)
            return
        }
        pendingCaptureFile = outFile
        pendingCaptureUri = uri
        AppIconManager.suppressNextFlush()
        runCatching {
            systemCameraCaptureLauncher.launch(uri)
        }.onFailure {
            runCatching { outFile.delete() }
            pendingCaptureFile = null
            pendingCaptureUri = null
            onNotify(cameraUnavailableMsg)
        }
    }

    val qrGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onDecodeQrFromImage(uri)
        }
    }

    val (irohBadgeLabel, irohBadgeColor) = when (irohStatus.state) {
        IrohRelayState.ONLINE -> stringResource(R.string.iroh_status_online) to OnlineEmerald
        IrohRelayState.STARTING -> stringResource(R.string.iroh_status_starting) to WarningAmber
        IrohRelayState.ERROR -> stringResource(R.string.iroh_status_error) to MaterialTheme.colorScheme.error
        IrohRelayState.DISABLED -> stringResource(R.string.iroh_status_disabled) to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = stringResource(R.string.connect_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Section 1: Add contact
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.connect_add_contact),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (irohStatus.mode != IrohRelayMode.DISABLED || looksLikeIrohInput) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = irohBadgeColor.copy(alpha = 0.14f),
                    modifier = Modifier.testTag("connect_iroh_status_badge")
                ) {
                    Text(
                        text = "Iroh · $irohBadgeLabel",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = irohBadgeColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = smartInput,
            onValueChange = { smartInput = it.trim() },
            placeholder = {
                Text(
                    text = stringResource(R.string.connect_smart_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            trailingIcon = {
                IconButton(
                    onClick = {
                        val clipText = clipboard.primaryClip
                            ?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)
                            ?.coerceToText(context)
                            ?.toString()
                            ?.trim()
                            .orEmpty()
                        if (clipText.isBlank()) {
                            onNotify(emptyClipboardMsg)
                        } else {
                            smartInput = clipText
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("connect_smart_paste_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentPaste,
                        contentDescription = stringResource(R.string.paste_btn),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("connect_smart_input")
        )

        AnimatedVisibility(visible = looksLikeIrohInput || relayUrlInput.isNotBlank()) {
            Column {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = relayUrlInput,
                    onValueChange = { relayUrlInput = it.trim() },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.iroh_relay_optional_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    label = { Text(stringResource(R.string.iroh_relay_optional_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("connect_iroh_relay_input")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val canConnect = !isConnecting && trimmedInput.isNotEmpty()
            Button(
                onClick = { onConnectSmart(trimmedInput, relayUrlInput.trim()) },
                enabled = canConnect,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                border = if (!canConnect) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("connect_smart_button")
            ) {
                if (isConnecting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.connecting_btn),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                } else {
                    Text(
                        text = stringResource(R.string.connect_btn),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            OutlinedButton(
                onClick = { launchSystemCameraCapture() },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("connect_scan_qr_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.QrCodeScanner,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.connect_scan_qr_btn),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }

            OutlinedButton(
                onClick = {
                    AppIconManager.suppressNextFlush()
                    qrGalleryPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("connect_qr_gallery_quick_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.ImageSearch,
                    contentDescription = stringResource(R.string.pick_qr_image_btn),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Section 2: Your invite card matching PDF Page 10
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.connect_your_invite),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            TextButton(
                onClick = onRotateQrToken,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.testTag("connect_renew_qr_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.renew_btn),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (qrBitmap != null) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .clickable { showFullscreenQr = true }
                                .testTag("connect_qr_open_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = (blurredPreviewBitmap ?: qrBitmap).asImageBitmap(),
                                contentDescription = stringResource(R.string.connect_qr_tab),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(7.dp)
                                    .let { mod ->
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            mod.blur(6.dp)
                                        } else {
                                            mod
                                        }
                                    }
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF171A21).copy(alpha = 0.28f))
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF171A21).copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                shadowElevation = 4.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.OpenInFull,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.open_qr_btn),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = activeRoute.badge,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (activeIp.isNotBlank()) {
                                "$activeIp:$boundPort"
                            } else if (localIrohId.isNotBlank()) {
                                IrohRelayUrlUtils.shortEndpointId(localIrohId)
                            } else {
                                "—"
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (routeOptions.size > 1) {
                            OutlinedButton(
                                onClick = {
                                    selectedRouteIndex = (safeRouteIndex + 1) % routeOptions.size
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                                    .testTag("connect_switch_network_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.connect_switch_network),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                clipboard.copyText("Chatso", inviteUri)
                                onNotify(copiedMsg)
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .testTag("connect_copy_invite_button")
                        ) {
                            Text(
                                text = stringResource(R.string.connect_copy_invite),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                if (localIrohId.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                val copyPayload = if (irohStatus.mode == IrohRelayMode.PRIVATE && localIrohRelay.isNotBlank()) {
                                    "$localIrohId@$localIrohRelay"
                                } else {
                                    localIrohId
                                }
                                clipboard.copyText("Chatso Iroh ID", copyPayload)
                                onNotify(copiedMsg)
                            }
                            .padding(vertical = 2.dp)
                            .testTag("connect_iroh_local_id"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.iroh_your_id_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = localIrohId,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = stringResource(R.string.copy_btn),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Section 3: On network (mDNS + LAN sweep)
        Text(
            text = stringResource(R.string.connect_on_network),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (discoveredPeers.isEmpty()) {
            Text(
                text = stringResource(R.string.connect_no_visible_peers),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp)
            )
        } else {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    discoveredPeers.forEachIndexed { index, peer ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChatsoAvatar(name = peer.username, avatarModel = null, size = 40.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = peer.username,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${peer.ipAddress}:${peer.port} · ${peer.source}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { onConnectDiscoveredPeer(peer) },
                                enabled = !isConnecting,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.connect_btn),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        if (index < discoveredPeers.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        OutlinedButton(
            onClick = onScanNetwork,
            enabled = !isScanning,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("connect_scan_network_button")
        ) {
            if (isScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.scanning_network),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            } else {
                Text(
                    text = stringResource(R.string.connect_scan_again_btn),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showFullscreenQr && qrBitmap != null) {
        FullscreenQrDialog(
            username = identity.username,
            routeBadge = activeRoute.badge,
            routeAddress = when {
                activeIp.isNotBlank() -> "$activeIp:$boundPort"
                localIrohId.isNotBlank() -> IrohRelayUrlUtils.shortEndpointId(localIrohId)
                else -> "—"
            },
            qrBitmap = qrBitmap,
            canSwitchNetwork = routeOptions.size > 1,
            onSwitchNetwork = {
                selectedRouteIndex = (safeRouteIndex + 1) % routeOptions.size
            },
            onCopyInvite = {
                clipboard.copyText("Chatso", inviteUri)
                onNotify(copiedMsg)
            },
            onDismiss = { showFullscreenQr = false }
        )
    }
}

@Composable
private fun FullscreenQrDialog(
    username: String,
    routeBadge: String,
    routeAddress: String,
    qrBitmap: android.graphics.Bitmap,
    canSwitchNetwork: Boolean,
    onSwitchNetwork: () -> Unit,
    onCopyInvite: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    DisposableEffect(context) {
        val activity = context.findActivity()
        val window = activity?.window
        val previousBrightness = window?.attributes?.screenBrightness ?: -1f
        if (window != null) {
            val lp = window.attributes
            lp.screenBrightness = 0.92f
            window.attributes = lp
        }
        onDispose {
            if (window != null) {
                val lp = window.attributes
                lp.screenBrightness = previousBrightness
                window.attributes = lp
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
        DisposableEffect(dialogWindow) {
            dialogWindow?.let { window ->
                WindowCompat.setDecorFitsSystemWindows(window, false)
                window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            }
            onDispose {}
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E1117).copy(alpha = 0.94f))
                .systemBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
            val qrCardSize = minOf(
                (maxWidth - 48.dp).coerceAtLeast(180.dp),
                (maxHeight - 240.dp).coerceAtLeast(180.dp),
                320.dp
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .widthIn(max = 400.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, top = 56.dp, bottom = 20.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { }
                    }
            ) {
                if (username.isNotBlank()) {
                    Text(
                        text = username,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = "$routeBadge · $routeAddress",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(18.dp))

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    shadowElevation = 14.dp,
                    modifier = Modifier.size(qrCardSize)
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.connect_qr_fullscreen_cd),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp)
                            .testTag("connect_qr_fullscreen_image")
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (canSwitchNetwork) {
                        OutlinedButton(
                            onClick = onSwitchNetwork,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.connect_switch_network),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Button(
                        onClick = onCopyInvite,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.connect_copy_invite),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .minimumInteractiveComponentSize()
                    .background(Color.White.copy(alpha = 0.10f), CircleShape)
                    .testTag("connect_qr_fullscreen_close")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.close_btn),
                    tint = Color.White
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
