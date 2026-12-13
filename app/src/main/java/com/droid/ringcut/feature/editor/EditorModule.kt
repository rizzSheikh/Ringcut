package com.droid.ringcut.feature.editor

import com.droid.ringcut.feature.editor.repository.AudioCutter
import com.droid.ringcut.feature.editor.repository.ExoPreview
import com.droid.ringcut.feature.editor.repository.MediaSongRepository
import com.droid.ringcut.feature.editor.repository.MediaStoreRingtoneRepository
import com.droid.ringcut.feature.editor.repository.Preview
import com.droid.ringcut.feature.editor.repository.RingtoneRepository
import com.droid.ringcut.feature.editor.repository.SongRepository
import com.droid.ringcut.feature.editor.repository.TransformerCutter
import com.droid.ringcut.feature.editor.viewmodel.EditorViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val editorModule = module {
    single<SongRepository> { MediaSongRepository(androidContext()) }
    single<AudioCutter> { TransformerCutter(androidContext()) }
    single<RingtoneRepository> { MediaStoreRingtoneRepository(androidContext()) }
    factory<Preview> { ExoPreview(androidContext()) }
    viewModel { EditorViewModel(get(), get(), get(), get(), get(), androidContext().cacheDir) }
}
