package com.droid.ringcut.di

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.verify
import java.io.File

class AppModuleTest {
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun every_dependency_can_be_resolved() {
        module { includes(appModules) }
            .verify(extraTypes = listOf(SavedStateHandle::class, Context::class, File::class))
    }
}
