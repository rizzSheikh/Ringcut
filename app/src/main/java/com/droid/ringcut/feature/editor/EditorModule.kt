package com.droid.ringcut.feature.editor

import com.droid.ringcut.feature.editor.viewmodel.EditorViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val editorModule = module {
    viewModelOf(::EditorViewModel)
}
