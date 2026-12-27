package com.tomasrepcik.shipwing.storeapps.icons

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.runAsAppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.withContext

class SystemAppIconRepository(context: Context, private val dispatchers: DispatchersProvider) : AppIconRepository {
    private val packageManager = context.applicationContext.packageManager

    override suspend fun load(id: StoreAppPackageId): AppResult<ByteArray?> = withContext(dispatchers.io) {
        runAsAppResult(::iconReadError) {
            try {
                loadInstalledAppIcon(id.packageName)
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }
    }

    private fun iconReadError(cause: Throwable) =
        AppError(AppErrorCode.UNKNOWN, "Unable to load installed app icon", cause)

    private fun loadInstalledAppIcon(packageName: String): ByteArray {
        val bitmap = packageManager.getApplicationIcon(packageName).toBitmap(APP_ICON_SIZE, APP_ICON_SIZE)
        return ByteArrayOutputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, PNG_COMPRESSION_QUALITY, output)
            output.toByteArray()
        }
    }

    private companion object {
        const val APP_ICON_SIZE = 128
        const val PNG_COMPRESSION_QUALITY = 100
    }
}
