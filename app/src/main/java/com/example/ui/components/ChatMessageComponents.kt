package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ActiveTransferInfo
import com.example.data.DeliveryStatus
import com.example.data.MessageEntity
import com.example.data.MessageType
import com.example.data.ReactionCodec
import com.example.data.ReplySenderTags
import com.example.data.StickerPackArchiveHelper
import com.example.data.StickerPackProbe
import com.example.data.TransferPhase
import com.example.media.VoicePlaybackState
import com.example.network.NetworkUtils
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ChatMessageBubbleItem(
    message: MessageEntity,
    peerUsername: String,
    nowClockFlow: StateFlow<Long>,
    voicePlaybackState: VoicePlaybackState,
    activeTransfer: ActiveTransferInfo? = null,
    onToggleVoice: (String, String) -> Unit,
    onOpenImageFullscreen: (path: String, fileName: String?) -> Unit,
    onOpenVideoFullscreen: (path: String, fileName: String?) -> Unit,
    onOpenAttachment: (String, String?) -> Unit,
    onImportStickerPack: (localPath: String, fileName: String?) -> Unit = { _, _ -> },
    onCancelTransfer: (messageId: String) -> Unit = {},
    onRetryDownload: (messageId: String) -> Unit = {},
    onSwipeReply: (MessageEntity) -> Unit,
    onLongPressMessage: (MessageEntity) -> Unit,
    onReactionChipClick: (messageId: String, emoji: String) -> Unit,
    onQuoteClick: (replyToMessageId: String) -> Unit
) {
    val isOutgoing = message.isOutgoing
    val isSticker = message.type == MessageType.STICKER.name
    val isTransferActive = message.type != MessageType.TEXT.name &&
        message.status == DeliveryStatus.SENDING.name &&
        (activeTransfer != null || message.transferProgress in 1..99)
    val isIncomingCancelled = !isOutgoing &&
        message.type != MessageType.TEXT.name &&
        message.status == DeliveryStatus.CANCELLED.name

    val bubbleColor = if (isOutgoing) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (isOutgoing) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val bubbleShape = remember(isOutgoing) {
        RoundedCornerShape(
            topStart = 16.dp,
            topEnd = 16.dp,
            bottomStart = if (isOutgoing) 16.dp else 4.dp,
            bottomEnd = if (isOutgoing) 4.dp else 16.dp
        )
    }
    val formattedTimestamp = remember(message.createdAt) {
        NetworkUtils.formatTimestamp(message.createdAt)
    }
    val hasLocalMediaFile = remember(message.type, message.mediaLocalPath, message.status) {
        (message.type == MessageType.IMAGE.name ||
            message.type == MessageType.VIDEO.name ||
            message.type == MessageType.STICKER.name) &&
            message.status != DeliveryStatus.CANCELLED.name &&
            !message.mediaLocalPath.isNullOrBlank() &&
            File(message.mediaLocalPath).exists()
    }
    val isMediaCompleted = hasLocalMediaFile && message.transferProgress >= 100
    val isVisualMediaBubble = !isIncomingCancelled && (
        (message.type == MessageType.IMAGE.name || message.type == MessageType.VIDEO.name) &&
            (isMediaCompleted || isOutgoing && hasLocalMediaFile || isTransferActive) ||
            (isSticker && isMediaCompleted)
        )
    val effectiveBubbleColor = if (isSticker && isMediaCompleted) Color.Transparent else bubbleColor
    val effectiveSurfaceShape = if (isSticker && isMediaCompleted) RoundedCornerShape(12.dp) else bubbleShape

    val density = LocalDensity.current
    val maxSwipePx = remember(density) { with(density) { 64.dp.toPx() } }
    val triggerSwipePx = remember(density) { with(density) { 42.dp.toPx() } }
    val dragOffset = remember(message.messageId) { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val reactionChips = remember(message.reactionsJson) {
        ReactionCodec.groupedChips(message.reactionsJson)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(message.messageId) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (dragOffset.value + dragAmount).coerceIn(0f, maxSwipePx)
                        scope.launch { dragOffset.snapTo(next) }
                    },
                    onDragEnd = {
                        val reached = dragOffset.value >= triggerSwipePx
                        scope.launch { dragOffset.animateTo(0f, spring()) }
                        if (reached) onSwipeReply(message)
                    },
                    onDragCancel = {
                        scope.launch { dragOffset.animateTo(0f, spring()) }
                    }
                )
            }
    ) {
        if (dragOffset.value > 6f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .alpha((dragOffset.value / triggerSwipePx).coerceIn(0f, 1f))
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Reply,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(dragOffset.value.roundToInt(), 0) },
            horizontalAlignment = if (isOutgoing) Alignment.End else Alignment.Start
        ) {
            Surface(
                shape = effectiveSurfaceShape,
                color = effectiveBubbleColor,
                border = if (!isOutgoing && !(isSticker && isMediaCompleted)) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                } else {
                    null
                },
                modifier = Modifier
                    .widthIn(min = 68.dp, max = 276.dp)
                    .clip(effectiveSurfaceShape)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { onLongPressMessage(message) }
                    )
                    .testTag("message_bubble_${message.messageId}")
            ) {
                val outerPad = if (isVisualMediaBubble) {
                    PaddingValues(2.dp)
                } else {
                    PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                }
                Column(modifier = Modifier.padding(outerPad)) {
                    if (!message.replyToMessageId.isNullOrBlank() && !message.replyToPreview.isNullOrBlank()) {
                        val replyAuthorName = when (message.replyToSenderTag) {
                            ReplySenderTags.ME -> stringResource(R.string.reply_you)
                            else -> peerUsername
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSticker && isMediaCompleted) {
                                bubbleColor.copy(alpha = 0.92f)
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = if (isOutgoing) 0.45f else 0.7f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = if (isVisualMediaBubble) 4.dp else 0.dp,
                                    end = if (isVisualMediaBubble) 4.dp else 0.dp,
                                    top = if (isVisualMediaBubble) 4.dp else 0.dp,
                                    bottom = 4.dp
                                )
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onQuoteClick(message.replyToMessageId) }
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(26.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = replyAuthorName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = message.replyToPreview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = contentColor.copy(alpha = 0.85f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    when (message.type) {
                        MessageType.STICKER.name -> {
                            if (isMediaCompleted && message.mediaLocalPath != null) {
                                Box(
                                    modifier = Modifier
                                        .size(144.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .combinedClickable(
                                            onClick = {
                                                onOpenImageFullscreen(message.mediaLocalPath, message.fileName)
                                            },
                                            onLongClick = { onLongPressMessage(message) }
                                        )
                                ) {
                                    AsyncImage(
                                        model = File(message.mediaLocalPath),
                                        contentDescription = stringResource(R.string.sticker_label),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    MediaTimestampOverlayPill(
                                        message = message,
                                        formattedTimestamp = formattedTimestamp,
                                        isOutgoing = isOutgoing,
                                        nowClockFlow = nowClockFlow,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                    )
                                }
                            } else if (isIncomingCancelled) {
                                CancelledIncomingDownloadBlock(
                                    message = message,
                                    contentColor = contentColor,
                                    onRetryDownload = onRetryDownload
                                )
                            } else {
                                Text(
                                    text = message.textContent,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = contentColor
                                )
                            }
                            if (isTransferActive) {
                                Spacer(modifier = Modifier.height(6.dp))
                                BubbleTransferCancelRow(
                                    messageId = message.messageId,
                                    progress = activeTransfer?.progress ?: message.transferProgress,
                                    contentColor = contentColor,
                                    onCancel = { onCancelTransfer(message.messageId) }
                                )
                            }
                        }

                        MessageType.IMAGE.name -> {
                            val localPath = message.mediaLocalPath
                            val canShowPreview = !isIncomingCancelled && (
                                isMediaCompleted || (isOutgoing && hasLocalMediaFile) || isTransferActive
                                )
                            if (canShowPreview) {
                                val canDecodeImageFile = !localPath.isNullOrBlank() && (isOutgoing || isMediaCompleted) && File(localPath).exists()
                                val initialAspect = remember(localPath, message.mediaWidth, message.mediaHeight, canDecodeImageFile) {
                                    resolveInitialMediaAspectRatio(
                                        path = localPath,
                                        mediaWidth = message.mediaWidth,
                                        mediaHeight = message.mediaHeight,
                                        probeImageFile = canDecodeImageFile
                                    )
                                }
                                val aspectRatio by produceState(
                                    initialValue = initialAspect,
                                    key1 = localPath,
                                    key2 = canDecodeImageFile,
                                    key3 = message.mediaWidth to message.mediaHeight
                                ) {
                                    value = if (canDecodeImageFile && localPath != null) {
                                        MediaPreviewCache.get(localPath)?.aspectRatio ?: withContext(Dispatchers.IO) {
                                            val computed = readImageAspectRatio(localPath) ?: initialAspect
                                            MediaPreviewCache.putAspectRatio(localPath, computed)
                                            computed
                                        }
                                    } else {
                                        initialAspect
                                    }
                                }
                                val (mediaWidth, mediaHeight) = computeWhatsAppMediaSize(aspectRatio)
                                Box(
                                    modifier = Modifier
                                        .size(width = mediaWidth, height = mediaHeight)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                        .combinedClickable(
                                            onClick = {
                                                if (canDecodeImageFile && localPath != null) {
                                                    onOpenImageFullscreen(localPath, message.fileName)
                                                }
                                            },
                                            onLongClick = { onLongPressMessage(message) }
                                        )
                                ) {
                                    if (canDecodeImageFile && localPath != null) {
                                        AsyncImage(
                                            model = File(localPath),
                                            contentDescription = message.fileName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    if (isTransferActive) {
                                        CenteredMediaTransferOverlay(
                                            messageId = message.messageId,
                                            progress = activeTransfer?.progress ?: message.transferProgress,
                                            phase = activeTransfer?.phase ?: if (isOutgoing) TransferPhase.UPLOADING else TransferPhase.DOWNLOADING,
                                            etaSeconds = activeTransfer?.etaSeconds,
                                            onCancel = { onCancelTransfer(message.messageId) },
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    }
                                    MediaTimestampOverlayPill(
                                        message = message,
                                        formattedTimestamp = formattedTimestamp,
                                        isOutgoing = isOutgoing,
                                        nowClockFlow = nowClockFlow,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                    )
                                }
                            } else if (isIncomingCancelled) {
                                CancelledIncomingDownloadBlock(
                                    message = message,
                                    contentColor = contentColor,
                                    onRetryDownload = onRetryDownload
                                )
                            } else {
                                Text(
                                    text = message.textContent,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = contentColor
                                )
                            }
                        }

                        MessageType.VIDEO.name -> {
                            val localPath = message.mediaLocalPath
                            val canShowVideoContainer = !isIncomingCancelled && (
                                isMediaCompleted || (isOutgoing && hasLocalMediaFile) || isTransferActive
                                )
                            if (canShowVideoContainer) {
                                val canDecodeVideoFile = !localPath.isNullOrBlank() && (isOutgoing || isMediaCompleted) && File(localPath).exists()
                                val cachedEntry = remember(localPath) {
                                    localPath?.let { MediaPreviewCache.get(it) }
                                }
                                val initialAspect = remember(localPath, cachedEntry, message.mediaWidth, message.mediaHeight) {
                                    resolveInitialMediaAspectRatio(
                                        path = localPath,
                                        mediaWidth = message.mediaWidth,
                                        mediaHeight = message.mediaHeight,
                                        probeImageFile = false
                                    )
                                }
                                val videoMeta by produceState(
                                    initialValue = VideoBubbleMediaMeta(
                                        thumbnail = cachedEntry?.videoThumbnail,
                                        aspectRatio = initialAspect
                                    ),
                                    key1 = localPath,
                                    key2 = canDecodeVideoFile,
                                    key3 = message.mediaWidth to message.mediaHeight
                                ) {
                                    if (!canDecodeVideoFile || localPath == null) {
                                        value = VideoBubbleMediaMeta(
                                            thumbnail = cachedEntry?.videoThumbnail,
                                            aspectRatio = initialAspect
                                        )
                                        return@produceState
                                    }
                                    val cached = MediaPreviewCache.get(localPath)
                                    if (cached?.videoThumbnail != null) {
                                        value = VideoBubbleMediaMeta(cached.videoThumbnail, cached.aspectRatio)
                                        return@produceState
                                    }
                                    value = withContext(Dispatchers.IO) {
                                        extractAndCacheVideoMeta(localPath, initialAspect)
                                    }
                                }
                                val (mediaWidth, mediaHeight) = computeWhatsAppMediaSize(videoMeta.aspectRatio)
                                Box(
                                    modifier = Modifier
                                        .size(width = mediaWidth, height = mediaHeight)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.Black.copy(alpha = 0.85f))
                                        .combinedClickable(
                                            onClick = {
                                                if (canDecodeVideoFile && localPath != null) {
                                                    onOpenVideoFullscreen(localPath, message.fileName)
                                                }
                                            },
                                            onLongClick = { onLongPressMessage(message) }
                                        )
                                ) {
                                    if (videoMeta.thumbnail != null) {
                                        Image(
                                            bitmap = videoMeta.thumbnail!!.asImageBitmap(),
                                            contentDescription = message.fileName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    if (isTransferActive) {
                                        CenteredMediaTransferOverlay(
                                            messageId = message.messageId,
                                            progress = activeTransfer?.progress ?: message.transferProgress,
                                            phase = activeTransfer?.phase ?: if (isOutgoing) TransferPhase.UPLOADING else TransferPhase.DOWNLOADING,
                                            etaSeconds = activeTransfer?.etaSeconds,
                                            onCancel = { onCancelTransfer(message.messageId) },
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .align(Alignment.Center)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.58f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayArrow,
                                                contentDescription = stringResource(R.string.video_label),
                                                tint = Color.White,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.62f),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Videocam,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            val durLabel = if (message.audioDurationMs > 0L) {
                                                NetworkUtils.formatDurationMs(message.audioDurationMs)
                                            } else {
                                                stringResource(R.string.video_label)
                                            }
                                            Text(
                                                text = durLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                        }
                                    }
                                    MediaTimestampOverlayPill(
                                        message = message,
                                        formattedTimestamp = formattedTimestamp,
                                        isOutgoing = isOutgoing,
                                        nowClockFlow = nowClockFlow,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                    )
                                }
                            } else if (isIncomingCancelled) {
                                CancelledIncomingDownloadBlock(
                                    message = message,
                                    contentColor = contentColor,
                                    onRetryDownload = onRetryDownload
                                )
                            } else {
                                Text(
                                    text = message.textContent,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = contentColor
                                )
                            }
                        }

                        MessageType.VOICE.name -> {
                            if (isIncomingCancelled) {
                                CancelledIncomingDownloadBlock(
                                    message = message,
                                    contentColor = contentColor,
                                    onRetryDownload = onRetryDownload
                                )
                            } else {
                                val isThisPlaying = voicePlaybackState.activeMessageId == message.messageId &&
                                    voicePlaybackState.isPlaying
                                val progressFraction = if (
                                    voicePlaybackState.activeMessageId == message.messageId &&
                                    voicePlaybackState.durationMs > 0
                                ) {
                                    (voicePlaybackState.positionMs.toFloat() / voicePlaybackState.durationMs.toFloat())
                                        .coerceIn(0f, 1f)
                                } else {
                                    0f
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    IconButton(
                                        onClick = {
                                            val path = message.mediaLocalPath
                                            if (!path.isNullOrBlank() && message.transferProgress >= 100) {
                                                onToggleVoice(message.messageId, path)
                                            }
                                        },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    ) {
                                        Icon(
                                            imageVector = if (isThisPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = stringResource(R.string.voice_message_label),
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        LinearProgressIndicator(
                                            progress = {
                                                if (message.transferProgress < 100) {
                                                    message.transferProgress / 100f
                                                } else {
                                                    progressFraction
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = "${stringResource(R.string.voice_message_label)} · ${NetworkUtils.formatDurationMs(message.audioDurationMs)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = contentColor.copy(alpha = 0.8f)
                                        )
                                    }
                                    if (isTransferActive) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        IconButton(
                                            onClick = { onCancelTransfer(message.messageId) },
                                            modifier = Modifier
                                                .size(32.dp)
                                                .testTag("chat_cancel_transfer_${message.messageId}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = stringResource(R.string.cancel_transfer_cd),
                                                tint = DangerCoral,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        MessageType.FILE.name -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(MaterialTheme.shapes.small)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = message.fileName ?: "File",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = contentColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = NetworkUtils.formatBytes(message.fileSizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = contentColor.copy(alpha = 0.75f)
                                    )
                                }
                            }

                            if (isIncomingCancelled) {
                                Spacer(modifier = Modifier.height(6.dp))
                                CancelledIncomingDownloadBlock(
                                    message = message,
                                    contentColor = contentColor,
                                    onRetryDownload = onRetryDownload,
                                    showFileHeader = false
                                )
                            } else if (isTransferActive || message.transferProgress < 100) {
                                Spacer(modifier = Modifier.height(6.dp))
                                BubbleTransferCancelRow(
                                    messageId = message.messageId,
                                    progress = message.transferProgress,
                                    contentColor = contentColor,
                                    showCancel = isTransferActive,
                                    onCancel = { onCancelTransfer(message.messageId) }
                                )
                            } else if (!message.mediaLocalPath.isNullOrBlank()) {
                                val localFilePath = message.mediaLocalPath
                                val cachedProbe = remember(localFilePath) {
                                    StickerPackArchiveHelper.getCachedProbe(localFilePath)
                                }
                                val detectedPack by produceState<StickerPackProbe?>(
                                    initialValue = cachedProbe,
                                    key1 = localFilePath,
                                    key2 = message.fileName
                                ) {
                                    value = cachedProbe ?: StickerPackArchiveHelper.probePackArchive(
                                        file = File(localFilePath),
                                        displayNameHint = message.fileName,
                                        includePreviews = false
                                    )
                                }
                                val packProbe = detectedPack
                                if (packProbe != null) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(
                                            R.string.stickers_pack_count,
                                            packProbe.stickerCount
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Button(
                                        onClick = { onImportStickerPack(localFilePath, message.fileName) },
                                        shape = MaterialTheme.shapes.small,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("import_sticker_pack_btn_${message.messageId}")
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_sticker_smiley),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.sticker_pack_import_action),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = {
                                        onOpenAttachment(message.mediaLocalPath, message.mimeType)
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.open_file_btn),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        else -> {
                            Text(
                                text = message.textContent,
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                                color = contentColor
                            )
                        }
                    }

                    if (!isVisualMediaBubble) {
                        Spacer(modifier = Modifier.height(2.dp))

                        Row(
                            modifier = Modifier.align(Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (message.expiresAt != null) {
                                SelfDestructCountdownText(
                                    expiresAt = message.expiresAt,
                                    nowClockFlow = nowClockFlow
                                )
                            } else if (message.selfDestructSeconds > 0) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = contentColor.copy(alpha = 0.65f),
                                    modifier = Modifier.size(11.dp)
                                )
                            }

                            Text(
                                text = formattedTimestamp,
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor.copy(alpha = 0.68f)
                            )

                            if (isOutgoing) {
                                val (statusIcon, statusDescRes) = when (message.status) {
                                    DeliveryStatus.SENDING.name -> Icons.Filled.Schedule to R.string.msg_status_sending
                                    DeliveryStatus.SENT.name -> Icons.Filled.Check to R.string.msg_status_sent
                                    DeliveryStatus.DELIVERED.name -> Icons.Filled.DoneAll to R.string.msg_status_delivered
                                    DeliveryStatus.READ.name -> Icons.Filled.DoneAll to R.string.msg_status_read
                                    DeliveryStatus.CANCELLED.name -> Icons.Filled.Close to R.string.msg_status_cancelled
                                    else -> Icons.Filled.ErrorOutline to R.string.msg_status_failed
                                }
                                val iconTint = when (message.status) {
                                    DeliveryStatus.READ.name -> MaterialTheme.colorScheme.primary
                                    DeliveryStatus.FAILED.name -> DangerCoral
                                    else -> contentColor.copy(alpha = 0.68f)
                                }
                                Icon(
                                    imageVector = statusIcon,
                                    contentDescription = stringResource(statusDescRes),
                                    tint = iconTint,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .testTag("msg_status_icon_${message.messageId}")
                                )
                            }
                        }
                    }
                }
            }

            if (reactionChips.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp)
                ) {
                    reactionChips.forEach { chip ->
                        Surface(
                            shape = CircleShape,
                            color = if (chip.byMe) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .border(
                                    width = 1.dp,
                                    color = if (chip.byMe) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = CircleShape
                                )
                                .clip(CircleShape)
                                .clickable { onReactionChipClick(message.messageId, chip.emoji) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = chip.emoji, fontSize = 13.sp)
                                if (chip.count > 1) {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = chip.count.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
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
private fun BubbleTransferCancelRow(
    messageId: String,
    progress: Int,
    contentColor: Color,
    showCancel: Boolean = true,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LinearProgressIndicator(
            progress = { (progress / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${progress.coerceIn(0, 99)}%",
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor.copy(alpha = 0.8f)
        )
        if (showCancel) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier
                    .size(32.dp)
                    .testTag("chat_cancel_transfer_$messageId")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.cancel_transfer_cd),
                    tint = DangerCoral,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CancelledIncomingDownloadBlock(
    message: MessageEntity,
    contentColor: Color,
    onRetryDownload: (String) -> Unit,
    showFileHeader: Boolean = true
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (showFileHeader && !message.fileName.isNullOrBlank()) {
            Text(
                text = "${message.fileName} (${NetworkUtils.formatBytes(message.fileSizeBytes)})",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = stringResource(R.string.transfer_cancelled),
            style = MaterialTheme.typography.labelMedium,
            color = contentColor.copy(alpha = 0.78f)
        )
        OutlinedButton(
            onClick = { onRetryDownload(message.messageId) },
            shape = MaterialTheme.shapes.small,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_retry_download_${message.messageId}")
        ) {
            Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.download_again_btn),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun MediaTimestampOverlayPill(
    message: MessageEntity,
    formattedTimestamp: String,
    isOutgoing: Boolean,
    nowClockFlow: StateFlow<Long>,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.62f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (message.expiresAt != null) {
                SelfDestructCountdownText(
                    expiresAt = message.expiresAt,
                    nowClockFlow = nowClockFlow,
                    tintColor = Color(0xFFFCA5A5)
                )
            } else if (message.selfDestructSeconds > 0) {
                Icon(
                    imageVector = Icons.Filled.Timer,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(11.dp)
                )
            }

            Text(
                text = formattedTimestamp,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )

            if (isOutgoing) {
                val statusIcon = when (message.status) {
                    DeliveryStatus.SENDING.name -> Icons.Filled.Schedule
                    DeliveryStatus.SENT.name -> Icons.Filled.Check
                    DeliveryStatus.DELIVERED.name,
                    DeliveryStatus.READ.name -> Icons.Filled.DoneAll
                    else -> Icons.Filled.ErrorOutline
                }
                val iconTint = when (message.status) {
                    DeliveryStatus.READ.name -> Color(0xFF5EEAD4)
                    DeliveryStatus.FAILED.name -> DangerCoral
                    else -> Color.White.copy(alpha = 0.9f)
                }
                Icon(
                    imageVector = statusIcon,
                    contentDescription = message.status,
                    tint = iconTint,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun SelfDestructCountdownText(
    expiresAt: Long,
    nowClockFlow: StateFlow<Long>,
    tintColor: Color = DangerCoral
) {
    val nowClockMs by nowClockFlow.collectAsStateWithLifecycle()
    val remainingSeconds = ((expiresAt - nowClockMs) / 1000L).coerceAtLeast(0L)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Filled.Timer,
            contentDescription = null,
            tint = tintColor,
            modifier = Modifier.size(11.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = "${remainingSeconds}s",
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = tintColor
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessageActionsReactionDialog(
    message: MessageEntity,
    isStickerFavorited: Boolean = false,
    onToggleFavoriteSticker: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSelectEmoji: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val (myReaction, _) = remember(message.reactionsJson) {
        ReactionCodec.parse(message.reactionsJson)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReactionCodec.quickEmojis.forEach { emoji ->
                        val isSelected = myReaction == emoji
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable {
                                    onSelectEmoji(emoji)
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 22.sp)
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onReply()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("message_action_reply")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Reply,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.reply_action),
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    if (message.type == MessageType.STICKER.name &&
                        onToggleFavoriteSticker != null &&
                        !message.mediaLocalPath.isNullOrBlank() &&
                        File(message.mediaLocalPath).exists()
                    ) {
                        TextButton(
                            onClick = {
                                onDismiss()
                                onToggleFavoriteSticker()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("message_action_favorite_sticker")
                        ) {
                            Icon(
                                imageVector = if (isStickerFavorited) {
                                    Icons.Filled.Star
                                } else {
                                    Icons.Outlined.StarBorder
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isStickerFavorited) {
                                    stringResource(R.string.unfavorite_sticker_action)
                                } else {
                                    stringResource(R.string.favorite_sticker_action)
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (message.type == MessageType.TEXT.name && message.textContent.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onDismiss()
                                onCopy()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("message_action_copy")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.copy_text_action),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            onDismiss()
                            onDelete()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("message_action_delete")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            tint = DangerCoral,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.delete_message_action),
                            color = DangerCoral,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingTransfersOverlay(
    transfers: List<ActiveTransferInfo>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onCollapse: () -> Unit,
    onCancelTransfer: (messageId: String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = transfers.isNotEmpty(),
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut(),
        modifier = modifier
    ) {
        val avgProgress = if (transfers.isEmpty()) {
            0f
        } else {
            (transfers.sumOf { it.progress }.toFloat() / (transfers.size * 100f)).coerceIn(0.02f, 1f)
        }
        val anyOutgoing = transfers.any { it.isOutgoing }

        Column(horizontalAlignment = Alignment.End) {
            Box(modifier = Modifier.size(54.dp)) {
                Surface(
                    onClick = onToggleExpanded,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .align(Alignment.Center)
                        .testTag("floating_transfers_bubble")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { avgProgress },
                            strokeWidth = 3.5.dp,
                            trackColor = MaterialTheme.colorScheme.outlineVariant,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Icon(
                            imageVector = if (anyOutgoing) {
                                Icons.Filled.ArrowUpward
                            } else {
                                Icons.Filled.ArrowDownward
                            },
                            contentDescription = stringResource(R.string.transfers_title, transfers.size),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (transfers.size > 1) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(20.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = transfers.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                    shadowElevation = 8.dp,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .widthIn(min = 240.dp, max = 300.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.transfers_title, transfers.size),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            IconButton(
                                onClick = onCollapse,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.close_btn),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        HorizontalDivider()

                        transfers.take(6).forEach { tr ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = tr.fileName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${tr.progress}%",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(
                                        onClick = { onCancelTransfer(tr.messageId) },
                                        modifier = Modifier
                                            .size(28.dp)
                                            .testTag("overlay_cancel_transfer_${tr.messageId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.cancel_transfer_cd),
                                            tint = DangerCoral,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                val phaseLabel = when (tr.phase) {
                                    TransferPhase.COMPRESSING -> stringResource(R.string.transfer_compressing)
                                    TransferPhase.UPLOADING -> stringResource(R.string.transfer_uploading)
                                    TransferPhase.DOWNLOADING -> stringResource(R.string.transfer_downloading)
                                }
                                val etaPart = NetworkUtils.formatEtaSeconds(tr.etaSeconds)?.let { " · $it" }.orEmpty()
                                Text(
                                    text = "$phaseLabel$etaPart · ${NetworkUtils.formatBytes(tr.totalBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { (tr.progress / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CenteredMediaTransferOverlay(
    messageId: String,
    progress: Int,
    phase: TransferPhase,
    etaSeconds: Long?,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cleanProgress = progress.coerceIn(0, 99)
    val phaseLabel = when (phase) {
        TransferPhase.COMPRESSING -> stringResource(R.string.transfer_compressing)
        TransferPhase.UPLOADING -> stringResource(R.string.transfer_uploading)
        TransferPhase.DOWNLOADING -> stringResource(R.string.transfer_downloading)
    }
    val etaText = NetworkUtils.formatEtaSeconds(etaSeconds)
    val statusLine = if (etaText != null) {
        "$phaseLabel $cleanProgress% · $etaText"
    } else {
        "$phaseLabel $cleanProgress%"
    }

    Column(
        modifier = modifier.padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.66f)),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                progress = { (cleanProgress / 100f).coerceIn(0.02f, 1f) },
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.24f),
                strokeWidth = 3.5.dp,
                modifier = Modifier.size(52.dp)
            )
            IconButton(
                onClick = onCancel,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("chat_cancel_transfer_$messageId")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.cancel_transfer_cd),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.72f),
            modifier = Modifier
                .semantics(mergeDescendants = true) {}
                .testTag("chat_transfer_status_$messageId")
        ) {
            Text(
                text = statusLine,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
            )
        }
    }
}

private data class VideoBubbleMediaMeta(
    val thumbnail: Bitmap?,
    val aspectRatio: Float
)

private data class CachedMediaPreview(
    val aspectRatio: Float,
    val videoThumbnail: Bitmap? = null
)

private object MediaPreviewCache {
    private val cache = LruCache<String, CachedMediaPreview>(80)

    fun get(path: String): CachedMediaPreview? = cache.get(path)

    fun putAspectRatio(path: String, aspectRatio: Float) {
        val existing = cache.get(path)
        cache.put(path, CachedMediaPreview(aspectRatio, existing?.videoThumbnail))
    }

    fun putVideo(path: String, aspectRatio: Float, thumbnail: Bitmap?) {
        cache.put(path, CachedMediaPreview(aspectRatio, thumbnail))
    }
}

private fun resolveInitialMediaAspectRatio(
    path: String?,
    mediaWidth: Int,
    mediaHeight: Int,
    probeImageFile: Boolean
): Float {
    if (!path.isNullOrBlank()) {
        MediaPreviewCache.get(path)?.let { return it.aspectRatio }
    }
    if (mediaWidth > 0 && mediaHeight > 0) {
        val ratio = mediaWidth.toFloat() / mediaHeight.toFloat()
        if (!path.isNullOrBlank()) {
            MediaPreviewCache.putAspectRatio(path, ratio)
        }
        return ratio
    }
    if (probeImageFile && !path.isNullOrBlank()) {
        readImageAspectRatio(path)?.let { ratio ->
            MediaPreviewCache.putAspectRatio(path, ratio)
            return ratio
        }
    }
    return 4f / 3f
}

private fun extractAndCacheVideoMeta(path: String, fallbackAspect: Float): VideoBubbleMediaMeta {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val thumb = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(
                0L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                512,
                512
            )
        } else {
            retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }
        val ratio = if (rawW > 0 && rawH > 0) {
            if (rot == 90 || rot == 270) {
                rawH.toFloat() / rawW.toFloat()
            } else {
                rawW.toFloat() / rawH.toFloat()
            }
        } else if (thumb != null && thumb.width > 0 && thumb.height > 0) {
            thumb.width.toFloat() / thumb.height.toFloat()
        } else {
            fallbackAspect
        }
        MediaPreviewCache.putVideo(path, ratio, thumb)
        VideoBubbleMediaMeta(thumb, ratio)
    } catch (_: Exception) {
        VideoBubbleMediaMeta(null, fallbackAspect)
    } finally {
        runCatching { retriever.release() }
    }
}

private fun readImageAspectRatio(path: String): Float? {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, opts)
    val rawW = opts.outWidth
    val rawH = opts.outHeight
    if (rawW <= 0 || rawH <= 0) return null
    val orientation = runCatching {
        ExifInterface(path).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    val swap = orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
        orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
        orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
        orientation == ExifInterface.ORIENTATION_TRANSVERSE
    val w = if (swap) rawH else rawW
    val h = if (swap) rawW else rawH
    return w.toFloat() / h.toFloat()
}

private fun computeWhatsAppMediaSize(aspectRatio: Float): Pair<Dp, Dp> {
    val ratio = aspectRatio.coerceIn(0.55f, 2.1f)
    return if (ratio >= 1f) {
        val w = if (ratio <= 1.08f) 248.dp else 264.dp
        val h = (w / ratio).coerceIn(124.dp, 248.dp)
        w to h
    } else {
        val h = (224.dp / ratio).coerceIn(220.dp, 310.dp)
        val w = (h * ratio).coerceIn(156.dp, 244.dp)
        w to h
    }
}

@Composable
fun UnreadMessagesDivider(
    unreadCount: Int,
    modifier: Modifier = Modifier
) {
    val label = if (unreadCount <= 1) {
        stringResource(R.string.unread_messages_single)
    } else {
        stringResource(R.string.unread_messages_plural, unreadCount)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("unread_messages_divider"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            tonalElevation = 1.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
        )
    }
}


