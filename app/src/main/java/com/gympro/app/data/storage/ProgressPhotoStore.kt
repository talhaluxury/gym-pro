package com.gympro.app.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.gympro.app.domain.model.CaptureTarget
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Private storage for progress photos. Photos live ONLY in the app's internal files directory
 * (files/progress_photos): other apps cannot read them and they are excluded from cloud backup (see backup_rules.xml).
 *
 * Every picture is stored exactly once: it is decoded, rotated upright, down-scaled and re-encoded as JPEG. That also drops
 * all EXIF metadata (GPS position, device, time) so nothing about where it was taken stays in the file. Camera shots go to a
 * temporary cache file first and that raw file is deleted as soon as the clean copy exists.
 */
@Singleton
class ProgressPhotoStore @Inject constructor(@ApplicationContext private val context: Context) {

    /** A finished but not yet committed copy. [hash] is the SHA-256 of the stored bytes. */
    class Staged(val file: File, val hash: String, val width: Int, val height: Int)

    private val photoDir: File get() = File(context.filesDir, DIR).apply { mkdirs() }
    private val cameraDir: File get() = File(context.cacheDir, CAMERA_DIR).apply { mkdirs() }

    /** Absolute file for a stored relative path. A path that would escape the photo folder resolves to a non-existent file. */
    fun absolute(relativePath: String): File {
        val file = File(context.filesDir, relativePath)
        val root = photoDir.canonicalPath + File.separator
        return if (runCatching { file.canonicalPath.startsWith(root) }.getOrDefault(false)) file
        else File(photoDir, ".invalid-${UUID.randomUUID()}")
    }

    // ---- picking from the gallery / photo picker ----

    suspend fun stageFromUri(uri: Uri): Staged? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val exif = resolver.openInputStream(uri)?.use { readOrientation(it) } ?: ExifInterface.ORIENTATION_NORMAL
            encode(
                openStream = { resolver.openInputStream(uri) ?: error("cannot open") },
                orientation = exif
            )
        }.getOrNull()
    }

    // ---- camera ----

    fun createCaptureTarget(): CaptureTarget {
        purgeStaleCaptures()
        val id = UUID.randomUUID().toString()
        val file = File(cameraDir, "$id.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return CaptureTarget(id, uri.toString())
    }

    suspend fun stageFromCapture(captureId: String): Staged? = withContext(Dispatchers.IO) {
        val raw = captureFile(captureId) ?: return@withContext null
        try {
            if (!raw.exists() || raw.length() == 0L) return@withContext null
            runCatching {
                val orientation = raw.inputStream().use { readOrientation(it) }
                encode(openStream = { raw.inputStream() }, orientation = orientation)
            }.getOrNull()
        } finally {
            raw.delete() // the raw camera file is never kept
        }
    }

    fun discardCapture(captureId: String) {
        captureFile(captureId)?.delete()
    }

    private fun captureFile(captureId: String): File? =
        if (captureId.isNotEmpty() && captureId.all { it.isLetterOrDigit() || it == '-' }) File(cameraDir, "$captureId.jpg") else null

    private fun purgeStaleCaptures() {
        val cutoff = System.currentTimeMillis() - 24L * 3_600_000L
        cameraDir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
    }

    // ---- commit / delete ----

    /** Moves a staged copy to its final private location and returns its relative path ("progress_photos/<id>.jpg"). */
    suspend fun commit(staged: Staged): String? = withContext(Dispatchers.IO) {
        val name = "${UUID.randomUUID()}.jpg"
        val target = File(photoDir, name)
        if (staged.file.renameTo(target)) "$DIR/$name" else null
    }

    suspend fun discard(staged: Staged) = withContext(Dispatchers.IO) { staged.file.delete(); Unit }

    suspend fun delete(relativePath: String) = withContext(Dispatchers.IO) { absolute(relativePath).delete(); Unit }

    suspend fun exists(relativePath: String): Boolean = withContext(Dispatchers.IO) { absolute(relativePath).exists() }

    // ---- image processing ----

    private fun readOrientation(stream: InputStream): Int =
        runCatching {
            ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun encode(openStream: () -> InputStream, orientation: Int): Staged? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream().use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= MAX_EDGE && bounds.outHeight / (sample * 2) >= MAX_EDGE) sample *= 2
        val decoded = openStream().use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null

        var bitmap: Bitmap = decoded
        val matrix = orientationMatrix(orientation)
        if (matrix != null) {
            bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }
        val longest = max(bitmap.width, bitmap.height)
        if (longest > MAX_EDGE) {
            val scale = MAX_EDGE.toFloat() / longest
            bitmap = Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1), true)
        }

        val out = File(photoDir, ".staging-${UUID.randomUUID()}.jpg")
        return try {
            FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            Staged(out, sha256(out), bitmap.width, bitmap.height)
        } catch (t: Throwable) {
            out.delete()
            null
        }
    }

    private fun orientationMatrix(orientation: Int): Matrix? {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
            else -> return null
        }
        return m
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val DIR = "progress_photos"
        const val CAMERA_DIR = "camera"
        const val MAX_EDGE = 2048
        const val JPEG_QUALITY = 90
    }
}
