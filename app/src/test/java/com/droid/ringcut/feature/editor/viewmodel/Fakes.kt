package com.droid.ringcut.feature.editor.viewmodel

import com.droid.ringcut.feature.editor.models.Song
import com.droid.ringcut.feature.editor.repository.AudioCutter
import com.droid.ringcut.feature.editor.repository.LoadResult
import com.droid.ringcut.feature.editor.repository.Preview
import com.droid.ringcut.feature.editor.repository.RingtoneRepository
import com.droid.ringcut.feature.editor.repository.Saved
import com.droid.ringcut.feature.editor.repository.SongRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

fun song(durationMs: Long = 225_000) = Song("content://song", "My Song.mp3", durationMs, listOf(1f))

class FakeSongs(var result: LoadResult = LoadResult.Loaded(song())) : SongRepository {
    override suspend fun load(uri: String, onProgress: (Int) -> Unit) = result
}

class FakeCutter : AudioCutter {
    val cuts = mutableListOf<Pair<Long, Long>>()
    val files = mutableListOf<File>()

    /** When set, cut() waits for it. */
    var gate: CompletableDeferred<Unit>? = null
    var fails = false

    override suspend fun cut(uri: String, startMs: Long, endMs: Long, out: File, onProgress: (Int) -> Unit) {
        cuts += startMs to endMs
        files += out
        gate?.await()
        if (fails) error("cut failed")
    }
}

class FakeRingtones : RingtoneRepository {
    val saved = mutableListOf<String>()
    val set = mutableListOf<String>()
    var allowed = true

    override suspend fun save(source: File, name: String): Saved {
        saved += name
        return Saved("content://saved/${saved.size}", "$name.m4a", 30_000)
    }

    override fun canSetRingtone() = allowed

    override suspend fun setRingtone(uri: String): Boolean {
        set += uri
        return true
    }
}

class FakePreview : Preview {
    override val isPlaying = MutableStateFlow(false)
    var played: Pair<Long, Long>? = null
    var released = false

    override fun play(uri: String, startMs: Long, endMs: Long) {
        played = startMs to endMs
        isPlaying.value = true
    }

    override fun positionMs() = 1_000L

    override fun stop() {
        isPlaying.value = false
    }

    override fun release() {
        released = true
    }
}
