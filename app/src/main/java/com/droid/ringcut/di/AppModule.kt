package com.droid.ringcut.di

import com.droid.ringcut.feature.editor.editorModule
import org.koin.core.module.Module

/** Every feature's Koin module. */
val appModules: List<Module> = listOf(editorModule)
