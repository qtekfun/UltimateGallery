package com.alforjadigital.ultimategallery.data.folders

import android.net.Uri
import com.alforjadigital.ultimategallery.data.db.DeviceHiddenFolderDao
import com.alforjadigital.ultimategallery.data.db.DeviceHiddenFolderEntity
import com.alforjadigital.ultimategallery.domain.Folder
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/** Outcome of hiding or showing a folder on the device. */
enum class DeviceHideResult { DONE, NO_ACCESS, WRONG_FOLDER, NOT_ALLOWED, NOT_FOUND, FAILED }

/** Where the folders live and how to reach them; replaced by a fake in tests. */
interface DeviceStorage {
    /** The folder of a MediaStore bucket on disk, or null when it can't be resolved. */
    suspend fun directoryOf(bucketId: Long): File?

    /** Where the system's folder picker has to open so that the user allows [dir], or null when it can't. */
    fun pickerUri(dir: File): Uri?

    /** Keeps the access to a folder the user has just picked, also after a restart. */
    fun keepAccess(picked: Uri)

    /** True when the user has allowed [dir] or a folder above it. */
    fun hasAccess(dir: File): Boolean

    fun exists(dir: File): Boolean

    /** Creates the empty `.nomedia` of [dir] unless it is there already. False when it couldn't. */
    suspend fun addMarker(dir: File): Boolean

    /** Deletes the `.nomedia` of [dir]. True also when there was none. */
    suspend fun removeMarker(dir: File): Boolean

    /** Asks the media scanner to look at [dir] again. */
    suspend fun rescan(dir: File)
}

/**
 * Hides folders on the whole device with a `.nomedia` file and shows them again by deleting it.
 * This is the only feature that writes outside of the MediaStore. It reaches only the folders the user
 * picks in the system's folder picker: the app has no access to all files.
 * Originals are never touched: only the empty `.nomedia` marker is created or removed.
 */
@Singleton
class DeviceHidingRepository @Inject constructor(private val dao: DeviceHiddenFolderDao, private val storage: DeviceStorage) {
    /** Folders this app hid on the device. */
    fun observe(): Flow<List<DeviceHiddenFolderEntity>> = dao.observeAll()

    /** Where the folder picker has to open to allow [folder]. */
    suspend fun pickerUri(folder: Folder): Uri? = storage.directoryOf(folder.bucketId)?.let(storage::pickerUri)

    /** The same for a folder that is already hidden. */
    fun pickerUri(path: String): Uri? = storage.pickerUri(File(path))

    /** Hides [folder]. [picked] is what the user has just chosen in the folder picker, if it was needed. */
    suspend fun hide(folder: Folder, picked: Uri? = null, now: Long = System.currentTimeMillis()): DeviceHideResult {
        if (!DeviceHidingRules.canHide(folder.relativePath)) return DeviceHideResult.NOT_ALLOWED
        val dir = storage.directoryOf(folder.bucketId) ?: return DeviceHideResult.NOT_FOUND
        missingAccess(dir, picked)?.let { return it }
        if (!storage.addMarker(dir)) return DeviceHideResult.FAILED
        dao.insert(DeviceHiddenFolderEntity(dir.path, folder.name, folder.relativePath.orEmpty(), now))
        storage.rescan(dir)
        return DeviceHideResult.DONE
    }

    /** Removes the `.nomedia` of a folder hidden by [hide]. A folder that no longer exists is just forgotten. */
    suspend fun show(path: String, picked: Uri? = null): DeviceHideResult {
        val dir = File(path)
        if (!storage.exists(dir)) {
            dao.delete(path)
            return DeviceHideResult.DONE
        }
        missingAccess(dir, picked)?.let { return it }
        if (!storage.removeMarker(dir)) return DeviceHideResult.FAILED
        dao.delete(path)
        storage.rescan(dir)
        return DeviceHideResult.DONE
    }

    private fun missingAccess(dir: File, picked: Uri?): DeviceHideResult? {
        picked?.let(storage::keepAccess)
        return when {
            storage.hasAccess(dir) -> null
            picked == null -> DeviceHideResult.NO_ACCESS
            else -> DeviceHideResult.WRONG_FOLDER
        }
    }
}
