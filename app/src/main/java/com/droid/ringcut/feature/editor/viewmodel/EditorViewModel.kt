package com.droid.ringcut.feature.editor.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.droid.ringcut.feature.editor.models.OpenError
import com.droid.ringcut.feature.editor.models.SaveOutcome
import com.droid.ringcut.feature.editor.models.Selection
import com.droid.ringcut.feature.editor.models.Song
import com.droid.ringcut.feature.editor.models.cleanName
import com.droid.ringcut.feature.editor.models.defaultName
import com.droid.ringcut.feature.editor.repository.AudioCutter
import com.droid.ringcut.feature.editor.repository.ExportNotifier
import com.droid.ringcut.feature.editor.repository.LoadResult
import com.droid.ringcut.feature.editor.repository.Preview
import com.droid.ringcut.feature.editor.repository.RingtoneRepository
import com.droid.ringcut.feature.editor.repository.Saved
import com.droid.ringcut.feature.editor.repository.SongRepository
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Saved across process death. "uri" is the navigation argument.
private const val URI = "uri"
private const val START = "start"
private const val END = "end"
private const val NAME = "name"
private const val SET_REQUESTED = "setRequested"
private const val PENDING_URI = "pendingUri"
private const val PENDING_FILE = "pendingFile"
private const val PENDING_MS = "pendingMs"
private const val IN_SETTINGS = "inSettings"

private const val PLAYHEAD_MS = 50L

