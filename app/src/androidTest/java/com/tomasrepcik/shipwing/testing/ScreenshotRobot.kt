package com.tomasrepcik.shipwing.testing

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onRoot
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.OutputStream
import org.junit.Assert.assertTrue

internal class ScreenshotRobot(private val compose: ComposeTestRule) {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    fun assertLeftSurfaceIsLighter() {
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        val light = pixels[pixels.width / 4, pixels.height / 2].luminance()
        val dark = pixels[pixels.width * 3 / 4, pixels.height / 2].luminance()
        assertTrue(light > dark)
    }

    fun savePrivate(fileName: String) {
        File(context.filesDir, fileName).outputStream().use(::writePng)
    }

    fun saveForReadme(fileName: String) {
        val path = "${Environment.DIRECTORY_PICTURES}/ShipWing/"
        val images = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, path)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        resolver.delete(
            images,
            "${MediaStore.Images.Media.DISPLAY_NAME} = ? AND ${MediaStore.Images.Media.RELATIVE_PATH} = ?",
            arrayOf(fileName, path),
        )
        val uri = checkNotNull(resolver.insert(images, values))
        checkNotNull(resolver.openOutputStream(uri)).use(::writePng)
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        assertTrue(resolver.update(uri, values, null, null) > 0)
    }

    private fun writePng(output: OutputStream) {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
    }
}
