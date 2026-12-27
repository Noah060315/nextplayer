package dev.anilbeesetti.nextplayer.core.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.Color
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ExtractedBackdropColors(
    val primary: Color? = null,
    val secondary: Color? = null,
    val tertiary: Color? = null,
)

private const val HUE_BUCKET_COUNT = 12

object FrostedBackgroundStorage {
    const val FILE_PREFIX = "frosted_backdrop_"
    const val MAX_DIMENSION_PX = 1920
    private const val SAMPLE_SIZE_PX = 24
    private const val JPEG_QUALITY = 90

    suspend fun importBackgroundImage(context: Context, sourceUri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val decoded = decodeDownsampled(
                    context,
                    sourceUri,
                ) ?: return@withContext null
                val destFile = File(
                    context.filesDir,
                    "${FILE_PREFIX}${System.currentTimeMillis()}.jpg",
                )
                try {
                    FileOutputStream(destFile).use { output ->
                        if (!decoded.compress(
                                Bitmap.CompressFormat.JPEG,
                                JPEG_QUALITY,
                                output,
                            )
                        ) {
                            return@withContext null
                        }
                    }
                } finally {
                    decoded.recycle()
                }
                context.filesDir
                    .listFiles { file ->
                        file.name.startsWith(FILE_PREFIX) &&
                            file.absolutePath != destFile.absolutePath
                    }
                    ?.forEach { old -> runCatching { old.delete() } }
                destFile.absolutePath
            }.getOrNull()
        }

    suspend fun clearBackgroundImages(context: Context) {
        withContext(Dispatchers.IO) {
            context.filesDir
                .listFiles { file -> file.name.startsWith(FILE_PREFIX) }
                ?.forEach { file -> runCatching { file.delete() } }
        }
    }

    suspend fun extractDominantColors(filePath: String): ExtractedBackdropColors =
        withContext(Dispatchers.IO) {
            if (filePath.isBlank()) return@withContext ExtractedBackdropColors()
            val file = File(filePath)
            if (!file.isFile) return@withContext ExtractedBackdropColors()
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    bounds,
                )
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return@withContext ExtractedBackdropColors()
                }
                val sample = calculateInSampleSize(
                    width = bounds.outWidth,
                    height = bounds.outHeight,
                    maxDimension = SAMPLE_SIZE_PX * 4,
                )
                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sample }
                val raw = BitmapFactory.decodeFile(
                    file.absolutePath,
                    decodeOptions,
                )
                    ?: return@withContext ExtractedBackdropColors()
                val scaled = scaleToMaxDimension(
                    raw,
                    SAMPLE_SIZE_PX,
                )
                try {
                    val pixels = IntArray(scaled.width * scaled.height)
                    scaled.getPixels(
                        pixels,
                        0,
                        scaled.width,
                        0,
                        0,
                        scaled.width,
                        scaled.height,
                    )
                    extractDominantColorsFromPixels(pixels)
                } finally {
                    if (scaled !== raw) scaled.recycle()
                    raw.recycle()
                }
            }.getOrDefault(ExtractedBackdropColors())
        }

    private fun decodeDownsampled(context: Context, sourceUri: Uri): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(
                context.contentResolver,
                sourceUri,
            )
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val largest = max(
                    width,
                    height,
                )
                if (largest > MAX_DIMENSION_PX) {
                    val ratio = MAX_DIMENSION_PX.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (width * ratio).roundToInt().coerceAtLeast(1),
                        (height * ratio).roundToInt().coerceAtLeast(1),
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(
                    stream,
                    null,
                    bounds,
                )
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val options = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(
                    width = bounds.outWidth,
                    height = bounds.outHeight,
                    maxDimension = MAX_DIMENSION_PX,
                )
            }
            val decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(
                    stream,
                    null,
                    options,
                )
            } ?: return null
            val scaled = scaleToMaxDimension(
                decoded,
                MAX_DIMENSION_PX,
            )
            if (scaled !== decoded) decoded.recycle()
            scaled
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var inSampleSize = 1
        val largest = max(
            width,
            height,
        )
        while (largest / (inSampleSize * 2) >= maxDimension) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun scaleToMaxDimension(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val largest = max(
            bitmap.width,
            bitmap.height,
        )
        if (largest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / largest.toFloat()
        val targetWidth = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(
            bitmap,
            targetWidth,
            targetHeight,
            true,
        )
    }
}

