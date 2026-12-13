package com.droid.ringcut.feature.editor.viewmodel

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import androidx.lifecycle.ViewModelStore
import com.droid.ringcut.feature.editor.models.OpenError
import com.droid.ringcut.feature.editor.models.SaveOutcome
import com.droid.ringcut.feature.editor.repository.LoadResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class EditorViewModelTest {
    @get:Rule
    val cache = TemporaryFolder()

    private val songs = FakeSongs()
    private val cutter = FakeCutter()
    private val ringtones = FakeRingtones()
    private val preview = FakePreview()
    private val notifier = FakeNotifier()
    private val handle = SavedStateHandle(mapOf("uri" to "content://song"))
    private val events = mutableListOf<EditorUiEvent>()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        handle: SavedStateHandle = this@EditorViewModelTest.handle,
        io: CoroutineDispatcher = UnconfinedTestDispatcher(testScheduler),
    ): EditorViewModel {
        val viewModel = EditorViewModel(
            handle, songs, cutter, ringtones, preview, notifier, cache.root, "%s ringtone",
            io = io,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.toList(events) }
        return viewModel
    }

    private fun done(outcome: SaveOutcome) = EditorUiEvent.Done("My Song ringtone.m4a", 30_000, outcome)

    @Test
    fun save_notifies_progress_then_done() = runTest {
        viewModel().onAction(EditorUiAction.Save)
        advanceUntilIdle()
        assertEquals(listOf("progress 0", "done My Song ringtone.m4a Saved"), notifier.shown)
    }

    @Test
    fun failed_save_notifies_failure() = runTest {
        cutter.fails = true
        viewModel().onAction(EditorUiAction.Save)
        advanceUntilIdle()
        assertEquals(listOf("progress 0", "failed"), notifier.shown)
    }

    @Test
    fun cancelled_save_clears_the_notification() = runTest {
        cutter.gate = CompletableDeferred()
        val viewModel = viewModel()
        viewModel.onAction(EditorUiAction.Save)
        viewModel.onAction(EditorUiAction.Cancel)
        advanceUntilIdle()
        assertEquals(listOf("progress 0", "clear"), notifier.shown)
    }

    @Test
    fun load_sets_default_selection_and_name() = runTest {
        val state = viewModel().state.value
        assertEquals("My Song.mp3", state.songName)
        assertEquals(225_000L, state.durationMs)
        assertEquals(0L, state.startMs)
        assertEquals(30_000L, state.endMs)
        assertEquals("My Song ringtone", state.name)
        assertNull(state.loadingPercent)
    }

    @Test
    fun unreadable_song_emits_OpenFailed() = runTest {
        songs.result = LoadResult.CantOpen
        viewModel()
        assertEquals(listOf(EditorUiEvent.OpenFailed(OpenError.CantOpen)), events)
    }

    @Test
    fun empty_and_too_large_songs_say_so() = runTest {
        songs.result = LoadResult.Empty
        viewModel()
        songs.result = LoadResult.TooLarge
        viewModel()
        assertEquals(
            listOf(EditorUiEvent.OpenFailed(OpenError.Empty), EditorUiEvent.OpenFailed(OpenError.TooLarge)),
            events,
        )
    }

    @Test
    fun under_one_second_emits_OpenFailed_tooShort() = runTest {
        songs.result = LoadResult.Loaded(song(999))
        viewModel()
        assertEquals(listOf(EditorUiEvent.OpenFailed(OpenError.TooShort)), events)
    }

    @Test
    fun start_and_end_actions_apply_limits() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(EditorUiAction.EndChanged(100_000))
        assertEquals(60_000L, viewModel.state.value.startMs)
        viewModel.onAction(EditorUiAction.StartChanged(999_000))
        assertEquals(224_000L, viewModel.state.value.startMs)
        assertEquals(225_000L, viewModel.state.value.endMs)
    }

    @Test
    fun togglePlay_plays_selection_and_change_stops_it() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(EditorUiAction.TogglePlay)
        runCurrent()
        assertEquals(0L to 30_000L, preview.played)
        assertTrue(viewModel.state.value.isPlaying)
        assertEquals(1_000L, viewModel.state.value.playheadMs)

        viewModel.onAction(EditorUiAction.StartChanged(100))
        runCurrent()
        assertFalse(viewModel.state.value.isPlaying)
        assertNull(viewModel.state.value.playheadMs)
    }

    @Test
    fun save_emits_Done_not_ringtone() = runTest {
        viewModel().onAction(EditorUiAction.Save)
        assertEquals(listOf(done(SaveOutcome.Saved)), events)
        assertEquals(listOf(0L to 30_000L), cutter.cuts)
        assertTrue(ringtones.set.isEmpty())
        assertFalse(cutter.files.single().exists())
    }

    @Test
    fun setAsRingtone_with_permission_emits_Done_ringtone() = runTest {
        viewModel().onAction(EditorUiAction.SetAsRingtone)
        assertEquals(listOf(done(SaveOutcome.RingtoneSet)), events)
        assertEquals(listOf("content://saved/1"), ringtones.set)
    }

    @Test
    fun setAsRingtone_without_permission_saves_then_asks() = runTest {
        ringtones.allowed = false
        val viewModel = viewModel()
        viewModel.onAction(EditorUiAction.SetAsRingtone)
        assertTrue(viewModel.state.value.askPermission)
        assertEquals(1, ringtones.saved.size)
        assertTrue(events.isEmpty())
    }

    @Test
    fun granted_on_return_sets_without_saving_twice() = runTest {
        ringtones.allowed = false
        val viewModel = viewModel()
        viewModel.onAction(EditorUiAction.SetAsRingtone)
        viewModel.onAction(EditorUiAction.OpenSettings)
        assertFalse(viewModel.state.value.askPermission)
        ringtones.allowed = true
        viewModel.returnedFromSettings()
        viewModel.returnedFromSettings()

        assertEquals(listOf(EditorUiEvent.OpenSettings, done(SaveOutcome.RingtoneSet)), events)
        assertEquals(1, ringtones.saved.size)
    }

    @Test
    fun refused_on_return_emits_Done_not_set() = runTest {
        ringtones.allowed = false
        val viewModel = viewModel()
        viewModel.onAction(EditorUiAction.SetAsRingtone)
        viewModel.onAction(EditorUiAction.OpenSettings)
        viewModel.returnedFromSettings()
        assertEquals(done(SaveOutcome.NotSet), events.last())
    }

    @Test
    fun notNow_emits_Done_not_set() = runTest {
        ringtones.allowed = false
        val viewModel = viewModel()
        viewModel.onAction(EditorUiAction.SetAsRingtone)
        viewModel.onAction(EditorUiAction.NotNow)
        assertEquals(listOf<EditorUiEvent>(done(SaveOutcome.NotSet)), events)
    }

    @Test
    fun failed_save_keeps_selection_and_TryAgain_repeats_it() = runTest {
        cutter.fails = true
        val viewModel = viewModel()
        viewModel.onAction(EditorUiAction.StartChanged(5_000))
        viewModel.onAction(EditorUiAction.SetAsRingtone)
        assertEquals(EditorError.SaveFailed, viewModel.state.value.error)
        assertEquals(5_000L, viewModel.state.value.startMs)
        assertNull(viewModel.state.value.savingPercent)
        assertFalse(cutter.files.single().exists())

        cutter.fails = false
        viewModel.onAction(EditorUiAction.TryAgain)
        assertEquals(done(SaveOutcome.RingtoneSet), events.single())
    }

    @Test
    fun back_from_an_error_returns_to_trim() = runTest {
        cutter.fails = true
        val viewModel = viewModel()
        viewModel.onAction(EditorUiAction.Save)
        viewModel.onAction(EditorUiAction.Back)
        assertNull(viewModel.state.value.error)
        assertTrue(events.isEmpty())
        viewModel.onAction(EditorUiAction.Back)
        assertEquals(listOf<EditorUiEvent>(EditorUiEvent.Leave), events)
    }

    @Test
    fun refused_storage_shows_the_storage_screen() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(EditorUiAction.StorageRefused)
        assertEquals(EditorError.StorageDenied, viewModel.state.value.error)
        viewModel.onAction(EditorUiAction.Save)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun cancel_returns_to_editor_and_deletes_cache_file() = runTest {
        cutter.gate = CompletableDeferred()
        val viewModel = viewModel()
        viewModel.onAction(EditorUiAction.Save)
        assertEquals(0, viewModel.state.value.savingPercent)
        viewModel.onAction(EditorUiAction.Cancel)

        assertNull(viewModel.state.value.savingPercent)
        assertNull(viewModel.state.value.error)
        assertFalse(cutter.files.single().exists())
        assertTrue(ringtones.saved.isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun back_while_saving_cancels_before_leaving() = runTest {
        cutter.gate = CompletableDeferred()
        val viewModel = viewModel()
        viewModel.onAction(EditorUiAction.Save)
        viewModel.onAction(EditorUiAction.Back)
        assertNull(viewModel.state.value.savingPercent)
        assertTrue(events.isEmpty())
    }

    @Test
    fun double_save_saves_once() = runTest {
        cutter.gate = CompletableDeferred()
        val viewModel = viewModel()
        viewModel.onAction(EditorUiAction.Save)
        viewModel.onAction(EditorUiAction.Save)
        cutter.gate!!.complete(Unit)
        viewModel.onAction(EditorUiAction.Save)

        assertEquals(1, ringtones.saved.size)
        assertEquals(1, events.size)
    }

    @Test
    fun empty_name_saves_with_default() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(EditorUiAction.NameChanged(" /?* "))
        viewModel.onAction(EditorUiAction.Save)
        assertEquals(listOf("My Song ringtone"), ringtones.saved)
    }

    @Test
    fun restored_handle_keeps_selection_and_name() = runTest {
        val first = viewModel()
        first.onAction(EditorUiAction.EndChanged(20_000))
        first.onAction(EditorUiAction.StartChanged(5_000))
        first.onAction(EditorUiAction.NameChanged("Mine"))

        val state = viewModel().state.value
        assertEquals(5_000L, state.startMs)
        assertEquals(20_000L, state.endMs)
        assertEquals("Mine", state.name)
    }

    @Test
    fun restored_pending_permission_then_granted_sets_ringtone() = runTest {
        ringtones.allowed = false
        val first = viewModel()
        first.onAction(EditorUiAction.SetAsRingtone)
        first.onAction(EditorUiAction.OpenSettings)
        events.clear()

        ringtones.allowed = true
        viewModel().returnedFromSettings()

        assertEquals(listOf<EditorUiEvent>(done(SaveOutcome.RingtoneSet)), events)
        assertEquals(1, ringtones.saved.size)
    }

    @Test
    fun restored_before_opening_settings_asks_again() = runTest {
        ringtones.allowed = false
        viewModel().onAction(EditorUiAction.SetAsRingtone)
        assertTrue(viewModel().state.value.askPermission)
    }

    @Test
    fun unreadable_song_and_settings_answer_together_report_once() = runTest {
        ringtones.allowed = false
        val first = viewModel()
        first.onAction(EditorUiAction.SetAsRingtone)
        first.onAction(EditorUiAction.OpenSettings)
        events.clear()

        // The process died in Settings and the song cannot be read any more.
        ringtones.allowed = true
        ringtones.gate = CompletableDeferred()
        songs.result = LoadResult.CantOpen
        songs.gate = CompletableDeferred()
        val restored = viewModel()
        restored.returnedFromSettings()
        songs.gate!!.complete(Unit)
        ringtones.gate!!.complete(Unit)

        assertEquals(listOf<EditorUiEvent>(done(SaveOutcome.RingtoneSet)), events)
    }

    @Test
    fun cancel_as_the_save_completes_still_reports_the_file() = runTest {
        // Its own dispatcher, so deleting the temp file really changes thread.
        val viewModel = viewModel(io = StandardTestDispatcher(testScheduler))
        ringtones.onSaved = { viewModel.onAction(EditorUiAction.Cancel) }
        viewModel.onAction(EditorUiAction.Save)
        advanceUntilIdle()

        assertEquals(listOf<EditorUiEvent>(done(SaveOutcome.Saved)), events)
        assertFalse(cutter.files.single().exists())
    }

    @Test
    fun a_preview_that_cannot_play_says_so() = runTest {
        viewModel()
        preview.errors.tryEmit(Unit)
        assertEquals(listOf<EditorUiEvent>(EditorUiEvent.PreviewFailed), events)
    }

    @Test
    fun leaving_the_editor_gives_up_access_to_the_song() = runTest {
        val store = ViewModelStore()
        store.put("editor", viewModel())
        store.clear()

        assertEquals(listOf("content://song"), songs.released)
        assertTrue(preview.released)
    }
}
