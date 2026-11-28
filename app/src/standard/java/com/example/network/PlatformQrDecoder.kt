package com.example.network

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.TimeUnit

internal object PlatformQrDecoder {
    fun decode(context: Context, uri: Uri): String? =
        decode(4) { InputImage.fromFilePath(context, uri) }

    fun decode(bitmap: Bitmap): String? =
        decode(3) { InputImage.fromBitmap(bitmap, 0) }

    private fun decode(timeoutSeconds: Long, image: () -> InputImage): String? = runCatching {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(options).use { scanner ->
            Tasks.await(scanner.process(image()), timeoutSeconds, TimeUnit.SECONDS)
                .firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
        }
    }.getOrNull()
}
