package com.droid.ringcut.feature.editor

import com.droid.ringcut.R
import com.droid.ringcut.feature.editor.repository.AudioCutter
import com.droid.ringcut.feature.editor.repository.ExoPreview
import com.droid.ringcut.feature.editor.repository.ExportNotifier
import com.droid.ringcut.feature.editor.repository.MediaSongRepository
import com.droid.ringcut.feature.editor.repository.MediaStoreRingtoneRepository
import com.droid.ringcut.feature.editor.repository.Preview
import com.droid.ringcut.feature.editor.repository.RingtoneRepository
import com.droid.ringcut.feature.editor.repository.SongRepository
import com.droid.ringcut.feature.editor.repository.SystemExportNotifier
import com.droid.ringcut.feature.editor.repository.TransformerCutter
import com.droid.ringcut.feature.editor.viewmodel.EditorViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val editorModule = module {
    single<SongRepository> { MediaSongRepository(androidContext()) }
    single<AudioCutter> { TransformerCutter(androidContext()) }
    single<RingtoneRepository> { MediaStoreRingtoneRepository(androidContext()) }
    single<ExportNotifier> { SystemExportNotifier(androidContext()) }
    factory<Preview> { ExoPreview(androidContext()) }
    viewModel {
        EditorViewModel(
            handle = get(),
            songs = get(),
            cutter = get(),
            ringtones = get(),
            preview = get(),
            notifier = get(),
            cacheDir = androidContext().cacheDir,
            namePattern = androidContext().getString(R.string.default_ringtone_name),
        )
    }
}
