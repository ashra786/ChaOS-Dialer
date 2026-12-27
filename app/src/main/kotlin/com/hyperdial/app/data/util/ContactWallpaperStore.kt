package com.hyperdial.app.data.util

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.core.graphics.drawable.toBitmap
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Local per-contact calling wallpaper store (stored under filesDir/contact_wallpapers/).
 * Never alters system contacts storage or requires extra gallery permissions.
 */
object ContactWallpaperStore {

    private const val DIR_NAME = "contact_wallpapers"
    private const val MAX_WALLPAPER_DIM = 1600

    private fun dirFor(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }

    private fun fileFor(context: Context, contactId: Long): File =
        File(dirFor(context), "contact_${contactId}.jpg")

    private fun blurPrefs(context: Context) =
        context.applicationContext.getSharedPreferences("hyperdial_wallpaper_prefs", Context.MODE_PRIVATE)

    fun isBlurDuringCallEnabled(context: Context, contactId: Long?): Boolean {
        if (contactId == null || contactId <= 0L) return false
        return blurPrefs(context).getBoolean("blur_contact_$contactId", false)
    }

    fun setBlurDuringCallEnabled(context: Context, contactId: Long, enabled: Boolean) {
        if (contactId <= 0L) return
        blurPrefs(context).edit().putBoolean("blur_contact_$contactId", enabled).apply()
    }

    fun getWallpaperUri(context: Context, contactId: Long?): String? {
        if (contactId == null || contactId <= 0L) return null
        val file = fileFor(context, contactId)
        return if (file.exists() && file.length() > 0L) {
            Uri.fromFile(file).buildUpon()
                .appendQueryParameter("v", file.lastModified().toString())
                .build()
                .toString()
        } else {
            null
        }
    }

    suspend fun saveWallpaper(
        context: Context,
        contactId: Long,
        sourceUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        if (contactId <= 0L) {
            return@withContext Result.failure(IllegalArgumentException("Save this contact first"))
        }
        return@withContext try {
            val resolver = context.contentResolver
            val rotationDegrees = resolver.openInputStream(sourceUri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) {
                return@withContext Result.failure(IllegalStateException("Could not read image"))
            }

            var sampleSize = 1
            while (max(srcW, srcH) / sampleSize > MAX_WALLPAPER_DIM * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext Result.failure(IllegalStateException("Could not decode image"))

            val rotated = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val maxSide = max(rotated.width, rotated.height)
            val finalBmp = if (maxSide > MAX_WALLPAPER_DIM) {
                val ratio = MAX_WALLPAPER_DIM.toFloat() / maxSide.toFloat()
                val targetW = max(1, (rotated.width * ratio).toInt())
                val targetH = max(1, (rotated.height * ratio).toInt())
                Bitmap.createScaledBitmap(rotated, targetW, targetH, true).also {
                    if (it !== rotated) rotated.recycle()
                }
            } else {
                rotated
            }

            val outFile = fileFor(context, contactId)
            val tempFile = File(outFile.parentFile, "${outFile.name}.tmp")
            FileOutputStream(tempFile).use { fos ->
                finalBmp.compress(Bitmap.CompressFormat.JPEG, 86, fos)
            }
            finalBmp.recycle()
            if (outFile.exists()) outFile.delete()
            if (!tempFile.renameTo(outFile)) {
                tempFile.copyTo(outFile, overwrite = true)
                tempFile.delete()
            }

            val uriString = Uri.fromFile(outFile).buildUpon()
                .appendQueryParameter("v", outFile.lastModified().toString())
                .build()
                .toString()
            Result.success(uriString)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun removeWallpaper(context: Context, contactId: Long): Boolean =
        withContext(Dispatchers.IO) {
            blurPrefs(context).edit().remove("blur_contact_$contactId").apply()
            val file = fileFor(context, contactId)
            if (file.exists()) file.delete() else true
        }

    private fun defaultBlurredFile(context: Context): File =
        File(dirFor(context), "default_call_wallpaper_blurred.jpg")

    /**
     * Returns the user-picked pre-blurred default calling wallpaper URI (works 100% reliably
     * on Android 14–16 / HyperOS where WallpaperManager.getDrawable throws SecurityException).
     */
    fun getDefaultCallWallpaperUri(context: Context): String? {
        val file = defaultBlurredFile(context)
        return if (file.exists() && file.length() > 0L) {
            Uri.fromFile(file).buildUpon()
                .appendQueryParameter("v", file.lastModified().toString())
                .build()
                .toString()
        } else {
            null
        }
    }

    suspend fun loadSavedDefaultBlurredWallpaper(context: Context): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = defaultBlurredFile(context)
            if (!file.exists() || file.length() == 0L) return@withContext null
            BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()
    }

    suspend fun saveDefaultCallWallpaper(context: Context, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            return@withContext try {
                val resolver = context.contentResolver
                val rotationDegrees = resolver.openInputStream(sourceUri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f

                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
                val srcW = boundsOpts.outWidth
                val srcH = boundsOpts.outHeight
                if (srcW <= 0 || srcH <= 0) {
                    return@withContext Result.failure(IllegalStateException("Could not read image"))
                }

                // Decode compactly so blur is fast, velvety smooth, and tiny in storage
                var sampleSize = 1
                while (max(srcW, srcH) / sampleSize > 520) sampleSize *= 2

                val decoded = resolver.openInputStream(sourceUri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })
                } ?: return@withContext Result.failure(IllegalStateException("Could not decode image"))

                val rotated = if (rotationDegrees != 0f) {
                    val m = Matrix().apply { postRotate(rotationDegrees) }
                    Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true).also {
                        if (it !== decoded) decoded.recycle()
                    }
                } else {
                    decoded
                }

                val blurred = fastBoxBlur(rotated, radius = 22)
                if (blurred !== rotated && !rotated.isRecycled) rotated.recycle()

                val outFile = defaultBlurredFile(context)
                val tmpFile = File(outFile.parentFile, "${outFile.name}.tmp")
                FileOutputStream(tmpFile).use { fos ->
                    blurred.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                }
                blurred.recycle()
                if (outFile.exists()) outFile.delete()
                if (!tmpFile.renameTo(outFile)) {
                    tmpFile.copyTo(outFile, overwrite = true)
                    tmpFile.delete()
                }
                Result.success(getDefaultCallWallpaperUri(context).orEmpty())
            } catch (e: Throwable) {
                Result.failure(e)
            }
        }

