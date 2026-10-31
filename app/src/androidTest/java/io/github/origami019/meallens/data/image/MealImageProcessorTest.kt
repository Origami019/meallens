package io.github.origami019.meallens.data.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MealImageProcessorTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val processor = MealImageProcessor()

    @Test
    fun orientationAndMetadataAreRemovedAndSizesAreCapped() {
        val dir = File(context.cacheDir, "image_processor_test_${System.nanoTime()}").apply { mkdirs() }
        try {
            val source = File(dir, "source.jpg")
            createJpeg(source, 1600, 900)
            ExifInterface(source.absolutePath).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                setAttribute(ExifInterface.TAG_MAKE, "MealLensTest")
                setAttribute(ExifInterface.TAG_GPS_LATITUDE, "31/1")
                saveAttributes()
            }

            val first = processor.process(source, dir)
            val second = processor.process(source, dir)

            assertTrue(first.uploadFile.isFile)
            assertTrue(first.previewFile.isFile)
            assertTrue(first.thumbFile.isFile)
            assertTrue(first.uploadFile.length() > 0)
            assertTrue("upload longest edge", maxOf(first.width, first.height) <= 1024)
            assertTrue("portrait after rotation", first.width < first.height)
            assertEquals("dHash is deterministic", first.dHash, second.dHash)

            val uploadExif = ExifInterface(first.uploadFile.absolutePath)
            assertNotEquals(
                ExifInterface.ORIENTATION_ROTATE_90.toString(),
                uploadExif.getAttribute(ExifInterface.TAG_ORIENTATION),
            )
            assertNull(uploadExif.getAttribute(ExifInterface.TAG_MAKE))
            assertNull(uploadExif.getAttribute(ExifInterface.TAG_GPS_LATITUDE))

            val previewBounds = android.graphics.BitmapFactory.Options().apply {
                inJustDecodeBounds = true
                android.graphics.BitmapFactory.decodeFile(first.previewFile.absolutePath, this)
            }
            assertTrue("preview longest edge", maxOf(previewBounds.outWidth, previewBounds.outHeight) <= 1280)

            val thumbBounds = android.graphics.BitmapFactory.Options().apply {
                inJustDecodeBounds = true
                android.graphics.BitmapFactory.decodeFile(first.thumbFile.absolutePath, this)
            }
            assertTrue("thumb longest edge", maxOf(thumbBounds.outWidth, thumbBounds.outHeight) <= 320)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun smallImageIsNotUpscaled() {
        val dir = File(context.cacheDir, "image_processor_small_${System.nanoTime()}").apply { mkdirs() }
        try {
            val source = File(dir, "small.jpg")
            createJpeg(source, 100, 80)
            val result = processor.process(source, dir)
            assertEquals(100, result.width)
            assertEquals(80, result.height)
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun createJpeg(file: File, width: Int, height: Int) {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(232, 224, 196))
        canvas.drawCircle(
            width / 2f,
            height / 2f,
            minOf(width, height) * 0.35f,
            Paint().apply { color = Color.rgb(250, 248, 240) },
        )
        FileOutputStream(file).use {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)
        }
        bitmap.recycle()
    }
}
