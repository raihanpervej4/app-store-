package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PreparedMediaUpload(
  val mediaId: String,
  val slot: String,
  val mimeType: String,
  val width: Int,
  val height: Int,
  val sizeBytes: Long,
  val sha256: String,
  val base64Data: String,
)

object ImageStorageHelper {

  const val MEDIA_SCHEME = "firestore-media"
  const val SLOT_ICON = "icon"
  const val SLOT_COVER = "cover"
  const val SLOT_BANNER = "banner"
  const val SLOT_FEATURE_GRAPHIC = "feature_graphic"
  const val SLOT_SCREENSHOT = "screenshot"

  private const val MAX_RAW_BYTES = 560_000 // Comfortably fits inside Firestore 1 MiB doc limit after Base64 + metadata
  private const val ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"
  private val random = SecureRandom()

  fun buildMediaReference(mediaId: String): String = "$MEDIA_SCHEME://$mediaId"

  fun extractMediaId(reference: String?): String? {
    val trimmed = reference?.trim().orEmpty()
    if (!trimmed.startsWith("$MEDIA_SCHEME://")) return null
    val id = trimmed.removePrefix("$MEDIA_SCHEME://").trimStart('/').substringBefore('?').trim()
    return id.takeIf { it.isNotBlank() && Regex("^[a-zA-Z0-9_\\-]+$").matches(it) }
  }

  fun isLocalTemporaryUri(uriString: String?): Boolean {
    val s = uriString?.trim()?.lowercase().orEmpty()
    return s.startsWith("content://") || s.startsWith("file://")
  }

  suspend fun prepareMediaUpload(
    context: Context,
    uri: Uri,
    slot: String,
  ): Result<PreparedMediaUpload> = withContext(Dispatchers.IO) {
    try {
      val resolver = context.contentResolver

      // 1. Decode image dimensions only first
      val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOpts)
      } ?: return@withContext Result.failure(IllegalStateException("Cannot open selected image."))

      val rawWidth = boundsOpts.outWidth
      val rawHeight = boundsOpts.outHeight
      if (rawWidth <= 0 || rawHeight <= 0) {
        return@withContext Result.failure(IllegalArgumentException("Selected file is not a valid image."))
      }

      val maxEdge = if (slot == SLOT_ICON) 512 else 1280
      val sampleSize = computeInSampleSize(rawWidth, rawHeight, maxEdge)

      val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      val sampled = resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
      } ?: return@withContext Result.failure(IllegalStateException("Unable to decode selected image."))

      val scaled = scaleDownIfNeeded(sampled, maxEdge)
      if (scaled !== sampled) {
        sampled.recycle()
      }

      val targetWidth = scaled.width.coerceAtLeast(1)
      val targetHeight = scaled.height.coerceAtLeast(1)
      val keepPng = slot == SLOT_ICON && scaled.hasAlpha()

      val (encodedBytes, mimeType) = compressWithinBudget(scaled, preferPng = keepPng)
      scaled.recycle()

      if (encodedBytes.isEmpty() || encodedBytes.size > MAX_RAW_BYTES) {
        return@withContext Result.failure(
          IllegalStateException("Image size after optimization (${encodedBytes.size / 1024} KB) exceeds upload limit.")
        )
      }

      val sha256 = MessageDigest.getInstance("SHA-256")
        .digest(encodedBytes)
        .joinToString("") { "%02x".format(it) }
      val base64Data = Base64.encodeToString(encodedBytes, Base64.NO_WRAP)

      val suffix = buildString {
        repeat(6) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
      }
      val mediaId = "media_${slot}_${sha256.take(10)}_${System.currentTimeMillis()}_$suffix"

      Result.success(
        PreparedMediaUpload(
          mediaId = mediaId,
          slot = slot,
          mimeType = mimeType,
          width = targetWidth,
          height = targetHeight,
          sizeBytes = encodedBytes.size.toLong(),
          sha256 = sha256,
          base64Data = base64Data,
        )
      )
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private fun computeInSampleSize(width: Int, height: Int, maxEdge: Int): Int {
    var inSampleSize = 1
    val longest = max(width, height)
    while (longest / inSampleSize > maxEdge * 2) {
      inSampleSize *= 2
    }
    return inSampleSize.coerceAtLeast(1)
  }

  private fun scaleDownIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
    val w = bitmap.width
    val h = bitmap.height
    val longest = max(w, h)
    if (longest <= maxEdge) return bitmap
    val ratio = maxEdge.toFloat() / longest.toFloat()
    val newW = max(1, (w * ratio).roundToInt())
    val newH = max(1, (h * ratio).roundToInt())
    return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
  }

  private fun compressWithinBudget(bitmap: Bitmap, preferPng: Boolean): Pair<ByteArray, String> {
    if (preferPng) {
      val pngOut = ByteArrayOutputStream()
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, pngOut)
      val pngBytes = pngOut.toByteArray()
      if (pngBytes.size <= MAX_RAW_BYTES) {
        return pngBytes to "image/png"
      }
    }
    val qualities = intArrayOf(88, 80, 72, 62, 50)
    var bestBytes = ByteArray(0)
    for (q in qualities) {
      val out = ByteArrayOutputStream()
      bitmap.compress(Bitmap.CompressFormat.JPEG, min(q, 100), out)
      bestBytes = out.toByteArray()
      if (bestBytes.size <= MAX_RAW_BYTES) {
        return bestBytes to "image/jpeg"
      }
    }
    return bestBytes to "image/jpeg"
  }
}
