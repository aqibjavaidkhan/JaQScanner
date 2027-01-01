package com.jaqscanner.app.data

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import okio.IOException
import java.io.ByteArrayOutputStream

internal actual fun ImageBitmap.toJpeg(quality: Int): ByteArray = ByteArrayOutputStream().also {
    if (!asAndroidBitmap().compress(Bitmap.CompressFormat.JPEG, quality, it)) throw IOException("Could not encode image")
}.toByteArray()
