package com.droid.ringcut.feature.editor.viewmodel

import com.droid.ringcut.feature.editor.models.SaveOutcome
import com.droid.ringcut.feature.editor.models.Song
import com.droid.ringcut.feature.editor.repository.ExportNotifier
import com.droid.ringcut.feature.editor.repository.AudioCutter
import com.droid.ringcut.feature.editor.repository.LoadResult
import com.droid.ringcut.feature.editor.repository.Preview
import com.droid.ringcut.feature.editor.repository.RingtoneRepository
import com.droid.ringcut.feature.editor.repository.Saved
import com.droid.ringcut.feature.editor.repository.SongRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

fun song(durationMs: Long = 225_000) = Song("content://song", "My Song.mp3", durationMs, listOf(1f))

class FakeSongs(var result: LoadResult = LoadResult.Loaded(song())) : SongRepository {
    /** When set, load() waits for it. */
    var gate: CompletableDeferred<Unit>? = null
    val released = mutableListOf<String>()

    override suspend fun load(uri: String, onProgress: (Int) -> Unit): LoadResult {
        gate?.await()
        return result
    }

    override fun release(uri: String) {
        released += uri
    }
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

    /** When set, setRingtone() waits for it. */
    var gate: CompletableDeferred<Unit>? = null

    /** Run as save() is about to return. */
    var onSaved: () -> Unit = {}

    override suspend fun save(source: File, name: String): Saved {
        saved += name
        onSaved()
        return Saved("content://saved/${saved.size}", "$name.m4a", 30_000)
    }

    override fun canSetRingtone() = allowed

    override suspend fun setRingtone(uri: String): Boolean {
        gate?.await()
        set += uri
        return true
    }
}

class FakePreview : Preview {
    override val errors = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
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

class FakeNotifier : ExportNotifier {
    val shown = mutableListOf<String>()

    override fun progress(percent: Int) {
        shown += "progress $percent"
    }

    override fun done(fileName: String, outcome: SaveOutcome) {
        shown += "done $fileName $outcome"
    }

    override fun failed() {
        shown += "failed"
    }

    override fun clear() {
        shown += "clear"
    }
}
