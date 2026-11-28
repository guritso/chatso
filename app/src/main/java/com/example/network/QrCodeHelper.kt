package com.example.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.camera.core.ImageProxy
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import java.util.concurrent.TimeUnit
import kotlin.math.max

data class QrInvitePayload(
    val ip: String,
    val port: Int,
    val publicKeyBase64: String,
    val username: String,
    val inviteToken: String,
    val instanceId: String = "",
    val irohNodeId: String = "",
    val irohRelayUrl: String = ""
)

object QrCodeHelper {

    fun buildInviteUri(
        ip: String,
        port: Int,
        publicKeyBase64: String,
        username: String,
        inviteToken: String,
        instanceId: String = "",
        irohNodeId: String = "",
        irohRelayUrl: String = ""
    ): String {
        val builder = Uri.Builder()
            .scheme("chatso")
            .authority("connect")
        if (ip.isNotBlank() && port in 1..65535) {
            builder.appendQueryParameter("ip", ip.trim())
            builder.appendQueryParameter("port", port.toString())
        }
        builder
            .appendQueryParameter("pub", publicKeyBase64.trim())
            .appendQueryParameter("name", username.trim())
            .appendQueryParameter("token", inviteToken.trim())
        if (instanceId.isNotBlank()) {
            builder.appendQueryParameter("inst", instanceId.trim())
        }
        if (irohNodeId.isNotBlank()) {
            builder.appendQueryParameter("iroh", irohNodeId.trim())
        }
        if (irohRelayUrl.isNotBlank()) {
            builder.appendQueryParameter("relay", irohRelayUrl.trim())
        }
        return builder.build().toString()
    }

