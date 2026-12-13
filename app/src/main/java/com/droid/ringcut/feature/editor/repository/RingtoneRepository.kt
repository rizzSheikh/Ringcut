package com.droid.ringcut.feature.editor.repository

import android.content.ContentValues
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.MediaStore.Audio.Media
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.annotation.RequiresApi
import com.droid.ringcut.feature.editor.models.uniqueName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.OutputStream
import kotlin.coroutines.coroutineContext

private const val MIME = "audio/mp4"
private const val MAX_SAVED_MS = 40_100L

data class Saved(val uri: String, val fileName: String, val durationMs: Long)

interface RingtoneRepository {
    /** Copies [source] to Ringtones/ as [name].m4a, or a numbered name. Throws and leaves nothing on failure. */
    suspend fun save(source: File, name: String): Saved
    fun canSetRingtone(): Boolean

    /** True only if the phone's ringtone is now [uri]. */
    suspend fun setRingtone(uri: String): Boolean
}

class MediaStoreRingtoneRepository(private val context: Context) : RingtoneRepository {
    private val resolver = context.contentResolver

    override suspend fun save(source: File, name: String): Saved {
        var saved: Saved? = null
        try {
            return withContext(Dispatchers.IO) {
                val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    savePending(source, name)
                } else {
                    saveToFile(source, name)
                }
                result.also { saved = it }
            }
        } catch (e: CancellationException) {
            // Cancelled after the file was published but before the caller got it.
            saved?.let { withContext(NonCancellable + Dispatchers.IO) { resolver.delete(Uri.parse(it.uri), null, null) } }
            throw e
        }
    }

    override fun canSetRingtone(): Boolean = Settings.System.canWrite(context)

    override suspend fun setRingtone(uri: String): Boolean = withContext(Dispatchers.IO) { set(uri) }

    private fun set(uri: String): Boolean = runCatching {
        val wanted = Uri.parse(uri)
        RingtoneManager.setActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE, wanted)
        // The stored uri gains a title and may name the volume differently; the id identifies the row.
        val actual = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE)
        actual?.authority == wanted.authority && actual?.lastPathSegment == wanted.lastPathSegment
    }.getOrDefault(false)

    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun savePending(source: File, name: String): Saved {
        val values = values(name, "$name.m4a").apply {
            put(Media.RELATIVE_PATH, "${Environment.DIRECTORY_RINGTONES}/")
            put(Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
            ?: throw IOException("MediaStore refused the new file")
        try {
            resolver.openOutputStream(uri)!!.use { copy(source, it) }
            val durationMs = verify(uri)
            publish(uri, name)
            return Saved(uri.toString(), displayName(uri) ?: "$name.m4a", durationMs)
        } catch (t: Throwable) {
            withContext(NonCancellable) { resolver.delete(uri, null, null) }
            throw t
        }
    }

    /** MediaStore numbers a taken name itself, but gives up after about 32; then a time stamp is added. */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun publish(uri: Uri, name: String) {
        val values = ContentValues().apply { put(Media.IS_PENDING, 0) }
        if (runCatching { resolver.update(uri, values, null, null) }.isSuccess) return
        values.put(Media.DISPLAY_NAME, "$name ${System.currentTimeMillis()}.m4a")
        resolver.update(uri, values, null, null)
    }

    // API 24–28: the file is written directly and then listed in MediaStore.
    @Suppress("DEPRECATION")
    private suspend fun saveToFile(source: File, name: String): Saved {
        val folder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_RINGTONES)
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("No Ringtones folder")
        val target = File(folder, uniqueName(name, folder.list().orEmpty().toSet()))
        if (!target.createNewFile()) throw IOException("${target.name} already exists")
        var uri: Uri? = null
        try {
            target.outputStream().use { copy(source, it) }
            val durationMs = verify(Uri.fromFile(target))
            val values = values(name, target.name).apply { put(Media.DATA, target.absolutePath) }
            uri = resolver.insert(MediaStore.Audio.Media.getContentUriForPath(target.absolutePath)!!, values)
                ?: throw IOException("MediaStore refused the new file")
            return Saved(uri.toString(), target.name, durationMs)
        } catch (t: Throwable) {
            withContext(NonCancellable) {
                uri?.let { resolver.delete(it, null, null) }
                target.delete()
            }
            throw t
        }
    }

    private fun values(title: String, fileName: String) = ContentValues().apply {
        put(Media.DISPLAY_NAME, fileName)
        put(Media.TITLE, title)
        put(Media.MIME_TYPE, MIME)
        put(Media.IS_RINGTONE, 1)
    }

    private suspend fun copy(source: File, out: OutputStream) {
        source.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                coroutineContext.ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                out.write(buffer, 0, read)
            }
        }
    }

    /** The saved audio's length; throws if it is not a playable clip of at most 40.1 s. */
    private fun verify(uri: Uri): Long {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            check(extractor.trackCount > 0) { "Saved file has no audio" }
            val durationMs = extractor.getTrackFormat(0).getLong(MediaFormat.KEY_DURATION) / 1000
            check(durationMs in 1..MAX_SAVED_MS) { "Saved file is $durationMs ms long" }
            return durationMs
        } finally {
            extractor.release()
        }
    }

    private fun displayName(uri: Uri): String? =
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
}
