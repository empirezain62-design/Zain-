package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Rect
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

data class EncodedMedia(
    val dataUri: String,
    val isVideo: Boolean,
    val durationMs: Long? = null
)

object ImageEncoder {
    private const val MAX_DIMENSION = 1024
    private const val JPEG_QUALITY = 84

    suspend fun encodeUriToDataUri(context: Context, uri: Uri): Result<String> =
        encodeMediaUri(context, uri).map { it.dataUri }

    suspend fun encodeMediaUri(context: Context, uri: Uri): Result<EncodedMedia> = withContext(Dispatchers.IO) {
        val mimeType = try {
            context.contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        }
        if (isVideoMimeTypeOrUri(mimeType, uri)) {
            encodeVideoKeyframes(context, uri)
        } else {
            encodeImage(context, uri)
        }
    }

    internal fun isVideoMimeTypeOrUri(mimeType: String?, uri: Uri): Boolean {
        val normalizedMime = mimeType?.trim()?.lowercase().orEmpty()
        if (normalizedMime.startsWith("video/")) return true
        if (normalizedMime.startsWith("image/")) return false
        val uriString = uri.toString().lowercase()
        return uriString.contains("/video/") ||
            uriString.endsWith(".mp4") ||
            uriString.endsWith(".mov") ||
            uriString.endsWith(".mkv") ||
            uriString.endsWith(".webm") ||
            uriString.endsWith(".3gp") ||
            uriString.endsWith(".avi")
    }

    private fun encodeImage(context: Context, uri: Uri): Result<EncodedMedia> {
        var decoded: Bitmap? = null
        var oriented: Bitmap? = null
        var scaled: Bitmap? = null
        return try {
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }

            val rawWidth = boundsOptions.outWidth
            val rawHeight = boundsOptions.outHeight
            if (rawWidth <= 0 || rawHeight <= 0) {
                return Result.failure(IllegalArgumentException("Unable to read selected image."))
            }

            val rotationDegrees = readExifRotationDegrees(context, uri)

            var inSampleSize = 1
            while (max(rawWidth / inSampleSize, rawHeight / inSampleSize) > MAX_DIMENSION * 2) {
                inSampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
            }
            decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return Result.failure(IllegalStateException("Failed to decode selected image."))

            oriented = rotateBitmapIfNeeded(decoded, rotationDegrees)
            scaled = scaleDownIfNeeded(oriented)

            val outputStream = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream)

            val base64 = Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
            Result.success(
                EncodedMedia(
                    dataUri = "data:image/jpeg;base64,$base64",
                    isVideo = false,
                    durationMs = null
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            if (scaled != null && scaled !== oriented && scaled !== decoded && !scaled.isRecycled) {
                scaled.recycle()
            }
            if (oriented != null && oriented !== decoded && !oriented.isRecycled) {
                oriented.recycle()
            }
            if (decoded != null && !decoded.isRecycled) {
                decoded.recycle()
            }
        }
    }

    private fun encodeVideoKeyframes(context: Context, uri: Uri): Result<EncodedMedia> {
        val retriever = MediaMetadataRetriever()
        val extractedFrames = mutableListOf<Bitmap>()
        var composite: Bitmap? = null
        var finalBitmap: Bitmap? = null
        return try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.takeIf { it > 0L }

            val samplePointsUs = if (durationMs != null && durationMs >= 1500L) {
                listOf(
                    (durationMs * 100L),
                    (durationMs * 350L),
                    (durationMs * 600L),
                    (durationMs * 850L)
                )
            } else {
                listOf(0L)
            }

            for (timeUs in samplePointsUs) {
                val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(timeUs)
                if (frame != null) {
                    extractedFrames.add(scaleDownIfNeeded(frame, maxDim = 512))
                    if (extractedFrames.last() !== frame && !frame.isRecycled) {
                        frame.recycle()
                    }
                }
            }

            if (extractedFrames.isEmpty()) {
                val fallback = retriever.frameAtTime
                    ?: return Result.failure(IllegalArgumentException("Unable to read frames from selected video."))
                extractedFrames.add(scaleDownIfNeeded(fallback, maxDim = MAX_DIMENSION))
                if (extractedFrames.last() !== fallback && !fallback.isRecycled) {
                    fallback.recycle()
                }
            }

            finalBitmap = if (extractedFrames.size >= 2) {
                val cellWidth = extractedFrames.maxOf { it.width }.coerceAtMost(512)
                val cellHeight = extractedFrames.maxOf { it.height }.coerceAtMost(512)
                val cols = 2
                val rows = if (extractedFrames.size > 2) 2 else 1
                composite = Bitmap.createBitmap(cellWidth * cols, cellHeight * rows, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(composite)
                extractedFrames.take(4).forEachIndexed { idx, frame ->
                    val col = idx % 2
                    val row = idx / 2
                    val dest = Rect(
                        col * cellWidth,
                        row * cellHeight,
                        (col + 1) * cellWidth,
                        (row + 1) * cellHeight
                    )
                    canvas.drawBitmap(frame, null, dest, null)
                }
                scaleDownIfNeeded(composite, maxDim = MAX_DIMENSION)
            } else {
                scaleDownIfNeeded(extractedFrames.first(), maxDim = MAX_DIMENSION)
            }

            val outputStream = ByteArrayOutputStream()
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream)
            val base64 = Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)

            Result.success(
                EncodedMedia(
                    dataUri = "data:image/jpeg;base64,$base64",
                    isVideo = true,
                    durationMs = durationMs
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException(e.localizedMessage ?: "Failed to load selected video."))
        } finally {
            if (finalBitmap != null && finalBitmap !== composite && extractedFrames.none { it === finalBitmap } && !finalBitmap.isRecycled) {
                finalBitmap.recycle()
            }
            if (composite != null && !composite.isRecycled) {
                composite.recycle()
            }
            extractedFrames.forEach { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, degrees: Float): Bitmap {
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int = MAX_DIMENSION): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val maxSide = max(width, height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
