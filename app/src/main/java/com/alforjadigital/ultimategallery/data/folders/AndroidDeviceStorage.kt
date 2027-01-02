package com.alforjadigital.ultimategallery.data.folders

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Bundle
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.alforjadigital.ultimategallery.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * [DeviceStorage] on a real device: the MediaStore for the location, the Storage Access Framework for the
 * marker and the media scanner for refreshes.
 */
class AndroidDeviceStorage @Inject constructor(@ApplicationContext private val context: Context, @IoDispatcher private val io: CoroutineDispatcher) :
    DeviceStorage {
    private val resolver: ContentResolver get() = context.contentResolver

    override suspend fun directoryOf(bucketId: Long): File? = withContext(io) {
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${MediaStore.MediaColumns.BUCKET_ID} = ?")
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(bucketId.toString()))
            putInt(ContentResolver.QUERY_ARG_LIMIT, 1)
        }
        val projection = arrayOf(MediaStore.MediaColumns.VOLUME_NAME, MediaStore.MediaColumns.RELATIVE_PATH)
        val (volume, relative) = resolver.query(FILES_URI, projection, args, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) to c.getString(1) else null
        } ?: return@withContext null
        if (volume == null || relative == null) return@withContext null
        val storageManager = context.getSystemService(StorageManager::class.java)
        val root = runCatching { storageManager.getStorageVolume(MediaStore.Files.getContentUri(volume)).directory }.getOrNull()
        root?.let { File(it, DeviceHidingRules.normalize(relative)) }
    }

    override fun pickerUri(dir: File): Uri? = DeviceFolderIds.of(dir.path)?.let { DocumentsContract.buildDocumentUri(AUTHORITY, it) }

    override fun keepAccess(picked: Uri) {
        // Another provider's folder can't be kept or used: hasAccess says no afterwards.
        runCatching { resolver.takePersistableUriPermission(picked, READ_WRITE) }
    }

    override fun hasAccess(dir: File): Boolean = documentOf(dir) != null

    override fun exists(dir: File): Boolean = dir.isDirectory

    override suspend fun addMarker(dir: File): Boolean = withContext(io) {
        val folder = documentOf(dir) ?: return@withContext false
        if (exists(markerOf(folder))) return@withContext true
        // An unknown type: with a known one the provider adds its extension to the name.
        val created = runCatching { DocumentsContract.createDocument(resolver, folder, MARKER_TYPE, DeviceHidingRules.NOMEDIA) }.getOrNull()
            ?: return@withContext false
        val right = DocumentsContract.getDocumentId(created).endsWith("/" + DeviceHidingRules.NOMEDIA)
        if (!right) runCatching { DocumentsContract.deleteDocument(resolver, created) }
        right
    }

    override suspend fun removeMarker(dir: File): Boolean = withContext(io) {
        val marker = markerOf(documentOf(dir) ?: return@withContext false)
        !exists(marker) || runCatching { DocumentsContract.deleteDocument(resolver, marker) }.getOrDefault(false)
    }

    override suspend fun rescan(dir: File) {
        // The scanner may never call back for a folder that just disappeared from the index: don't wait forever.
        withTimeoutOrNull(SCAN_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                MediaScannerConnection.scanFile(context, arrayOf(dir.path), null) { _, _ -> if (cont.isActive) cont.resume(Unit) }
            }
        }
    }

    /** [dir] seen through a folder the user has allowed, or null when none reaches it. */
    private fun documentOf(dir: File): Uri? {
        val id = DeviceFolderIds.of(dir.path) ?: return null
        val tree = resolver.persistedUriPermissions.firstOrNull {
            it.isWritePermission && it.isReadPermission && it.uri.authority == AUTHORITY && DocumentsContract.isTreeUri(it.uri) &&
                DeviceFolderIds.covers(DocumentsContract.getTreeDocumentId(it.uri), id)
        } ?: return null
        return DocumentsContract.buildDocumentUriUsingTree(tree.uri, id)
    }

    private fun markerOf(folder: Uri): Uri =
        DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getDocumentId(folder) + "/" + DeviceHidingRules.NOMEDIA)

    /** The provider answers with an exception for a file that is not there. */
    private fun exists(document: Uri): Boolean = runCatching {
        resolver.query(document, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null)?.use { it.moveToFirst() }
    }.getOrNull() ?: false

    private companion object {
        const val SCAN_TIMEOUT_MS = 10_000L
        const val AUTHORITY = "com.android.externalstorage.documents"
        const val MARKER_TYPE = "application/x-nomedia"
        const val READ_WRITE = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val FILES_URI: Uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
    }
}
