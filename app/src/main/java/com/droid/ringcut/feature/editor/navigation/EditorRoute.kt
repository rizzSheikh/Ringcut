package com.droid.ringcut.feature.editor.navigation

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droid.ringcut.R
import com.droid.ringcut.feature.editor.models.OpenError
import com.droid.ringcut.feature.editor.models.SaveOutcome
import com.droid.ringcut.feature.editor.ui.EditorScreen
import com.droid.ringcut.feature.editor.viewmodel.EditorUiAction
import com.droid.ringcut.feature.editor.viewmodel.EditorUiEvent
import com.droid.ringcut.feature.editor.viewmodel.EditorViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
internal fun EditorRoute(
    uri: String,
    onDone: (fileName: String, durationMs: Long, outcome: SaveOutcome) -> Unit,
    onOpenFailed: (OpenError) -> Unit,
    onBack: () -> Unit,
    viewModel: EditorViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val done by rememberUpdatedState(onDone)
    val openFailed by rememberUpdatedState(onOpenFailed)
    val back by rememberUpdatedState(onBack)
    val context = LocalContext.current
    val settings = rememberLauncherForActivityResult(StartActivityForResult()) { viewModel.returnedFromSettings() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is EditorUiEvent.Done -> done(event.fileName, event.durationMs, event.outcome)
                is EditorUiEvent.OpenFailed -> openFailed(event.error)
                EditorUiEvent.OpenSettings -> try {
                    settings.launch(
                        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")),
                    )
                } catch (e: ActivityNotFoundException) {
                    viewModel.returnedFromSettings()
                }
                EditorUiEvent.Leave -> back()
                EditorUiEvent.PreviewFailed ->
                    Toast.makeText(context, R.string.preview_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }
    // Keeps the song readable if the app is recreated after its process died.
    LaunchedEffect(uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    // Before Android 10, saving needs the storage permission.
    var setAfterGrant by rememberSaveable { mutableStateOf(false) }
    var askedAgain by rememberSaveable { mutableStateOf(false) }
    val activity = LocalActivity.current
    val storage = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        // "Allow access" refused without a dialog: only the app's settings page can grant it now.
        if (!granted && askedAgain &&
            activity?.shouldShowRequestPermissionRationale(Manifest.permission.WRITE_EXTERNAL_STORAGE) == false
        ) {
            val page = Uri.parse("package:${context.packageName}")
            runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, page)) }
        }
        viewModel.onAction(
            when {
                !granted -> EditorUiAction.StorageRefused
                setAfterGrant -> EditorUiAction.SetAsRingtone
                else -> EditorUiAction.Save
            },
        )
    }
    // Asked once per save; the save goes ahead whatever the answer.
    val notifications = rememberLauncherForActivityResult(RequestPermission()) {
        viewModel.onAction(if (setAfterGrant) EditorUiAction.SetAsRingtone else EditorUiAction.Save)
    }
    fun onAction(action: EditorUiAction) {
        val saves = action == EditorUiAction.Save || action == EditorUiAction.SetAsRingtone
        when {
            saves && needsStoragePermission(context) -> {
                setAfterGrant = action == EditorUiAction.SetAsRingtone
                askedAgain = false
                storage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
            saves && needsNotificationPermission(context) -> {
                setAfterGrant = action == EditorUiAction.SetAsRingtone
                notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            action == EditorUiAction.AllowAccess -> {
                askedAgain = true
                storage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
            else -> viewModel.onAction(action)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (viewModel.state.value.isPlaying) viewModel.onAction(EditorUiAction.TogglePlay)
    }
    BackHandler { viewModel.onAction(EditorUiAction.Back) }
    EditorScreen(state = state, onAction = ::onAction)
}

private fun needsStoragePermission(context: Context) =
    Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
        context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

private fun needsNotificationPermission(context: Context) =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
