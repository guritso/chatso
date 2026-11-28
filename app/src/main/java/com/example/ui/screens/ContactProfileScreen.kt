package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.crypto.CryptoEngine
import com.example.data.LocalIdentity
import com.example.data.PeerEntity
import com.example.data.PeerPresence
import com.example.data.SelfDestructOption
import com.example.ui.components.ChatsoAvatar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.WarningAmber
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ContactProfileScreen(
    peer: PeerEntity,
    presence: PeerPresence,
    selfDestructLabel: String,
    bridgePeerName: String? = null,
    identity: LocalIdentity? = null,
    onBack: () -> Unit,
    onViewAvatar: (String) -> Unit,
    onOpenSafetyNumber: () -> Unit,
    onOpenSelfDestruct: (() -> Unit)? = null,
    onNotify: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val clipboard = rememberClipboard()
    val copiedMsg = stringResource(R.string.msg_copied)
    val avatarFilePath = peer.avatarPath
        ?.takeIf { it.isNotBlank() }
        ?.let { path -> File(path).takeIf { it.exists() }?.absolutePath }

    val safetyCode = remember(identity?.publicKeyBase64, peer.publicKeyBase64, peer.fingerprint) {
        if (identity != null && identity.publicKeyBase64.isNotBlank() && peer.publicKeyBase64.isNotBlank()) {
            CryptoEngine.computeSafetyNumber(identity.publicKeyBase64, peer.publicKeyBase64)
        } else {
            peer.fingerprint
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.navigationBars,
        modifier = Modifier
            .fillMaxSize()
            .testTag("contact_profile_screen"),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.contact_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("contact_profile_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    windowInsets = WindowInsets(0, 0, 0, 0)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            )
                            .clip(CircleShape)
                            .then(
                                if (avatarFilePath != null) {
                                    Modifier
                                        .clickable { onViewAvatar(avatarFilePath) }
                                        .testTag("contact_profile_avatar_button")
                                } else {
                                    Modifier.testTag("contact_profile_avatar_placeholder")
                                }
                            )
                    ) {
                        ChatsoAvatar(
                            name = peer.username,
                            avatarModel = avatarFilePath,
                            size = 64.dp,
                            presence = presence,
                            showPresenceDot = true
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = peer.username,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (peer.isMutuallyVerified) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = stringResource(R.string.contact_verified_short),
                                    tint = OnlineEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        val statusText = when {
                            presence == PeerPresence.ONLINE && peer.irohNodeId.isNotBlank() && peer.lastIp.isBlank() ->
                                stringResource(R.string.contact_status_via_iroh)
                            presence == PeerPresence.ONLINE -> stringResource(R.string.status_online)
                            presence == PeerPresence.BACKGROUND -> stringResource(R.string.status_background)
                            else -> stringResource(R.string.chat_status_offline_short)
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = when (presence) {
                                PeerPresence.ONLINE -> OnlineEmerald
                                PeerPresence.BACKGROUND -> WarningAmber
                                PeerPresence.OFFLINE -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                if (peer.viaBridgePeerId.isNotBlank() || peer.irohNodeId.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (peer.viaBridgePeerId.isNotBlank()) {
                            val bridgeLabel = if (!bridgePeerName.isNullOrBlank()) {
                                "${stringResource(R.string.contact_via_bridge)} ($bridgePeerName)"
                            } else {
                                stringResource(R.string.contact_via_bridge)
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Hub,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = bridgeLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        if (peer.irohNodeId.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.testTag("contact_profile_iroh_badge")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Public,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.iroh_via_relay_badge),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Verification Card matching PDF Page 9
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (peer.isVerified || peer.isMutuallyVerified) {
                                stringResource(R.string.contact_identity_verified)
                            } else {
                                stringResource(R.string.contact_identity_unverified)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.contact_verify_compare_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = safetyCode,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (peer.fingerprint.isNotBlank() && peer.fingerprint != safetyCode) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = peer.fingerprint,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenSafetyNumber,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("contact_profile_safety_row")
                            ) {
                                Text(
                                    text = stringResource(R.string.contact_verify_key_btn),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val valueToCopy = if (peer.fingerprint.isNotBlank()) {
                                        "$safetyCode (${peer.fingerprint})"
                                    } else {
                                        safetyCode
                                    }
                                    clipboard.copyText("Safety Key", valueToCopy)
                                    onNotify(copiedMsg)
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.contact_copy_key_btn),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Hairline-divided info & privacy rows matching PDF Page 9
                val effectiveDestruct = if (peer.selfDestructSeconds > 0) {
                    selfDestructLabel
                } else {
                    SelfDestructOption.OFF.let { stringResource(R.string.timer_off) }
                }
                ContactDetailActionRow(
                    label = stringResource(R.string.self_destruct_title),
                    value = effectiveDestruct,
                    trailingChevron = onOpenSelfDestruct != null,
                    onClick = onOpenSelfDestruct
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

                val endpointText = when {
                    peer.lastIp.isNotBlank() -> "${peer.lastIp}:${peer.lastPort}"
                    peer.viaBridgePeerId.isNotBlank() -> if (!bridgePeerName.isNullOrBlank()) {
                        "${stringResource(R.string.contact_via_bridge)} ($bridgePeerName)"
                    } else {
                        stringResource(R.string.contact_via_bridge)
                    }
                    peer.irohNodeId.isNotBlank() -> stringResource(R.string.contact_via_iroh)
                    else -> "—"
                }
                ContactDetailActionRow(
                    label = stringResource(R.string.contact_network_label),
                    value = endpointText,
                    monospaceValue = true
                )

                if (peer.irohNodeId.isNotBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                    val irohDisplayValue = if (peer.irohRelayUrl.isNotBlank()) {
                        "${peer.irohNodeId}\n${peer.irohRelayUrl}"
                    } else {
                        peer.irohNodeId
                    }
                    val irohCopyValue = if (peer.irohRelayUrl.isNotBlank()) {
                        "${peer.irohNodeId}@${peer.irohRelayUrl}"
                    } else {
                        peer.irohNodeId
                    }
                    ContactDetailActionRow(
                        label = stringResource(R.string.contact_iroh_id_label),
                        value = irohDisplayValue,
                        monospaceValue = true,
                        onCopy = {
                            clipboard.copyText("Iroh Endpoint ID", irohCopyValue)
                            onNotify(copiedMsg)
                        },
                        rowTestTag = "contact_profile_iroh_row"
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

                ContactDetailActionRow(
                    label = stringResource(R.string.peer_id_label),
                    value = peer.peerId,
                    monospaceValue = true,
                    onCopy = {
                        clipboard.copyText("Peer ID", peer.peerId)
                        onNotify(copiedMsg)
                    }
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ContactDetailActionRow(
    label: String,
    value: String,
    monospaceValue: Boolean = false,
    trailingChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
    rowTestTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(if (rowTestTag != null) Modifier.testTag(rowTestTag) else Modifier)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontFamily = if (monospaceValue) JetBrainsMonoFontFamily else null,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onCopy != null) {
            IconButton(
                onClick = onCopy,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = stringResource(R.string.copy_btn),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else if (trailingChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
