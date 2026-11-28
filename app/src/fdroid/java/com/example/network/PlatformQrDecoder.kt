package com.example.network

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri

@Suppress("UNUSED_PARAMETER")
internal object PlatformQrDecoder {
    fun decode(context: Context, uri: Uri): String? = null

    fun decode(bitmap: Bitmap): String? = null
}
