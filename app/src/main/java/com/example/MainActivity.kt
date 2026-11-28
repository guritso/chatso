package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.LocaleHelper
import com.example.data.PeerPresence
import com.example.data.ThemeMode
import com.example.data.ThemePalette
import com.example.network.ChatsoConnectionService
import com.example.network.ChatsoNotificationHelper
import com.example.network.ChatsoSharingShortcuts
import com.example.network.DeepLinkParser
import com.example.network.NetworkUtils
import com.example.network.RawShareRequest
import com.example.network.ShareIntentParser
import com.example.ui.ChatsoViewModel
import com.example.ui.HomeTab
import com.example.ui.UpdateUiState
import com.example.ui.components.ImportStickerPackDialog
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.DevModeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShareTargetSheet
import com.example.ui.theme.AppIconManager
import com.example.ui.theme.ChatsoTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val pendingNotificationPeerId = MutableStateFlow<String?>(null)
    private val pendingShareRequest = MutableStateFlow<RawShareRequest?>(null)
    private val pendingDeepLinkUri = MutableStateFlow<String?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingNotificationPeerId.value =
            intent?.getStringExtra(ChatsoNotificationHelper.EXTRA_PEER_ID)
        ShareIntentParser.parse(intent)?.let { req ->
            pendingShareRequest.value = req
            ShareIntentParser.markConsumed(intent)
        }
        DeepLinkParser.parseChatsoUri(intent)?.let { uri ->
            pendingDeepLinkUri.value = uri
            DeepLinkParser.markConsumed(intent)
        }
        setContent {
            val peerIdToOpen by pendingNotificationPeerId.collectAsStateWithLifecycle()
            val shareRequest by pendingShareRequest.collectAsStateWithLifecycle()
            val deepLinkUri by pendingDeepLinkUri.collectAsStateWithLifecycle()
            ChatsoRootApp(
                notificationPeerId = peerIdToOpen,
                onConsumedNotificationPeer = { pendingNotificationPeerId.value = null },
                shareRequest = shareRequest,
                onConsumedShareRequest = { pendingShareRequest.value = null },
                deepLinkUri = deepLinkUri,
                onConsumedDeepLink = { pendingDeepLinkUri.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val peerId = intent.getStringExtra(ChatsoNotificationHelper.EXTRA_PEER_ID)
        if (!peerId.isNullOrBlank()) {
            pendingNotificationPeerId.value = peerId
        }
        ShareIntentParser.parse(intent)?.let { req ->
            pendingShareRequest.value = req
            ShareIntentParser.markConsumed(intent)
        }
        DeepLinkParser.parseChatsoUri(intent)?.let { uri ->
            pendingDeepLinkUri.value = uri
            DeepLinkParser.markConsumed(intent)
        }
    }

    override fun onStart() {
        super.onStart()
        AppIconManager.clearTemporarySuppression()
        ChatsoSharingShortcuts.resyncLastKnownShortcuts(this)
        (application as? ChatsoApplication)?.container?.let { container ->
            container.isAppInForeground = true
            container.repository.onAppForegroundChanged(true)
        }
    }

    override fun onStop() {
        (application as? ChatsoApplication)?.container?.let { container ->
            container.isAppInForeground = false
            container.repository.onAppForegroundChanged(false)
        }
        if (!isChangingConfigurations) {
            AppIconManager.flushPendingIconIfNeeded(this)
        }
        super.onStop()
    }
}

@Composable
fun ChatsoRootApp(
    viewModel: ChatsoViewModel = viewModel(),
    notificationPeerId: String? = null,
    onConsumedNotificationPeer: () -> Unit = {},
    shareRequest: RawShareRequest? = null,
    onConsumedShareRequest: () -> Unit = {},
    deepLinkUri: String? = null,
    onConsumedDeepLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val identity by viewModel.identityState.collectAsStateWithLifecycle()
    val pendingShare by viewModel.pendingIncomingShare.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()

    val isDarkTheme = when (identity?.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        else -> systemDark
    }

    var askedNotifPermission by rememberSaveable { mutableStateOf(false) }
    var checkedUpdateOnLaunch by rememberSaveable { mutableStateOf(false) }
    val updateUiState by viewModel.updateUiState.collectAsStateWithLifecycle()
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(shareRequest) {
        val req = shareRequest ?: return@LaunchedEffect
        viewModel.handleIncomingShareRequest(req)
        onConsumedShareRequest()
    }

    LaunchedEffect(identity?.isInitialized, identity?.backgroundConnectionEnabled) {
        val id = identity ?: return@LaunchedEffect
        ChatsoConnectionService.syncServiceState(
            context = context,
            shouldRun = id.isInitialized && id.backgroundConnectionEnabled
        )
        if (id.isInitialized && !checkedUpdateOnLaunch) {
            checkedUpdateOnLaunch = true
            viewModel.checkForUpdates(manual = false)
        }
        if (id.isInitialized && id.backgroundConnectionEnabled &&
            !askedNotifPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            askedNotifPermission = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(notificationPeerId, identity?.isInitialized) {
        if (!notificationPeerId.isNullOrBlank() && identity?.isInitialized == true) {
            viewModel.selectTab(HomeTab.CHATS)
            viewModel.openConversation(notificationPeerId)
            onConsumedNotificationPeer()
        }
    }

    LaunchedEffect(deepLinkUri, identity?.isInitialized) {
        val uri = deepLinkUri ?: return@LaunchedEffect
        if (identity?.isInitialized == true) {
            viewModel.dismissPendingShare()
            viewModel.closeConversation()
            viewModel.selectTab(HomeTab.CONNECT)
            viewModel.connectFromQrString(uri)
            onConsumedDeepLink()
        }
    }

    val activePalette = identity?.themePalette ?: ThemePalette.PURPLE
    val themeAdvanced = identity?.themeAdvanced ?: false

    LaunchedEffect(identity != null, activePalette, themeAdvanced) {
        if (identity != null) {
            AppIconManager.scheduleIconSync(activePalette, themeAdvanced)
        }
    }

    ChatsoTheme(
        darkTheme = isDarkTheme,
        palette = activePalette,
        advanced = themeAdvanced
    ) {
        val snackbarHostState = remember { SnackbarHostState() }
        val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()

        LaunchedEffect(snackbarMsg) {
            val msg = snackbarMsg ?: return@LaunchedEffect
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }

        val currentIdentity = identity
        if (currentIdentity == null) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else if (!currentIdentity.isInitialized) {
            val onboardingPendingText = stringResource(R.string.share_onboarding_pending)
            val deepLinkPendingText = stringResource(R.string.deep_link_onboarding_pending)
            LaunchedEffect(pendingShare?.id) {
                if (pendingShare != null) {
                    viewModel.postMessage(onboardingPendingText)
                }
            }
            LaunchedEffect(deepLinkUri) {
                if (!deepLinkUri.isNullOrBlank()) {
                    viewModel.postMessage(deepLinkPendingText)
                }
            }
            val isCreatingIdentity by viewModel.isCreatingIdentity.collectAsStateWithLifecycle()
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background
            ) { _ ->
                OnboardingScreen(
                    isCreating = isCreatingIdentity,
                    onCreateIdentity = { name, avatarUri, isDiscoverable ->
                        viewModel.completeOnboarding(name, avatarUri, isDiscoverable)
                    }
                )
            }
        } else {
            ChatsoAuthenticatedShell(
                viewModel = viewModel,
                snackbarHostState = snackbarHostState
            )

            // Ask user once to disable battery optimization for reliable background P2P messaging
            val needsBatteryExemption = remember(currentIdentity.batteryPromptDismissed) {
                !currentIdentity.batteryPromptDismissed &&
                    !NetworkUtils.isIgnoringBatteryOptimizations(context)
            }
            if (needsBatteryExemption) {
                AlertDialog(
                    onDismissRequest = { viewModel.dismissBatteryPrompt() },
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.BatteryChargingFull,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    title = { Text(stringResource(R.string.battery_dialog_title)) },
                    text = { Text(stringResource(R.string.battery_dialog_body)) },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.dismissBatteryPrompt()
                                NetworkUtils.openBatteryOptimizationRequest(context)
                            },
                            modifier = Modifier.testTag("battery_dialog_confirm_button")
                        ) {
                            Text(
                                text = stringResource(R.string.battery_dialog_confirm),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { viewModel.dismissBatteryPrompt() },
                            modifier = Modifier.testTag("battery_dialog_later_button")
                        ) {
                            Text(stringResource(R.string.later_btn))
                        }
                    }
                )
            }

            val availableUpdate = (updateUiState as? UpdateUiState.UpdateAvailable)?.info
            if (availableUpdate != null) {
                AlertDialog(
                    onDismissRequest = { viewModel.dismissUpdateDialog() },
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    title = {
                        Text(stringResource(R.string.update_available_title, availableUpdate.latestVersion))
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (availableUpdate.assetName.isNotBlank()) {
                                Text(
                                    text = availableUpdate.assetName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = availableUpdate.releaseNotes.ifBlank { availableUpdate.htmlUrl },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.dismissUpdateDialog()
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(availableUpdate.downloadUrl)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.testTag("update_download_button")
                        ) {
                            Text(
                                text = stringResource(R.string.update_download_btn),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { viewModel.dismissUpdateDialog() }) {
                            Text(stringResource(R.string.later_btn))
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ChatsoAuthenticatedShell(
    viewModel: ChatsoViewModel,
    snackbarHostState: SnackbarHostState
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val identityState by viewModel.identityState.collectAsStateWithLifecycle()
    val identity = identityState ?: return

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val peers by viewModel.peersState.collectAsStateWithLifecycle()
    val connectedPeerIds by viewModel.connectedPeerIds.collectAsStateWithLifecycle()
    val foregroundPeerIds by viewModel.foregroundPeerIds.collectAsStateWithLifecycle()
    val typingPeerIds by viewModel.typingPeers.collectAsStateWithLifecycle()
    val activeTransfers by viewModel.activeTransfers.collectAsStateWithLifecycle()
    val endpoints by viewModel.endpoints.collectAsStateWithLifecycle()
    val boundPort by viewModel.boundPort.collectAsStateWithLifecycle()
    val discoveredPeers by viewModel.discoveredPeers.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanningNetwork.collectAsStateWithLifecycle()
    val isConnecting by viewModel.isConnecting.collectAsStateWithLifecycle()
    val activePeerId by viewModel.activePeerId.collectAsStateWithLifecycle()
    val activePeer by viewModel.activePeer.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val currentMessageLimit by viewModel.currentMessageLimit.collectAsStateWithLifecycle()
    val updateUiState by viewModel.updateUiState.collectAsStateWithLifecycle()
    val voiceRecordingState by viewModel.voiceRecordingState.collectAsStateWithLifecycle()
    val voicePlaybackState by viewModel.voicePlaybackState.collectAsStateWithLifecycle()
    val favoriteStickers by viewModel.favoriteStickers.collectAsStateWithLifecycle()
    val stickerPacks by viewModel.stickerPacks.collectAsStateWithLifecycle()
    val packStickers by viewModel.packStickers.collectAsStateWithLifecycle()
    val unreadDivider by viewModel.unreadDivider.collectAsStateWithLifecycle()
    val serverRunning by viewModel.serverRunning.collectAsStateWithLifecycle()
    val totalMessageCount by viewModel.totalMessageCount.collectAsStateWithLifecycle()
    val devOnlineFakePeers by viewModel.devOnlineFakePeers.collectAsStateWithLifecycle()
    val devAutoReplyEnabled by viewModel.devAutoReplyEnabled.collectAsStateWithLifecycle()
    val scheduledFakeDelay by viewModel.scheduledFakeDelayRemainingSec.collectAsStateWithLifecycle()
    val bridgeTelemetry by viewModel.bridgeTelemetry.collectAsStateWithLifecycle()
    val isRunningBridgeTest by viewModel.isRunningBridgeTest.collectAsStateWithLifecycle()
    val pendingShare by viewModel.pendingIncomingShare.collectAsStateWithLifecycle()
    val pendingPackImport by viewModel.pendingPackImport.collectAsStateWithLifecycle()
    val irohStatus by viewModel.irohStatus.collectAsStateWithLifecycle()

    var showDevTools by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(selectedTab, identity.devModeEnabled) {
        if (selectedTab != HomeTab.SETTINGS || !identity.devModeEnabled) {
            showDevTools = false
        }
    }

    val onChangeLanguage = { lang: com.example.data.AppLanguage ->
        viewModel.setLanguage(lang) {
            activity?.takeIf { !it.isFinishing && !it.isDestroyed }?.recreate()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        BackHandler(enabled = pendingPackImport != null) {
            if (pendingPackImport?.isImporting != true) {
                viewModel.dismissPendingPackImport()
            }
        }
        BackHandler(enabled = pendingPackImport == null && pendingShare != null) {
            if (pendingShare?.isSending != true) {
                viewModel.dismissPendingShare()
            }
        }
        BackHandler(enabled = pendingPackImport == null && pendingShare == null && !isExpanded && activePeerId != null) {
            viewModel.closeConversation()
        }
        BackHandler(enabled = pendingPackImport == null && pendingShare == null && activePeerId == null && selectedTab == HomeTab.SETTINGS && showDevTools) {
            showDevTools = false
        }
        BackHandler(enabled = pendingPackImport == null && pendingShare == null && activePeerId == null && !(selectedTab == HomeTab.SETTINGS && showDevTools) && selectedTab != HomeTab.CHATS) {
            viewModel.selectTab(HomeTab.CHATS)
        }

        if (isExpanded) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NavigationRailItem(
                            selected = selectedTab == HomeTab.CHATS,
                            onClick = { viewModel.selectTab(HomeTab.CHATS) },
                            icon = {
                                Icon(
                                    if (selectedTab == HomeTab.CHATS) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = stringResource(R.string.tab_chats)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.tab_chats),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("nav_tab_chats")
                        )
                        NavigationRailItem(
                            selected = selectedTab == HomeTab.CONNECT,
                            onClick = { viewModel.selectTab(HomeTab.CONNECT) },
                            icon = {
                                Icon(
                                    if (selectedTab == HomeTab.CONNECT) Icons.Filled.Hub else Icons.Outlined.Hub,
                                    contentDescription = stringResource(R.string.tab_connect)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.tab_connect),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("nav_tab_connect")
                        )
                        NavigationRailItem(
                            selected = selectedTab == HomeTab.SETTINGS || selectedTab == HomeTab.PROFILE,
                            onClick = { viewModel.selectTab(HomeTab.SETTINGS) },
                            icon = {
                                Icon(
                                    if (selectedTab == HomeTab.SETTINGS || selectedTab == HomeTab.PROFILE) Icons.Filled.Tune else Icons.Outlined.Tune,
                                    contentDescription = stringResource(R.string.tab_settings)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.tab_settings),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("nav_tab_settings")
                        )
                    }

                    VerticalDivider()

                    if (selectedTab == HomeTab.CHATS) {
                        Box(
                            modifier = Modifier
                                .width(360.dp)
                                .fillMaxHeight()
                        ) {
                            ChatsListScreen(
                                identity = identity,
                                peers = peers,
                                connectedPeerIds = connectedPeerIds,
                                foregroundPeerIds = foregroundPeerIds,
                                typingPeerIds = typingPeerIds,
                                selectedPeerId = activePeerId,
                                endpoints = endpoints,
                                irohStatus = irohStatus,
                                onToggleDiscoverable = viewModel::toggleDiscoverable,
                                onRetryNetwork = viewModel::retryNetworkAndRelay,
                                onOpenPeer = viewModel::openConversation,
                                onGoToConnect = { viewModel.selectTab(HomeTab.CONNECT) },
                                onQuickTestLocalhost = {
                                    viewModel.connectByManualIp("127.0.0.1", boundPort.toString())
                                },
                                onOpenProfile = { viewModel.selectTab(HomeTab.PROFILE) }
                            )
                        }
                        VerticalDivider()
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            val peer = activePeer
                            if (peer != null) {
                                val presence = when {
                                    !connectedPeerIds.contains(peer.peerId) -> PeerPresence.OFFLINE
                                    foregroundPeerIds.contains(peer.peerId) -> PeerPresence.ONLINE
                                    else -> PeerPresence.BACKGROUND
                                }
                                ChatDetailScreen(
                                    identity = identity,
                                    peer = peer,
                                    messages = activeMessages,
                                    currentMessageLimit = currentMessageLimit,
                                    presence = presence,
                                    isPeerTyping = typingPeerIds.contains(peer.peerId),
                                    activeTransfers = activeTransfers,
                                    favoriteStickers = favoriteStickers,
                                    nowClockFlow = viewModel.nowClockMs,
                                    voiceRecordingState = voiceRecordingState,
                                    voicePlaybackState = voicePlaybackState,
                                    unreadDividerAnchorId = unreadDivider?.takeIf { it.peerId == peer.peerId }?.anchorMessageId,
                                    unreadDividerCount = unreadDivider?.takeIf { it.peerId == peer.peerId }?.unreadCount ?: 0,
                                    bridgePeerName = peers.firstOrNull { it.peerId == peer.viaBridgePeerId }?.username
                                        ?: if (peer.viaBridgePeerId == "dev_bridge_sandbox") {
                                            stringResource(R.string.dev_bridge_sandbox_name)
                                        } else {
                                            null
                                        },
                                    showBackButton = false,
                                    onBack = viewModel::closeConversation,
                                    onAtBottomChanged = viewModel::setActiveChatAtBottom,
                                    onMarkVisibleMessagesRead = viewModel::markVisibleMessagesRead,
                                    onLoadMoreMessages = viewModel::loadMoreMessages,
                                    onSendText = viewModel::sendTextMessage,
                                    onToggleReaction = viewModel::toggleReaction,
                                    onTypingChanged = viewModel::notifyTyping,
                                    onSendPhotoUri = viewModel::sendPhotoUri,
                                    onSendVideoUri = viewModel::sendVideoUri,
                                    onSendDocumentUri = viewModel::sendDocumentUri,
                                    onSendStickerStream = viewModel::sendStickerStream,
                                    onCheckStickerFavorited = viewModel::isMessageStickerFavorited,
                                    onToggleFavoriteSticker = viewModel::toggleFavoriteSticker,
                                    onRemoveFavoriteSticker = viewModel::removeFavoriteSticker,
                                    onSendFavoriteSticker = viewModel::sendFavoriteSticker,
                                    onStartVoiceRecording = viewModel::startVoiceRecording,
                                    onCancelVoiceRecording = viewModel::cancelVoiceRecording,
                                    onSendVoiceRecording = viewModel::finishAndSendVoiceRecording,
                                    onToggleVoicePlayback = viewModel::toggleVoicePlayback,
                                    onOpenAttachment = viewModel::openAttachmentExternally,
                                    onCancelTransfer = viewModel::cancelTransfer,
                                    onRetryDownload = viewModel::retryDownload,
                                    onSetSelfDestruct = viewModel::setSelfDestructSeconds,
                                    onVerifyPeerKey = viewModel::verifyActivePeerKey,
                                    onReconnect = viewModel::reconnectActivePeer,
                                    onDeleteMessage = viewModel::deleteSingleMessage,
                                    onDeleteConversation = viewModel::deleteActiveConversation,
                                    onNotify = viewModel::postMessage,
                                    stickerPacks = stickerPacks,
                                    packStickers = packStickers,
                                    onSendStickerFile = viewModel::sendSavedStickerFile,
                                    onToggleFavoriteStickerFile = viewModel::toggleFavoriteStickerFile,
                                    onRemovePackSticker = viewModel::removePackSticker,
                                    onRenameStickerPack = viewModel::renameStickerPack,
                                    onDeleteStickerPack = viewModel::deleteStickerPack,
                                    onImportStickerPackFromFile = viewModel::requestImportStickerPackFromFile,
                                    onImportStickerPackFromUri = viewModel::requestImportStickerPackFromUri
                                )
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.select_chat_hint),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else if (selectedTab == HomeTab.CONNECT) {
                        Box(modifier = Modifier.weight(1f)) {
                            ConnectScreen(
                                identity = identity,
                                endpoints = endpoints,
                                boundPort = boundPort,
                                discoveredPeers = discoveredPeers,
                                isScanning = isScanning,
                                isConnecting = isConnecting,
                                irohStatus = irohStatus,
                                onConnectSmart = viewModel::connectSmartInput,
                                onConnectManualIp = viewModel::connectByManualIp,
                                onConnectIroh = viewModel::connectByIroh,
                                onConnectDiscoveredPeer = viewModel::connectToDiscoveredPeer,
                                onConnectQrRaw = viewModel::connectFromQrString,
                                onDecodeQrFromImage = viewModel::decodeQrFromGalleryUri,
                                onScanNetwork = viewModel::scanLanAndVpn,
                                onRotateQrToken = viewModel::rotateQrToken,
                                onToggleDiscoverable = viewModel::toggleDiscoverable,
                                onNotify = viewModel::postMessage
                            )
                        }
                    } else if (selectedTab == HomeTab.PROFILE) {
                        Box(modifier = Modifier.weight(1f)) {
                            ProfileScreen(
                                identity = identity,
                                showBackButton = true,
                                onBack = { viewModel.selectTab(HomeTab.SETTINGS) },
                                onSaveProfile = viewModel::updateProfile,
                                onNotify = viewModel::postMessage
                            )
                        }
                    } else {
                        Box(modifier = Modifier.weight(1f)) {
                            if (showDevTools && identity.devModeEnabled) {
                                DevModeScreen(
                                    identity = identity,
                                    peers = peers,
                                    endpoints = endpoints,
                                    boundPort = boundPort,
                                    serverRunning = serverRunning,
                                    totalMessageCount = totalMessageCount,
                                    devOnlineFakePeers = devOnlineFakePeers,
                                    devAutoReplyEnabled = devAutoReplyEnabled,
                                    scheduledDelayRemainingSec = scheduledFakeDelay,
                                    bridgeTelemetry = bridgeTelemetry,
                                    isRunningBridgeTest = isRunningBridgeTest,
                                    onBack = { showDevTools = false },
                                    onCreateFakePeer = viewModel::devCreateFakePeer,
                                    onCreateBridgedFakePeer = viewModel::devCreateBridgedFakePeer,
                                    onSendFakeIncomingText = viewModel::devSendFakeIncomingMessage,
                                    onSendFakeUnreadBurst = viewModel::devSendFakeUnreadBurst,
                                    onSendFakeMedia = viewModel::devSendFakeIncomingMedia,
                                    onSimulateTyping = viewModel::devSimulateTyping,
                                    onSimulateReaction = { peerId -> viewModel.devSimulateReaction(peerId) },
                                    onSimulateReadReceipt = viewModel::devMarkOutgoingMessagesRead,
                                    onTriggerKeyWarning = viewModel::devTriggerKeyChangeWarning,
                                    onTogglePeerSimulatedOnline = viewModel::devSetPeerSimulatedOnline,
                                    onToggleAutoReply = viewModel::devSetAutoReplyEnabled,
                                    onToggleBridgeMode = viewModel::toggleBridgeMode,
                                    onRunLoopbackBridgeTest = viewModel::devRunLoopbackBridgeTest,
                                    onResetBridgeStats = viewModel::devResetBridgeTelemetry,
                                    onOpenPeerChat = { peerId ->
                                        showDevTools = false
                                        viewModel.selectTab(HomeTab.CHATS)
                                        viewModel.openConversation(peerId)
                                    },
                                    onClearFakePeers = viewModel::devClearFakePeers,
                                    onNotify = viewModel::postMessage
                                )
                            } else {
                                SettingsScreen(
                                    identity = identity,
                                    endpoints = endpoints,
                                    boundPort = boundPort,
                                    onToggleDiscoverable = viewModel::toggleDiscoverable,
                                    onToggleBlockUnknown = viewModel::toggleBlockUnknownPeers,
                                    onToggleBackgroundConnection = viewModel::toggleBackgroundConnection,
                                    onUpdateListenPort = viewModel::updateListenPort,
                                    onChangeTheme = viewModel::setThemeMode,
                                    onChangePalette = viewModel::setThemePalette,
                                    onToggleThemeAdvanced = viewModel::setThemeAdvanced,
                                    onChangeLanguage = onChangeLanguage,
                                    onCheckUpdates = { viewModel.checkForUpdates(manual = true) },
                                    isCheckingUpdates = updateUiState is UpdateUiState.Checking,
                                    onToggleDevMode = viewModel::setDevModeEnabled,
                                    onOpenDevTools = { showDevTools = true },
                                    onToggleBridgeMode = viewModel::toggleBridgeMode,
                                    irohStatus = irohStatus,
                                    onChangeIrohMode = viewModel::setIrohRelayMode,
                                    onSelectIrohPublicServer = viewModel::setIrohPublicRelayUrl,
                                    onSaveIrohPrivateRelay = viewModel::setIrohPrivateRelayUrl,
                                    onReconnectIroh = viewModel::reconnectIrohRelay,
                                    onSaveProfile = viewModel::updateProfile,
                                    onNotify = viewModel::postMessage
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val currentOpenPeer = activePeer
            if (activePeerId != null && currentOpenPeer != null) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        val presence = when {
                            !connectedPeerIds.contains(currentOpenPeer.peerId) -> PeerPresence.OFFLINE
                            foregroundPeerIds.contains(currentOpenPeer.peerId) -> PeerPresence.ONLINE
                            else -> PeerPresence.BACKGROUND
                        }
                        ChatDetailScreen(
                            identity = identity,
                            peer = currentOpenPeer,
                            messages = activeMessages,
                            currentMessageLimit = currentMessageLimit,
                            presence = presence,
                            isPeerTyping = typingPeerIds.contains(currentOpenPeer.peerId),
                            activeTransfers = activeTransfers,
                            favoriteStickers = favoriteStickers,
                            nowClockFlow = viewModel.nowClockMs,
                            voiceRecordingState = voiceRecordingState,
                            voicePlaybackState = voicePlaybackState,
                            unreadDividerAnchorId = unreadDivider?.takeIf { it.peerId == currentOpenPeer.peerId }?.anchorMessageId,
                            unreadDividerCount = unreadDivider?.takeIf { it.peerId == currentOpenPeer.peerId }?.unreadCount ?: 0,
                            bridgePeerName = peers.firstOrNull { it.peerId == currentOpenPeer.viaBridgePeerId }?.username
                                ?: if (currentOpenPeer.viaBridgePeerId == "dev_bridge_sandbox") {
                                    stringResource(R.string.dev_bridge_sandbox_name)
                                } else {
                                    null
                                },
                            showBackButton = true,
                            onBack = viewModel::closeConversation,
                            onAtBottomChanged = viewModel::setActiveChatAtBottom,
                            onMarkVisibleMessagesRead = viewModel::markVisibleMessagesRead,
                            onLoadMoreMessages = viewModel::loadMoreMessages,
                            onSendText = viewModel::sendTextMessage,
                            onToggleReaction = viewModel::toggleReaction,
                            onTypingChanged = viewModel::notifyTyping,
                            onSendPhotoUri = viewModel::sendPhotoUri,
                            onSendVideoUri = viewModel::sendVideoUri,
                            onSendDocumentUri = viewModel::sendDocumentUri,
                            onSendStickerStream = viewModel::sendStickerStream,
                            onCheckStickerFavorited = viewModel::isMessageStickerFavorited,
                            onToggleFavoriteSticker = viewModel::toggleFavoriteSticker,
                            onRemoveFavoriteSticker = viewModel::removeFavoriteSticker,
                            onSendFavoriteSticker = viewModel::sendFavoriteSticker,
                            onStartVoiceRecording = viewModel::startVoiceRecording,
                            onCancelVoiceRecording = viewModel::cancelVoiceRecording,
                            onSendVoiceRecording = viewModel::finishAndSendVoiceRecording,
                            onToggleVoicePlayback = viewModel::toggleVoicePlayback,
                            onOpenAttachment = viewModel::openAttachmentExternally,
                            onCancelTransfer = viewModel::cancelTransfer,
                            onRetryDownload = viewModel::retryDownload,
                            onSetSelfDestruct = viewModel::setSelfDestructSeconds,
                            onVerifyPeerKey = viewModel::verifyActivePeerKey,
                            onReconnect = viewModel::reconnectActivePeer,
                            onDeleteMessage = viewModel::deleteSingleMessage,
                            onDeleteConversation = viewModel::deleteActiveConversation,
                            onNotify = viewModel::postMessage,
                            stickerPacks = stickerPacks,
                            packStickers = packStickers,
                            onSendStickerFile = viewModel::sendSavedStickerFile,
                            onToggleFavoriteStickerFile = viewModel::toggleFavoriteStickerFile,
                            onRemovePackSticker = viewModel::removePackSticker,
                            onRenameStickerPack = viewModel::renameStickerPack,
                            onDeleteStickerPack = viewModel::deleteStickerPack,
                            onImportStickerPackFromFile = viewModel::requestImportStickerPackFromFile,
                            onImportStickerPackFromUri = viewModel::requestImportStickerPackFromUri
                        )
                    }
                }
            } else {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        ChatsoFloatingBottomBar(
                            selectedTab = selectedTab,
                            onSelectTab = viewModel::selectTab
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (selectedTab) {
                            HomeTab.CHATS -> ChatsListScreen(
                                identity = identity,
                                peers = peers,
                                connectedPeerIds = connectedPeerIds,
                                foregroundPeerIds = foregroundPeerIds,
                                typingPeerIds = typingPeerIds,
                                selectedPeerId = activePeerId,
                                endpoints = endpoints,
                                irohStatus = irohStatus,
                                onToggleDiscoverable = viewModel::toggleDiscoverable,
                                onRetryNetwork = viewModel::retryNetworkAndRelay,
                                onOpenPeer = viewModel::openConversation,
                                onGoToConnect = { viewModel.selectTab(HomeTab.CONNECT) },
                                onQuickTestLocalhost = {
                                    viewModel.connectByManualIp("127.0.0.1", boundPort.toString())
                                },
                                onOpenProfile = { viewModel.selectTab(HomeTab.PROFILE) }
                            )
                            HomeTab.CONNECT -> ConnectScreen(
                                identity = identity,
                                endpoints = endpoints,
                                boundPort = boundPort,
                                discoveredPeers = discoveredPeers,
                                isScanning = isScanning,
                                isConnecting = isConnecting,
                                irohStatus = irohStatus,
                                onConnectSmart = viewModel::connectSmartInput,
                                onConnectManualIp = viewModel::connectByManualIp,
                                onConnectIroh = viewModel::connectByIroh,
                                onConnectDiscoveredPeer = viewModel::connectToDiscoveredPeer,
                                onConnectQrRaw = viewModel::connectFromQrString,
                                onDecodeQrFromImage = viewModel::decodeQrFromGalleryUri,
                                onScanNetwork = viewModel::scanLanAndVpn,
                                onRotateQrToken = viewModel::rotateQrToken,
                                onToggleDiscoverable = viewModel::toggleDiscoverable,
                                onNotify = viewModel::postMessage
                            )
                            HomeTab.PROFILE -> ProfileScreen(
                                identity = identity,
                                showBackButton = true,
                                onBack = { viewModel.selectTab(HomeTab.CHATS) },
                                onSaveProfile = viewModel::updateProfile,
                                onNotify = viewModel::postMessage
                            )
                            HomeTab.SETTINGS -> {
                                if (showDevTools && identity.devModeEnabled) {
                                    DevModeScreen(
                                        identity = identity,
                                        peers = peers,
                                        endpoints = endpoints,
                                        boundPort = boundPort,
                                        serverRunning = serverRunning,
                                        totalMessageCount = totalMessageCount,
                                        devOnlineFakePeers = devOnlineFakePeers,
                                        devAutoReplyEnabled = devAutoReplyEnabled,
                                        scheduledDelayRemainingSec = scheduledFakeDelay,
                                        bridgeTelemetry = bridgeTelemetry,
                                        isRunningBridgeTest = isRunningBridgeTest,
                                        onBack = { showDevTools = false },
                                        onCreateFakePeer = viewModel::devCreateFakePeer,
                                        onCreateBridgedFakePeer = viewModel::devCreateBridgedFakePeer,
                                        onSendFakeIncomingText = viewModel::devSendFakeIncomingMessage,
                                        onSendFakeUnreadBurst = viewModel::devSendFakeUnreadBurst,
                                        onSendFakeMedia = viewModel::devSendFakeIncomingMedia,
                                        onSimulateTyping = viewModel::devSimulateTyping,
                                        onSimulateReaction = { peerId -> viewModel.devSimulateReaction(peerId) },
                                        onSimulateReadReceipt = viewModel::devMarkOutgoingMessagesRead,
                                        onTriggerKeyWarning = viewModel::devTriggerKeyChangeWarning,
                                        onTogglePeerSimulatedOnline = viewModel::devSetPeerSimulatedOnline,
                                        onToggleAutoReply = viewModel::devSetAutoReplyEnabled,
                                        onToggleBridgeMode = viewModel::toggleBridgeMode,
                                        onRunLoopbackBridgeTest = viewModel::devRunLoopbackBridgeTest,
                                        onResetBridgeStats = viewModel::devResetBridgeTelemetry,
                                        onOpenPeerChat = { peerId ->
                                            showDevTools = false
                                            viewModel.selectTab(HomeTab.CHATS)
                                            viewModel.openConversation(peerId)
                                        },
                                        onClearFakePeers = viewModel::devClearFakePeers,
                                        onNotify = viewModel::postMessage
                                    )
                                } else {
                                    SettingsScreen(
                                        identity = identity,
                                        endpoints = endpoints,
                                        boundPort = boundPort,
                                        onToggleDiscoverable = viewModel::toggleDiscoverable,
                                        onToggleBlockUnknown = viewModel::toggleBlockUnknownPeers,
                                        onToggleBackgroundConnection = viewModel::toggleBackgroundConnection,
                                        onUpdateListenPort = viewModel::updateListenPort,
                                        onChangeTheme = viewModel::setThemeMode,
                                        onChangePalette = viewModel::setThemePalette,
                                        onToggleThemeAdvanced = viewModel::setThemeAdvanced,
                                        onChangeLanguage = onChangeLanguage,
                                        onCheckUpdates = { viewModel.checkForUpdates(manual = true) },
                                        isCheckingUpdates = updateUiState is UpdateUiState.Checking,
                                        onToggleDevMode = viewModel::setDevModeEnabled,
                                        onOpenDevTools = { showDevTools = true },
                                        onToggleBridgeMode = viewModel::toggleBridgeMode,
                                        irohStatus = irohStatus,
                                        onChangeIrohMode = viewModel::setIrohRelayMode,
                                        onSelectIrohPublicServer = viewModel::setIrohPublicRelayUrl,
                                        onSaveIrohPrivateRelay = viewModel::setIrohPrivateRelayUrl,
                                        onReconnectIroh = viewModel::reconnectIrohRelay,
                                        onSaveProfile = viewModel::updateProfile,
                                        onNotify = viewModel::postMessage
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val activeShare = pendingShare
        if (activeShare != null) {
            ShareTargetSheet(
                share = activeShare,
                peers = peers,
                connectedPeerIds = connectedPeerIds,
                foregroundPeerIds = foregroundPeerIds,
                onSend = viewModel::sendPendingShare,
                onImportStickerPack = viewModel::importSharedStickerPack,
                onGoToConnect = {
                    viewModel.dismissPendingShare()
                    viewModel.closeConversation()
                    viewModel.selectTab(HomeTab.CONNECT)
                },
                onDismiss = viewModel::dismissPendingShare
            )
        }

        val activePackImport = pendingPackImport
        if (activePackImport != null) {
            ImportStickerPackDialog(
                state = activePackImport,
                onConfirmImport = viewModel::confirmPendingPackImport,
                onDismiss = viewModel::dismissPendingPackImport
            )
        }
    }
}

@Composable
private fun ChatsoFloatingBottomBar(
    selectedTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit
) {
    val items = listOf(
        Triple(
            HomeTab.CHATS,
            R.string.tab_chats,
            "nav_tab_chats"
        ),
        Triple(
            HomeTab.CONNECT,
            R.string.tab_connect,
            "nav_tab_connect"
        ),
        Triple(
            HomeTab.SETTINGS,
            R.string.tab_settings,
            "nav_tab_settings"
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { (tab, labelRes, tag) ->
                    val isSelected = when (tab) {
                        HomeTab.SETTINGS -> selectedTab == HomeTab.SETTINGS || selectedTab == HomeTab.PROFILE
                        else -> selectedTab == tab
                    }
                    val icon = when (tab) {
                        HomeTab.CHATS -> if (isSelected) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline
                        HomeTab.CONNECT -> if (isSelected) Icons.Filled.Hub else Icons.Outlined.Hub
                        else -> if (isSelected) Icons.Filled.Tune else Icons.Outlined.Tune
                    }
                    val contentColor = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectTab(tab) }
                            .minimumInteractiveComponentSize()
                            .testTag(tag),
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        tonalElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

