package com.alforjadigital.ultimategallery.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alforjadigital.ultimategallery.data.db.DeviceHiddenFolderEntity
import com.alforjadigital.ultimategallery.data.folders.DetectedAppFolders
import com.alforjadigital.ultimategallery.data.folders.DeviceHideResult
import com.alforjadigital.ultimategallery.data.folders.DeviceHidingRepository
import com.alforjadigital.ultimategallery.data.folders.FolderRepository
import com.alforjadigital.ultimategallery.data.folders.FolderState
import com.alforjadigital.ultimategallery.data.prefs.AppSettings
import com.alforjadigital.ultimategallery.data.prefs.SaveBehavior
import com.alforjadigital.ultimategallery.data.prefs.SettingsRepository
import com.alforjadigital.ultimategallery.data.prefs.ThemeMode
import com.alforjadigital.ultimategallery.domain.watermark.ExportSettings
import com.alforjadigital.ultimategallery.feature.gallery.FolderAccessRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The outcome of showing a folder hidden on the device again. */
data class DeviceShowEvent(val name: String, val result: DeviceHideResult)

/** An app folder group with whether it is hidden automatically. */
data class AppFolderRow(val detected: DetectedAppFolders, val autoHidden: Boolean)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val folders: FolderRepository,
    private val settingsRepo: SettingsRepository,
    private val deviceHiding: DeviceHidingRepository
) : ViewModel() {
    /** Every folder with its hidden state; null while loading. */
    val folderStates: StateFlow<List<FolderState>?> = folders.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Folders this app hid on the whole device. */
    val deviceHidden: StateFlow<List<DeviceHiddenFolderEntity>> = deviceHiding.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private var showing: DeviceHiddenFolderEntity? = null
    private val _accessRequest = MutableStateFlow<FolderAccessRequest?>(null)

    /** The folder to ask the user for, or null when none is needed. */
    val accessRequest: StateFlow<FolderAccessRequest?> = _accessRequest.asStateFlow()

    private val _deviceShowEvents = Channel<DeviceShowEvent>(Channel.BUFFERED)
    val deviceShowEvents: Flow<DeviceShowEvent> = _deviceShowEvents.receiveAsFlow()

    val appFolders: StateFlow<List<AppFolderRow>?> = combine(
        folders.detectedAppFolders(),
        settingsRepo.settings.map { it.autoHideApps }
    ) { detected, hidden -> detected.map { AppFolderRow(it, it.entry.id in hidden) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val settings: StateFlow<AppSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppSettings())

    fun setThemeMode(mode: ThemeMode) = launch { settingsRepo.setThemeMode(mode) }

    fun setDynamicColor(enabled: Boolean) = launch { settingsRepo.setDynamicColor(enabled) }

    fun setHapticsEnabled(enabled: Boolean) = launch { settingsRepo.setHapticsEnabled(enabled) }

    fun setSaveBehavior(behavior: SaveBehavior) = launch { settingsRepo.setSaveBehavior(behavior) }

    fun setFolderColumns(columns: Int) = launch { settingsRepo.setFolderGridColumns(columns) }

    fun setPhotoColumns(columns: Int) = launch { settingsRepo.setPhotoGridColumns(columns) }

    fun setExportDefaults(e: ExportSettings) = launch { settingsRepo.setExportDefaults(e) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    fun setFolderVisible(state: FolderState, visible: Boolean) {
        viewModelScope.launch {
            if (visible) folders.unhide(listOf(state.folder.bucketId)) else folders.hide(listOf(state.folder))
        }
    }

    /** Removes the `.nomedia` of a folder hidden on the device; asks for the folder first if it isn't allowed. */
    fun showOnDevice(folder: DeviceHiddenFolderEntity) = launch {
        val result = deviceHiding.show(folder.path)
        if (result == DeviceHideResult.NO_ACCESS) {
            showing = folder
            _accessRequest.value = FolderAccessRequest(folder.name, deviceHiding.pickerUri(folder.path))
        } else {
            _deviceShowEvents.send(DeviceShowEvent(folder.name, result))
        }
    }

    /** The answer of the folder picker: null when the user left it. */
    fun onFolderPicked(picked: Uri?) {
        val folder = showing
        dismissAccessRequest()
        if (folder == null) return
        launch {
            val result = if (picked == null) DeviceHideResult.NO_ACCESS else deviceHiding.show(folder.path, picked)
            _deviceShowEvents.send(DeviceShowEvent(folder.name, result))
        }
    }

    fun dismissAccessRequest() {
        showing = null
        _accessRequest.value = null
    }

    fun setAppFolderHidden(id: String, hidden: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoHideApp(id, hidden) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
