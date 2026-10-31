package io.github.origami019.meallens.data.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Produces the upload, preview and thumbnail files for a captured or picked
 * meal photo. The source is decoded with a sample size first and re-encoded
 * without metadata; we never upload the original file.
 */
@Singleton
class MealImageProcessor @Inject constructor() {

    fun process(context: Context, uri: Uri): ProcessedMealImage {
        val outputDir = File(context.cacheDir, OUTPUT_DIR).apply { mkdirs() }
        val source = File.createTempFile("meal_source_", ".jpg", outputDir)
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                source.outputStream().use { output -> input.copyTo(output) }
            } ?: error("无法读取这张图片")
            return process(source, outputDir)
        } finally {
            source.delete()
        }
    }

    fun process(source: File, outputDir: File = source.parentFile ?: error("缺少输出目录")): ProcessedMealImage {
        require(source.isFile) { "图片文件不存在" }
        outputDir.mkdirs()

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "无法解析这张图片" }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight, MAX_DECODE_EDGE)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(source.absolutePath, decodeOptions)
            ?: error("无法解析这张图片")

        val oriented = applyExifOrientation(decoded, source)
        if (oriented !== decoded) decoded.recycle()

        val preview = scaleToMax(oriented, MAX_PREVIEW_EDGE)
        val upload = scaleToMax(oriented, MAX_UPLOAD_EDGE)
        val thumb = scaleToMax(oriented, MAX_THUMB_EDGE)
        val dHash = dHash(thumb)

        val stamp = System.currentTimeMillis()
        val uploadFile = File(outputDir, "meal_${stamp}_upload.jpg")
        val previewFile = File(outputDir, "meal_${stamp}_preview.jpg")
        val thumbFile = File(outputDir, "meal_${stamp}_thumb.jpg")

        writeJpeg(upload, uploadFile, UPLOAD_QUALITY)
        writeJpeg(preview, previewFile, PREVIEW_QUALITY)
        writeJpeg(thumb, thumbFile, THUMB_QUALITY)

        val width = upload.width
        val height = upload.height
        if (upload !== oriented) upload.recycle()
        if (preview !== oriented) preview.recycle()
        if (thumb !== oriented) thumb.recycle()
        oriented.recycle()

        return ProcessedMealImage(
            uploadFile = uploadFile,
            previewFile = previewFile,
            thumbFile = thumbFile,
            width = width,
            height = height,
            uploadBytes = uploadFile.length(),
            dHash = dHash,
        )
    }

    private fun calculateSampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var sample = 1
        while (width / (sample * 2) >= maxEdge || height / (sample * 2) >= maxEdge) {
            sample *= 2
        }
        return sample
    }

    private fun scaleToMax(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / longest
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    private fun applyExifOrientation(bitmap: Bitmap, source: File): Bitmap {
        val orientation = runCatching {
            ExifInterface(source.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun writeJpeg(bitmap: Bitmap, file: File, quality: Int) {
        FileOutputStream(file).use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                "图片保存失败"
            }
        }
    }

    /** 64-bit difference hash from a 9x8 grayscale sample. */
    private fun dHash(bitmap: Bitmap): Long {
        val sample = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
        val pixels = IntArray(9 * 8)
        sample.getPixels(pixels, 0, 9, 0, 0, 9, 8)
        if (sample !== bitmap) sample.recycle()
        var hash = 0L
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val left = luminance(pixels[y * 9 + x])
                val right = luminance(pixels[y * 9 + x + 1])
                if (left > right) hash = hash or (1L shl (y * 8 + x))
            }
        }
        return hash
    }

    private fun luminance(color: Int): Double {
        return 0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)
    }

    companion object {
        private const val OUTPUT_DIR = "meal_images"
        private const val MAX_DECODE_EDGE = 2048
        private const val MAX_UPLOAD_EDGE = 1024
        private const val MAX_PREVIEW_EDGE = 1280
        private const val MAX_THUMB_EDGE = 320
        private const val UPLOAD_QUALITY = 82
        private const val PREVIEW_QUALITY = 88
        private const val THUMB_QUALITY = 85
    }
}

data class ProcessedMealImage(
    val uploadFile: File,
    val previewFile: File,
    val thumbFile: File,
    val width: Int,
    val height: Int,
    val uploadBytes: Long,
    val dHash: Long,
)