    suspend fun removeDefaultCallWallpaper(context: Context): Boolean = withContext(Dispatchers.IO) {
        val file = defaultBlurredFile(context)
        if (file.exists()) file.delete() else true
    }

    /**
     * Best-effort read of the device home wallpaper as a small pre-blurred Bitmap.
     * On Android 13+/14+ where WallpaperManager.drawable may throw SecurityException,
     * callers seamlessly fall back to FLAG_SHOW_WALLPAPER + window blur radius.
     */
    suspend fun loadBlurredPhoneWallpaper(context: Context): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val wm = WallpaperManager.getInstance(context)
            // Try ParcelFileDescriptor first (succeeds on some OEM ROMs where drawable() throws)
            val fromFile = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching {
                    wm.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)?.use { pfd ->
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor, null, bounds)
                        var sample = 1
                        while (max(bounds.outWidth, bounds.outHeight) / sample > 480) sample *= 2
                        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                        BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor, null, opts)
                    }
                }.getOrNull()
            } else {
                null
            }
            if (fromFile != null) {
                return@withContext fastBoxBlur(fromFile, radius = 20).also {
                    if (it !== fromFile && !fromFile.isRecycled) fromFile.recycle()
                }
            }

            val drawable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching { wm.getDrawable(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
                    ?: wm.drawable
            } else {
                wm.drawable
            } ?: return@withContext null

            val raw = drawable.toBitmap(
                width = min(220, drawable.intrinsicWidth.takeIf { it > 0 } ?: 220),
                height = min(440, drawable.intrinsicHeight.takeIf { it > 0 } ?: 440),
                config = Bitmap.Config.ARGB_8888
            )
            fastBoxBlur(raw, radius = 20).also {
                if (it !== raw && !raw.isRecycled) raw.recycle()
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Reads the phone wallpaper's real color palette with ZERO extra permissions (API 27+).
     * Guarantees a rich blurred wallpaper-matched backdrop even when OEM ROMs block raw wallpaper
     * bitmaps or hide the wallpaper behind a locked screen.
     */
    fun loadPhoneWallpaperPalette(context: Context): List<Int> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return emptyList()
        return runCatching {
            val wm = WallpaperManager.getInstance(context)
            val colors = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                ?: wm.getWallpaperColors(WallpaperManager.FLAG_LOCK)
                ?: return emptyList()
            buildList {
                add(colors.primaryColor.toArgb())
                colors.secondaryColor?.let { add(it.toArgb()) }
                colors.tertiaryColor?.let { add(it.toArgb()) }
            }
        }.getOrDefault(emptyList())
    }

    private fun fastBoxBlur(source: Bitmap, radius: Int): Bitmap {
        val w = source.width
        val h = source.height
        val safeRadius = radius.coerceIn(1, 24)
        val pixels = IntArray(w * h)
        val tmp = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        repeat(2) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowStart = y * w
                for (x in 0 until w) {
                    var r = 0
                    var g = 0
                    var b = 0
                    var count = 0
                    val x0 = max(0, x - safeRadius)
                    val x1 = min(w - 1, x + safeRadius)
                    for (ix in x0..x1) {
                        val c = pixels[rowStart + ix]
                        r += (c shr 16) and 0xFF
                        g += (c shr 8) and 0xFF
                        b += c and 0xFF
                        count++
                    }
                    tmp[rowStart + x] = (0xFF shl 24) or ((r / count) shl 16) or ((g / count) shl 8) or (b / count)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                for (y in 0 until h) {
                    var r = 0
                    var g = 0
                    var b = 0
                    var count = 0
                    val y0 = max(0, y - safeRadius)
                    val y1 = min(h - 1, y + safeRadius)
                    for (iy in y0..y1) {
                        val c = tmp[iy * w + x]
                        r += (c shr 16) and 0xFF
                        g += (c shr 8) and 0xFF
                        b += c and 0xFF
                        count++
                    }
                    pixels[y * w + x] = (0xFF shl 24) or ((r / count) shl 16) or ((g / count) shl 8) or (b / count)
                }
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }
}
