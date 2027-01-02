package com.alforjadigital.ultimategallery.feature.gallery

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.alforjadigital.ultimategallery.R
import com.alforjadigital.ultimategallery.data.folders.DeviceHideResult

/** Asks before hiding [folderName] on the whole device, spelling out what a `.nomedia` does. */
@Composable
fun HideOnDeviceDialog(folderName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.FolderOff, contentDescription = null) },
        title = { Text(stringResource(R.string.hide_on_device_title, folderName)) },
        text = { Text(stringResource(R.string.hide_on_device_body)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.hide_on_device_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

/** A folder the user has to allow before it can be hidden or shown; the system's picker opens at [pickerUri]. */
data class FolderAccessRequest(val name: String, val pickerUri: Uri?)

/**
 * Explains why Android asks for the folder and opens its folder picker right there. [onPicked] gets the
 * chosen folder, or null when the user leaves the picker without choosing.
 */
@Composable
fun FolderAccessDialog(request: FolderAccessRequest, onPicked: (Uri?) -> Unit, onDismiss: () -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
        picking = false
        onPicked(it)
    }
    if (picking) return
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Security, contentDescription = null) },
        title = { Text(stringResource(R.string.folder_access_title, request.name)) },
        text = { Text(stringResource(R.string.folder_access_body)) },
        confirmButton = {
            TextButton(onClick = {
                picking = true
                launcher.launch(request.pickerUri)
            }) { Text(stringResource(R.string.folder_access_open)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

/** The message for a hide or show on the device that didn't go through, or null when it did. */
fun DeviceHideResult.errorMessage(): Int? = when (this) {
    DeviceHideResult.DONE -> null
    DeviceHideResult.NO_ACCESS -> R.string.folder_access_denied
    DeviceHideResult.WRONG_FOLDER -> R.string.folder_access_wrong
    DeviceHideResult.NOT_ALLOWED -> R.string.device_hide_not_allowed
    DeviceHideResult.NOT_FOUND -> R.string.device_hide_not_found
    DeviceHideResult.FAILED -> R.string.device_hide_failed
}
