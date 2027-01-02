package com.alforjadigital.ultimategallery.data.folders

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Storage Access Framework side, against a provider that names files as the one of Android does. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidDeviceStorageTest {
    /** Document `primary:a/b` is the file `a/b` of [root]. */
    class FakeExternalStorage : ContentProvider() {
        lateinit var root: File
        var suffix = ""
        val types = mutableListOf<String?>()

        private fun fileOf(uri: Uri) = File(root, DocumentsContract.getDocumentId(uri).removePrefix("primary:"))

        override fun onCreate() = true

        override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor {
            if (!fileOf(uri).exists()) throw FileNotFoundException(uri.toString()).let(::IllegalArgumentException)
            return MatrixCursor(arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID)).apply { addRow(arrayOf(DocumentsContract.getDocumentId(uri))) }
        }

        override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
            val uri = checkNotNull(extras?.getParcelable("uri", Uri::class.java))
            if (method == "android:deleteDocument") {
                check(fileOf(uri).delete())
                return Bundle()
            }
            check(method == "android:createDocument")
            types += extras.getString("mime_type")
            val name = extras.getString("_display_name") + suffix
            check(File(fileOf(uri), name).createNewFile())
            val id = DocumentsContract.getDocumentId(uri) + "/" + name
            return Bundle().apply { putParcelable("uri", DocumentsContract.buildDocumentUriUsingTree(uri, id)) }
        }

        override fun getType(uri: Uri): String? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0

        override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0
    }

    @get:Rule val temp = TemporaryFolder()

    private lateinit var provider: FakeExternalStorage
    private lateinit var storage: AndroidDeviceStorage
    private lateinit var marker: File
    private val dir = File("/storage/emulated/0/Pictures/Trips")
    private val tree = DocumentsContract.buildTreeDocumentUri(AUTHORITY, "primary:Pictures/Trips")

    @Before
    fun setUp() {
        provider = Robolectric.setupContentProvider(FakeExternalStorage::class.java, AUTHORITY)
        provider.root = temp.root
        marker = File(temp.root, "Pictures/Trips").apply { mkdirs() }.resolve(".nomedia")
        storage = AndroidDeviceStorage(ApplicationProvider.getApplicationContext<Context>(), Dispatchers.Unconfined)
    }

    @Test
    fun thePickerOpensAtTheFolder() {
        val uri = checkNotNull(storage.pickerUri(dir))
        assertEquals(AUTHORITY, uri.authority)
        assertEquals("primary:Pictures/Trips", DocumentsContract.getDocumentId(uri))
    }

    @Test
    fun withoutTheFolderNothingIsWritten() = runTest {
        assertFalse(storage.hasAccess(dir))
        assertFalse(storage.addMarker(dir))
        assertFalse(marker.exists())
    }

    @Test
    fun addsAndRemovesTheMarker() = runTest {
        storage.keepAccess(tree)
        assertTrue(storage.hasAccess(dir))
        assertFalse(storage.hasAccess(File("/storage/emulated/0/Pictures/Other")))
        assertTrue(storage.addMarker(dir))
        assertTrue(marker.isFile)
        assertTrue("adding it again changes nothing", storage.addMarker(dir))
        assertEquals(1, provider.types.size)
        assertTrue(storage.removeMarker(dir))
        assertFalse(marker.exists())
        assertTrue("nothing to remove", storage.removeMarker(dir))
    }

    @Test
    fun aMarkerWithAnotherNameIsNotLeftBehind() = runTest {
        storage.keepAccess(tree)
        provider.suffix = ".bin"
        assertFalse(storage.addMarker(dir))
        assertEquals(0, marker.parentFile?.list()?.size)
    }

    private companion object {
        const val AUTHORITY = "com.android.externalstorage.documents"
    }
}
