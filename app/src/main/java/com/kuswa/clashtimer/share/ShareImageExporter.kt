package com.kuswa.clashtimer.share

import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object ShareImageExporter {
    const val CCBUDDY_GITHUB_URL = "https://github.com/stewart-lhc/clash-timers"
    const val CCBUDDY_GITHUB_DISPLAY = "github.com/stewart-lhc/clash-timers"

    private const val CACHE_DIR_NAME = "share_cards"
    private const val MAX_CACHED_FILES = 10

    fun saveToCache(context: Context, bitmap: Bitmap, prefix: String): File {
        val dir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
        pruneOldFiles(dir, MAX_CACHED_FILES - 1)
        val safePrefix = prefix.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "card" }
        val file = File(dir, "${safePrefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.flush()
        }
        return file
    }

    fun shareImage(
        context: Context,
        bitmap: Bitmap,
        prefix: String,
        chooserTitle: String,
        captionText: String? = null,
    ): Result<Unit> = runCatching {
        val file = saveToCache(context, bitmap, prefix)
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (!captionText.isNullOrBlank()) {
                putExtra(Intent.EXTRA_TEXT, captionText)
            }
            clipData = ClipData.newRawUri(chooserTitle, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }

    fun saveToGallery(
        context: Context,
        bitmap: Bitmap,
        fileNamePrefix: String,
    ): Result<String> = runCatching {
        val safePrefix = fileNamePrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "ccbuddy" }
        val fileName = "${safePrefix}_${System.currentTimeMillis()}.png"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.applicationContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/CCBuddy")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to create MediaStore entry")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        error("Bitmap compression failed")
                    }
                    out.flush()
                } ?: error("Failed to open MediaStore OutputStream")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
            "Pictures/CCBuddy/$fileName"
        } else {
            val baseDir = context.applicationContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                ?: File(context.applicationContext.filesDir, "pictures")
            val dir = File(baseDir, "CCBuddy").apply { mkdirs() }
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    error("Bitmap compression failed")
                }
                out.flush()
            }
            outFile.absolutePath
        }
    }

    private fun pruneOldFiles(dir: File, keepCount: Int) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        if (files.size <= keepCount) return
        files.drop(keepCount).forEach { runCatching { it.delete() } }
    }
}