    fun parseInviteUri(
        rawText: String,
        ticketParser: ((String) -> Pair<String, String>?)? = null
    ): QrInvitePayload? {
        return try {
            val trimmed = rawText.trim()
            if (trimmed.isEmpty()) return null
            if (trimmed.startsWith("chatso://", ignoreCase = true)) {
                val uri = Uri.parse(trimmed)
                val ip = uri.getQueryParameter("ip")?.trim().orEmpty()
                val port = uri.getQueryParameter("port")?.toIntOrNull() ?: 0
                val iroh = uri.getQueryParameter("iroh")?.trim().orEmpty()
                val relay = uri.getQueryParameter("relay")?.trim()
                    ?.let { IrohRelayUrlUtils.normalizeSingleRelayUrl(it) ?: it }
                    .orEmpty()
                val hasTcp = ip.isNotBlank() && port in 1..65535
                if (!hasTcp && iroh.isBlank()) return null
                val pub = uri.getQueryParameter("pub") ?: ""
                val name = uri.getQueryParameter("name")?.takeIf { it.isNotBlank() }
                    ?: if (ip.isNotBlank()) ip else IrohRelayUrlUtils.shortEndpointId(iroh)
                val token = uri.getQueryParameter("token") ?: ""
                val inst = uri.getQueryParameter("inst") ?: ""
                QrInvitePayload(
                    ip = ip,
                    port = port,
                    publicKeyBase64 = pub,
                    username = name,
                    inviteToken = token,
                    instanceId = inst,
                    irohNodeId = iroh,
                    irohRelayUrl = relay
                )
            } else if (trimmed.startsWith("iroh://", ignoreCase = true)) {
                val uri = Uri.parse(trimmed)
                val iroh = uri.host?.trim().orEmpty().ifBlank { uri.getQueryParameter("id")?.trim().orEmpty() }
                if (iroh.isBlank()) return null
                val relay = uri.getQueryParameter("relay")?.trim()
                    ?.let { IrohRelayUrlUtils.normalizeSingleRelayUrl(it) ?: it }
                    .orEmpty()
                val pub = uri.getQueryParameter("pub") ?: ""
                val name = uri.getQueryParameter("name")?.takeIf { it.isNotBlank() }
                    ?: IrohRelayUrlUtils.shortEndpointId(iroh)
                val token = uri.getQueryParameter("token") ?: ""
                val inst = uri.getQueryParameter("inst") ?: ""
                QrInvitePayload(
                    ip = "",
                    port = 0,
                    publicKeyBase64 = pub,
                    username = name,
                    inviteToken = token,
                    instanceId = inst,
                    irohNodeId = iroh,
                    irohRelayUrl = relay
                )
            } else {
                ticketParser?.invoke(trimmed)?.let { (id, relay) ->
                    return QrInvitePayload(
                        ip = "",
                        port = 0,
                        publicKeyBase64 = "",
                        username = IrohRelayUrlUtils.shortEndpointId(id),
                        inviteToken = "",
                        irohNodeId = id,
                        irohRelayUrl = relay
                    )
                }
                if (trimmed.contains("@")) {
                    val candidateId = trimmed.substringBefore("@").trim()
                    val candidateRelay = trimmed.substringAfter("@").trim()
                    if (IrohRelayUrlUtils.looksLikeIrohEndpointId(candidateId)) {
                        val normalizedRelay = IrohRelayUrlUtils.normalizeSingleRelayUrl(candidateRelay) ?: return null
                        return QrInvitePayload(
                            ip = "",
                            port = 0,
                            publicKeyBase64 = "",
                            username = IrohRelayUrlUtils.shortEndpointId(candidateId),
                            inviteToken = "",
                            irohNodeId = candidateId,
                            irohRelayUrl = normalizedRelay
                        )
                    }
                }
                if (IrohRelayUrlUtils.looksLikeIrohEndpointId(trimmed)) {
                    QrInvitePayload(
                        ip = "",
                        port = 0,
                        publicKeyBase64 = "",
                        username = IrohRelayUrlUtils.shortEndpointId(trimmed),
                        inviteToken = "",
                        irohNodeId = trimmed,
                        irohRelayUrl = ""
                    )
                } else if (trimmed.contains(":") && !trimmed.startsWith("http", ignoreCase = true)) {
                    // Also support plain ip:port strings
                    val host = trimmed.substringBeforeLast(":").trim()
                    val port = trimmed.substringAfterLast(":").trim().toIntOrNull() ?: return null
                    if (host.isBlank() || port !in 1..65535) return null
                    QrInvitePayload(ip = host, port = port, publicKeyBase64 = "", username = host, inviteToken = "")
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun parseIrohConnectInput(
        rawText: String,
        explicitRelayUrl: String = "",
        ticketParser: ((String) -> Pair<String, String>?)? = null
    ): QrInvitePayload? {
        val cleanRelay = explicitRelayUrl.trim()
        val normalizedExplicitRelay = if (cleanRelay.isNotEmpty()) {
            IrohRelayUrlUtils.normalizeSingleRelayUrl(cleanRelay) ?: return null
        } else {
            ""
        }
        val parsed = parseInviteUri(rawText, ticketParser)
        if (parsed != null && parsed.irohNodeId.isNotBlank()) {
            val resolvedRelay = normalizedExplicitRelay.ifBlank { parsed.irohRelayUrl }
            return parsed.copy(irohRelayUrl = resolvedRelay)
        }
        val trimmed = rawText.trim()
        // Fallback: allow valid endpoint IDs in non-standard base32/hex length if user pasted directly
        val noWhitespace = trimmed.none { it.isWhitespace() }
        if (noWhitespace && trimmed.length >= 32 && !trimmed.contains(":") && !trimmed.contains("/") && !trimmed.contains("@")) {
            return QrInvitePayload(
                ip = "",
                port = 0,
                publicKeyBase64 = "",
                username = IrohRelayUrlUtils.shortEndpointId(trimmed),
                inviteToken = "",
                irohNodeId = trimmed,
                irohRelayUrl = normalizedExplicitRelay
            )
        }
        return null
    }

    fun generateQrBitmap(content: String, sizePx: Int = 640): Bitmap? {
        return try {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 1
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            val darkColor = Color.rgb(15, 23, 42)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) darkColor else Color.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun softBlurBitmap(source: Bitmap): Bitmap {
        return try {
            val tiny = Bitmap.createScaledBitmap(source, 24, 24, true)
            Bitmap.createScaledBitmap(tiny, 192, 192, true).also {
                if (tiny != source && tiny != it) tiny.recycle()
            }
        } catch (_: Throwable) {
            source
        }
    }

    fun decodeFromImageProxy(imageProxy: ImageProxy): String? {
        return try {
            val plane = imageProxy.planes.firstOrNull() ?: return null
            val width = imageProxy.width
            val height = imageProxy.height
            if (width <= 0 || height <= 0) return null

            val buffer = plane.buffer
            buffer.rewind()
            val rowStride = plane.rowStride
            val pixelStride = plane.pixelStride

            val tightBytes = ByteArray(width * height)
            if (rowStride == width && pixelStride == 1 && buffer.remaining() >= tightBytes.size) {
                buffer.get(tightBytes, 0, tightBytes.size)
            } else {
                val rowBuffer = ByteArray(rowStride)
                for (y in 0 until height) {
                    val toRead = minOf(rowStride, buffer.remaining())
                    if (toRead <= 0) break
                    buffer.get(rowBuffer, 0, toRead)
                    val destOffset = y * width
                    if (pixelStride == 1) {
                        val count = minOf(width, toRead)
                        System.arraycopy(rowBuffer, 0, tightBytes, destOffset, count)
                    } else {
                        for (x in 0 until width) {
                            val srcIdx = x * pixelStride
                            if (srcIdx < toRead) {
                                tightBytes[destOffset + x] = rowBuffer[srcIdx]
                            }
                        }
                    }
                }
            }

            val source = PlanarYUVLuminanceSource(
                tightBytes,
                width,
                height,
                0,
                0,
                width,
                height,
                false
            )
            decodeLuminanceSourceWithZxing(source)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { imageProxy.close() }
        }
    }

    fun decodeFromUri(context: Context, uri: Uri): String? {
        // 1. Try ML Kit directly from URI (handles EXIF orientation & high-res camera captures)
        val mlKitResult = try {
            val options = BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
            val scanner = BarcodeScanning.getClient(options)
            val inputImage = InputImage.fromFilePath(context, uri)
            val barcodes = Tasks.await(scanner.process(inputImage), 4, TimeUnit.SECONDS)
            barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
        } catch (_: Throwable) {
            null
        }
        if (!mlKitResult.isNullOrBlank()) return mlKitResult

        // 2. Fallback: downsample and decode bitmap via ZXing
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            val maxSide = max(bounds.outWidth, bounds.outHeight)
            while (maxSide / sampleSize > 1600) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bmp = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null
            decodeFromBitmap(bmp)
        } catch (_: Throwable) {
            null
        }
    }

    fun decodeFromBitmap(bitmap: Bitmap): String? {
        val scaled = scaleDownIfNeeded(bitmap, maxDim = 1600)

        // 1. Try ML Kit when running on real Android device
        val mlKitResult = try {
            val options = BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
            val scanner = BarcodeScanning.getClient(options)
            val barcodes = Tasks.await(
                scanner.process(InputImage.fromBitmap(scaled, 0)),
                3,
                TimeUnit.SECONDS
            )
            barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
        } catch (_: Throwable) {
            null
        }
        if (!mlKitResult.isNullOrBlank()) return mlKitResult

        // 2. Reliable pure-JVM ZXing fallback (used on Robolectric & non-MLKit paths)
        return try {
            val width = scaled.width
            val height = scaled.height
            val pixels = IntArray(width * height)
            scaled.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            decodeLuminanceSourceWithZxing(source)
        } catch (_: Throwable) {
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim || largest <= 0) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return runCatching { Bitmap.createScaledBitmap(bitmap, newW, newH, true) }.getOrDefault(bitmap)
    }

    private fun decodeLuminanceSourceWithZxing(source: LuminanceSource): String? {
        val hints = mapOf(
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.ALSO_INVERTED to true
        )
        val reader = MultiFormatReader().apply { setHints(hints) }
        return runCatching {
            reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
        }.getOrNull() ?: runCatching {
            reader.reset()
            reader.decodeWithState(BinaryBitmap(GlobalHistogramBinarizer(source))).text
        }.getOrNull()
    }
}
