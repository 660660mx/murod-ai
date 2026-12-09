package com.murodai.app.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

/** Natijalarni galereyaga (Pictures/MurodAI, Movies/MurodAI) saqlaydi. Android 10+ da ruxsat talab qilinmaydi. */
object MediaSaver {
    suspend fun saveBitmap(context: Context, bmp: Bitmap, name: String): String = withContext(Dispatchers.IO) {
        save(context, "$name.jpg", "image/jpeg", Environment.DIRECTORY_PICTURES) { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
    }

    suspend fun saveFile(context: Context, file: File, name: String, mime: String): String = withContext(Dispatchers.IO) {
        val dir = if (mime.startsWith("video")) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        save(context, name, mime, dir) { out -> file.inputStream().use { it.copyTo(out) } }
    }

    private fun save(context: Context, displayName: String, mime: String, dir: String, write: (OutputStream) -> Unit): String {
        if (Build.VERSION.SDK_INT >= 29) {
            val collection: Uri = when {
                mime.startsWith("video") -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                else -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$dir/MurodAI")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(collection, values) ?: throw IllegalStateException("Galereyaga yozib bo'lmadi")
            try {
                resolver.openOutputStream(uri)?.use(write) ?: throw IllegalStateException("Fayl ochilmadi")
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            }
            return "Galereya: $dir/MurodAI/$displayName"
        } else {
            val folder = File(context.getExternalFilesDir(dir), "MurodAI").apply { mkdirs() }
            val f = File(folder, displayName)
            f.outputStream().use(write)
            return f.absolutePath
        }
    }
}
