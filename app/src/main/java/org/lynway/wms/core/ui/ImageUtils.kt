package org.lynway.wms.core.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageUtils {

    fun uriToCompressedMultipart(
        context: Context,
        uri: Uri,
        maxDimension: Int = 2048,
        quality: Int = 82
    ): MultipartBody.Part? {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val original = inputStream.use { BitmapFactory.decodeStream(it) } ?: return null

        val maxSide = max(original.width, original.height)
        val scaled = if (maxSide > maxDimension) {
            val ratio = maxDimension.toFloat() / maxSide.toFloat()
            val targetW = (original.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (original.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(original, targetW, targetH, true).also {
                if (it != original) original.recycle()
            }
        } else {
            original
        }

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        scaled.recycle()

        val bytes = out.toByteArray()
        val reqBody = bytes.toRequestBody("image/jpeg".toMediaType())
        return MultipartBody.Part.createFormData("file", "photo.jpg", reqBody)
    }
}
