package com.alforjadigital.ultimategallery.feature.gallery

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alforjadigital.ultimategallery.data.folders.DetectedAppFolders
import com.alforjadigital.ultimategallery.data.folders.DeviceHideResult
import com.alforjadigital.ultimategallery.data.folders.DeviceHidingRepository
import com.alforjadigital.ultimategallery.data.folders.FolderRepository
import com.alforjadigital.ultimategallery.data.prefs.HomeViewMode
import com.alforjadigital.ultimategallery.data.prefs.SettingsRepository
import com.alforjadigital.ultimategallery.domain.BatchSelection
import com.alforjadigital.ultimategallery.domain.Folder
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface HomeState {
    data object Loading : HomeState

    data class Loaded(val folders: List<Folder>, val mode: HomeViewMode, val columns: Int) : HomeState
}

/** The outcome of hiding [folder] on the whole device. */
data class DeviceHideEvent(val folder: Folder, val result: DeviceHideResult)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val folders: FolderRepository,
    private val settings: SettingsRepository,
    private val batch: BatchSelection,
    private val deviceHiding: DeviceHidingRepository
) : ViewModel() {
    private val _deviceHideEvents = Channel<DeviceHideEvent>(Channel.BUFFERED)
    val deviceHideEvents: Flow<DeviceHideEvent> = _deviceHideEvents.receiveAsFlow()

    private var hiding: Folder? = null
    private val _accessRequest = MutableStateFlow<FolderAccessRequest?>(null)

    /** The folder to ask the user for, or null when none is needed. */
    val accessRequest: StateFlow<FolderAccessRequest?> = _accessRequest.asStateFlow()

    private val _showHidden = MutableStateFlow(false)

    /** Whether hidden folders are listed too (only offered in the watermark picker). */
    val showHidden: StateFlow<Boolean> = _showHidden.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<HomeState> = combine(
        _showHidden.flatMapLatest { folders.visible(includeHidden = it) },
        settings.settings
    ) { list, s ->
        HomeState.Loaded(list, s.homeViewMode, s.folderGridColumns) as HomeState
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeState.Loading)

    /** App folders to offer hiding on first run, or null when there is nothing to offer. */
    val appFolderOffer: StateFlow<List<DetectedAppFolders>?> = combine(
        settings.settings.map { it.appFoldersOffered },
        folders.detectedAppFolders()
    ) { offered, detected -> detected.takeIf { !offered && it.isNotEmpty() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun toggleShowHidden() {
        _showHidden.value = !_showHidden.value
    }

    fun hide(folder: Folder) {
        viewModelScope.launch { folders.hide(listOf(folder)) }
    }

    fun unhide(bucketId: Long) {
        viewModelScope.launch { folders.unhide(listOf(bucketId)) }
    }

    /** Hides [folder] on the whole device with a `.nomedia`; asks for the folder first if it isn't allowed yet. */
    fun hideOnDevice(folder: Folder) {
        viewModelScope.launch {
            val result = deviceHiding.hide(folder)
            if (result == DeviceHideResult.NO_ACCESS) {
                hiding = folder
                _accessRequest.value = FolderAccessRequest(folder.name, deviceHiding.pickerUri(folder))
            } else {
                _deviceHideEvents.send(DeviceHideEvent(folder, result))
            }
        }
    }

    /** The answer of the folder picker: null when the user left it. */
    fun onFolderPicked(picked: Uri?) {
        val folder = hiding
        dismissAccessRequest()
        if (folder == null) return
        viewModelScope.launch {
            val result = if (picked == null) DeviceHideResult.NO_ACCESS else deviceHiding.hide(folder, picked)
            _deviceHideEvents.send(DeviceHideEvent(folder, result))
        }
    }

    fun dismissAccessRequest() {
        hiding = null
        _accessRequest.value = null
    }

    /** Hides the apps' folders (and future ones of the same apps); nothing is hidden without this call. */
    fun applyAppFolders(appIds: Set<String>) {
        viewModelScope.launch {
            if (appIds.isNotEmpty()) settings.setAutoHideApps(settings.settings.first().autoHideApps + appIds)
            settings.setAppFoldersOffered(true)
        }
    }

    fun dismissAppFolderOffer() {
        viewModelScope.launch { settings.setAppFoldersOffered(true) }
    }

    fun toggleMode(current: HomeViewMode) {
        viewModelScope.launch {
            settings.setHomeViewMode(if (current == HomeViewMode.GRID) HomeViewMode.LIST else HomeViewMode.GRID)
        }
    }

    fun setColumns(columns: Int) {
        viewModelScope.launch { settings.setFolderGridColumns(columns) }
    }

    /** Starts a fresh watermark selection. */
    fun startPicking() = batch.clear()

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
