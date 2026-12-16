package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import java.io.ByteArrayOutputStream
import kotlin.math.max

private val bitmapCache = object : LruCache<String, Bitmap>(40) {}

fun encodeImageUriToBase64(context: Context, uri: Uri, maxDim: Int = 240): String? {
    return try {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (max(origW, origH) / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val scale = maxDim.toFloat() / max(rawBitmap.width, rawBitmap.height).toFloat()
        val finalBitmap = if (scale < 1f) {
            val targetW = (rawBitmap.width * scale).toInt().coerceAtLeast(1)
            val targetH = (rawBitmap.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true).also {
                if (it !== rawBitmap) rawBitmap.recycle()
            }
        } else {
            rawBitmap
        }

        val out = ByteArrayOutputStream()
        var quality = 78
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        while (out.size() > 85_000 && quality > 35) {
            out.reset()
            quality -= 10
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        val base64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        finalBitmap.recycle()
        if (base64.length > 135_000) null else base64
    } catch (_: Exception) {
        null
    }
}

fun decodeBase64ToBitmap(base64: String?): Bitmap? {
    if (base64.isNullOrBlank()) return null
    val cacheKey = base64.hashCode().toString() + "_" + base64.length
    bitmapCache.get(cacheKey)?.let { return it }
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        if (bmp != null) {
            bitmapCache.put(cacheKey, bmp)
        }
        bmp
    } catch (_: Exception) {
        null
    }
}