class EditorViewModel(
    private val handle: SavedStateHandle,
    private val songs: SongRepository,
    private val cutter: AudioCutter,
    private val ringtones: RingtoneRepository,
    private val preview: Preview,
    private val notifier: ExportNotifier,
    private val cacheDir: File,
    /** "%s ringtone", from strings.xml. */
    private val namePattern: String,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val uri: String = checkNotNull(handle[URI])

    private val _state = MutableStateFlow(EditorUiState(loadingPercent = 0))
    val state = _state.asStateFlow()

    private val _events = Channel<EditorUiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var song: Song? = null
    private var selection: Selection? = null
    private var saveJob: Job? = null
    private var settingJob: Job? = null
    private var finished = false
    private val loadJob: Job

    /** A file that is saved and waiting for the "Modify system settings" answer. */
    private val pending: Saved?
        get() {
            val savedUri = handle.get<String>(PENDING_URI) ?: return null
            return Saved(savedUri, checkNotNull(handle[PENDING_FILE]), checkNotNull(handle[PENDING_MS]))
        }

    init {
        if (pending != null && handle.get<Boolean>(IN_SETTINGS) != true) {
            _state.update { it.copy(askPermission = true) }
        }
        loadJob = viewModelScope.launch { load() }
        viewModelScope.launch { followPreview() }
        viewModelScope.launch { preview.errors.collect { _events.trySend(EditorUiEvent.PreviewFailed) } }
    }

    fun onAction(a: EditorUiAction) {
        when (a) {
            is EditorUiAction.StartChanged -> select { it.withStart(a.ms) }
            is EditorUiAction.EndChanged -> select { it.withEnd(a.ms) }
            is EditorUiAction.NameChanged -> {
                handle[NAME] = a.name
                _state.update { it.copy(name = a.name) }
            }
            EditorUiAction.TogglePlay -> togglePlay()
            EditorUiAction.Save -> save(setRingtone = false)
            EditorUiAction.SetAsRingtone -> save(setRingtone = true)
            EditorUiAction.TryAgain -> save(setRingtone = handle[SET_REQUESTED] ?: false)
            EditorUiAction.BackToTrim -> _state.update { it.copy(error = null) }
            EditorUiAction.StorageRefused -> _state.update { it.copy(error = EditorError.StorageDenied) }
            EditorUiAction.AllowAccess -> Unit // The Route asks for the permission.
            EditorUiAction.Cancel -> cancel()
            EditorUiAction.NotNow -> pending?.let { finish(it, SaveOutcome.NotSet) }
            EditorUiAction.OpenSettings -> if (pending != null) {
                handle[IN_SETTINGS] = true
                _state.update { it.copy(askPermission = false) }
                _events.trySend(EditorUiEvent.OpenSettings)
            }
            EditorUiAction.Back -> back()
        }
    }

    /** Back from the "Modify system settings" screen, whatever the user did there. */
    fun returnedFromSettings() {
        val saved = pending ?: return
        if (settingJob?.isActive == true) return
        settingJob = viewModelScope.launch { finish(saved, ringtoneOutcome(saved)) }
    }

    private suspend fun load() {
        val result = songs.load(uri) { percent -> _state.update { it.copy(loadingPercent = percent) } }
        val loaded = (result as? LoadResult.Loaded)?.song
        val default = loaded?.let { Selection.default(it.durationMs) }
        if (loaded == null || default == null) {
            val error = when (result) {
                LoadResult.CantOpen -> OpenError.CantOpen
                LoadResult.Empty -> OpenError.Empty
                LoadResult.TooLarge -> OpenError.TooLarge
                is LoadResult.Loaded -> OpenError.TooShort
            }
            // The settings answer reports the saved file itself.
            if (finished || settingJob?.isActive == true) return
            // A file already saved is still reported, even if the song is now unreadable.
            pending?.let { finish(it, SaveOutcome.NotSet) } ?: _events.trySend(EditorUiEvent.OpenFailed(error))
            return
        }
        val restored = default
            .withEnd(handle[END] ?: default.endMs)
            .withStart(handle[START] ?: default.startMs)
        song = loaded
        selection = restored
        _state.update {
            it.copy(
                songName = loaded.name,
                durationMs = loaded.durationMs,
                peaks = loaded.peaks,
                startMs = restored.startMs,
                endMs = restored.endMs,
                name = handle[NAME] ?: defaultName(loaded.name, namePattern),
                loadingPercent = null,
            )
        }
    }

    private suspend fun followPreview() {
        preview.isPlaying.collectLatest { playing ->
            _state.update { it.copy(isPlaying = playing, playheadMs = null) }
            while (playing) {
                _state.update { it.copy(playheadMs = preview.positionMs().coerceIn(it.startMs, it.endMs)) }
                delay(PLAYHEAD_MS)
            }
        }
    }

    private fun select(change: (Selection) -> Selection) {
        val next = change(selection ?: return)
        if (next == selection) return
        selection = next
        handle[START] = next.startMs
        handle[END] = next.endMs
        preview.stop()
        _state.update { it.copy(startMs = next.startMs, endMs = next.endMs) }
    }

    private fun togglePlay() {
        val selection = selection ?: return
        if (preview.isPlaying.value) preview.stop() else preview.play(uri, selection.startMs, selection.endMs)
    }

    private fun save(setRingtone: Boolean) {
        val song = song ?: return
        val selection = selection ?: return
        if (finished || pending != null || saveJob?.isActive == true) return
        handle[SET_REQUESTED] = setRingtone
        preview.stop()
        _state.update { it.copy(savingPercent = 0, error = null) }
        val byDefault = cleanName(defaultName(song.name, namePattern), fallback = namePattern.format("").trim())
        val name = cleanName(state.value.name, fallback = byDefault)
        notifier.progress(0)
        saveJob = viewModelScope.launch {
            val saved = try {
                val temp = withContext(io) { File.createTempFile("cut", ".m4a", cacheDir) }
                try {
                    cutter.cut(uri, selection.startMs, selection.endMs, temp) { percent ->
                        _state.update { it.copy(savingPercent = percent) }
                        notifier.progress(percent)
                    }
                    ringtones.save(temp, name)
                } finally {
                    // Not waited for: a Cancel landing during a wait would lose the file just saved.
                    viewModelScope.launch(NonCancellable + io) { temp.delete() }
                }
            } catch (e: CancellationException) {
                // Cancel, or the screen is gone.
                notifier.clear()
                throw e
            } catch (e: Exception) {
                notifier.failed()
                _state.update { it.copy(savingPercent = null, error = EditorError.SaveFailed) }
                return@launch
            }
            when {
                !setRingtone -> finish(saved, SaveOutcome.Saved)
                // The file is saved by now, so a late Cancel must not leave it unreported.
                ringtones.canSetRingtone() -> withContext(NonCancellable) { finish(saved, ringtoneOutcome(saved)) }
                else -> {
                    notifier.done(saved.fileName, SaveOutcome.NotSet)
                    handle[PENDING_URI] = saved.uri
                    handle[PENDING_FILE] = saved.fileName
                    handle[PENDING_MS] = saved.durationMs
                    _state.update { it.copy(savingPercent = null, askPermission = true) }
                }
            }
        }
    }

    private suspend fun ringtoneOutcome(saved: Saved) =
        if (ringtones.canSetRingtone() && ringtones.setRingtone(saved.uri)) SaveOutcome.RingtoneSet else SaveOutcome.NotSet

    private fun finish(saved: Saved, outcome: SaveOutcome) {
        if (finished) return
        finished = true
        notifier.done(saved.fileName, outcome)
        handle.remove<String>(PENDING_URI)
        handle[IN_SETTINGS] = false
        _state.update { it.copy(askPermission = false) }
        _events.trySend(EditorUiEvent.Done(saved.fileName, saved.durationMs, outcome))
    }

    private fun cancel() {
        if (loadJob.isActive) {
            loadJob.cancel()
            _events.trySend(EditorUiEvent.Leave)
        } else if (saveJob?.isActive == true) {
            saveJob?.cancel()
            _state.update { it.copy(savingPercent = null) }
        }
    }

    private fun back() {
        when {
            loadJob.isActive || saveJob?.isActive == true -> cancel()
            state.value.error != null -> _state.update { it.copy(error = null) }
            else -> {
                preview.stop()
                _events.trySend(EditorUiEvent.Leave)
            }
        }
    }

    override fun onCleared() {
        preview.release()
        songs.release(uri)
    }
}