internal fun extractDominantColorsFromPixels(pixels: IntArray): ExtractedBackdropColors {
    if (pixels.isEmpty()) return ExtractedBackdropColors()

    val weights = FloatArray(HUE_BUCKET_COUNT)
    val redSums = FloatArray(HUE_BUCKET_COUNT)
    val greenSums = FloatArray(HUE_BUCKET_COUNT)
    val blueSums = FloatArray(HUE_BUCKET_COUNT)
    var fallbackWeight = 0f
    var fallbackRed = 0f
    var fallbackGreen = 0f
    var fallbackBlue = 0f

    val hsv = FloatArray(3)
    for (pixel in pixels) {
        val alpha = (pixel ushr 24) and 0xFF
        if (alpha < 128) continue
        val r = (pixel ushr 16) and 0xFF
        val g = (pixel ushr 8) and 0xFF
        val b = pixel and 0xFF
        rgbToHsv(
            r,
            g,
            b,
            hsv,
        )
        val saturation = hsv[1]
        val value = hsv[2]

        val brightnessWeight = 1f - abs(value - 0.58f).coerceAtMost(0.55f)
        val totalWeight = (0.15f + saturation * 1.4f) * (0.35f + brightnessWeight)
        fallbackWeight += totalWeight
        fallbackRed += r * totalWeight
        fallbackGreen += g * totalWeight
        fallbackBlue += b * totalWeight

        if (saturation >= 0.14f && value in 0.14f..0.96f) {
            val bucket = ((hsv[0] / 360f) * HUE_BUCKET_COUNT).toInt()
                .coerceIn(
                    0,
                    HUE_BUCKET_COUNT - 1,
                )
            val chromaWeight = (0.25f + saturation * 2f) * (0.4f + brightnessWeight)
            weights[bucket] += chromaWeight
            redSums[bucket] += r * chromaWeight
            greenSums[bucket] += g * chromaWeight
            blueSums[bucket] += b * chromaWeight
        }
    }

    val rankedBuckets = (0 until HUE_BUCKET_COUNT)
        .filter { weights[it] > 0f }
        .sortedByDescending { weights[it] }

    if (rankedBuckets.isEmpty()) {
        if (fallbackWeight <= 0f) return ExtractedBackdropColors()
        val avg = Color(
            red = (fallbackRed / fallbackWeight / 255f).coerceIn(
                0f,
                1f,
            ),
            green = (fallbackGreen / fallbackWeight / 255f).coerceIn(
                0f,
                1f,
            ),
            blue = (fallbackBlue / fallbackWeight / 255f).coerceIn(
                0f,
                1f,
            ),
        )
        return ExtractedBackdropColors(primary = avg)
    }

    val selected = mutableListOf<Int>()
    for (bucket in rankedBuckets) {
        if (selected.isEmpty()) {
            selected.add(bucket)
        } else if (selected.all {
                circularBucketDistance(
                    it,
                    bucket,
                ) >= 2
            }
        ) {
            selected.add(bucket)
        }
        if (selected.size == 3) break
    }
    if (selected.size < 3) {
        for (bucket in rankedBuckets) {
            if (bucket !in selected) selected.add(bucket)
            if (selected.size == 3) break
        }
    }

    fun bucketColor(index: Int): Color {
        val w = weights[index]
        return Color(
            red = (redSums[index] / w / 255f).coerceIn(
                0f,
                1f,
            ),
            green = (greenSums[index] / w / 255f).coerceIn(
                0f,
                1f,
            ),
            blue = (blueSums[index] / w / 255f).coerceIn(
                0f,
                1f,
            ),
        )
    }

    return ExtractedBackdropColors(
        primary = selected.getOrNull(0)?.let(::bucketColor),
        secondary = selected.getOrNull(1)?.let(::bucketColor),
        tertiary = selected.getOrNull(2)?.let(::bucketColor),
    )
}

private fun circularBucketDistance(a: Int, b: Int): Int {
    val direct = abs(a - b)
    return minOf(
        direct,
        HUE_BUCKET_COUNT - direct,
    )
}

private fun rgbToHsv(r: Int, g: Int, b: Int, outHsv: FloatArray) {
    val rf = r / 255f
    val gf = g / 255f
    val bf = b / 255f
    val maxChannel = maxOf(
        rf,
        gf,
        bf,
    )
    val minChannel = minOf(
        rf,
        gf,
        bf,
    )
    val delta = maxChannel - minChannel

    val hue = when {
        delta == 0f -> 0f
        maxChannel == rf -> 60f * (((gf - bf) / delta) % 6f)
        maxChannel == gf -> 60f * (((bf - rf) / delta) + 2f)
        else -> 60f * (((rf - gf) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }

    val saturation = if (maxChannel == 0f) 0f else delta / maxChannel
    outHsv[0] = hue
    outHsv[1] = saturation
    outHsv[2] = maxChannel
}
