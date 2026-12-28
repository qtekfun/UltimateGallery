package com.alforjadigital.ultimategallery.feature.watermark

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.alforjadigital.ultimategallery.data.media.MediaRepository
import com.alforjadigital.ultimategallery.data.profile.ProfileCodec
import com.alforjadigital.ultimategallery.data.profile.ProfileRepository
import com.alforjadigital.ultimategallery.domain.BatchSelection
import com.alforjadigital.ultimategallery.domain.Folder
import com.alforjadigital.ultimategallery.domain.MediaItem
import com.alforjadigital.ultimategallery.domain.export.ExportController
import com.alforjadigital.ultimategallery.domain.export.ExportStatus
import com.alforjadigital.ultimategallery.domain.watermark.FontIds
import com.alforjadigital.ultimategallery.domain.watermark.FontImportResult
import com.alforjadigital.ultimategallery.domain.watermark.FontInfo
import com.alforjadigital.ultimategallery.domain.watermark.FontKind
import com.alforjadigital.ultimategallery.domain.watermark.TextStyleSpec
import com.alforjadigital.ultimategallery.domain.watermark.WatermarkProfile
import com.alforjadigital.ultimategallery.domain.watermark.WatermarkSource
import com.alforjadigital.ultimategallery.render.WatermarkRenderer
import com.alforjadigital.ultimategallery.testing.TestStores
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EditorStyleViewModelTest {
    @get:Rule val stores = TestStores()

    private lateinit var repo: ProfileRepository
    private lateinit var vm: WatermarkEditorViewModel
    private val fonts = FakeFontLibrary()
    private val exported = mutableListOf<WatermarkProfile>()

    private val item = MediaItem(1, Uri.parse("content://media/1"), "a.jpg", "image/jpeg", false, 0, 400, 300, 1, 0, 1, null)

    private val media = object : MediaRepository {
        override fun observeFolders(): Flow<List<Folder>> = emptyFlow()
        override fun observeItems(bucketId: Long): Flow<List<MediaItem>> = emptyFlow()
        override suspend fun loadItems(ids: List<Long>): List<MediaItem> = listOf(item)
    }

    private val exporter = object : ExportController {
        override fun start(itemIds: List<Long>, profile: WatermarkProfile): String {
            exported += profile
            return "job"
        }

        override fun observe(jobId: String): Flow<ExportStatus> = emptyFlow()

        override fun cancel(jobId: String) = Unit
    }

    private val styleA = TextStyleSpec(weight = 900, italic = true, colorArgb = 0xFF336699.toInt(), outlineEnabled = true)
    private val styleB = TextStyleSpec(fontId = FontIds.imported("Mine"), weight = 200, backgroundEnabled = true, shadowEnabled = false)

    @Before
    fun setUp() {
        Dispatchers.setMain(stores.dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        repo = ProfileRepository(stores.database().profileDao(), stores.settings())
        val batch = BatchSelection().apply { set(listOf(1L)) }
        vm = stores.track(WatermarkEditorViewModel(SavedStateHandle(), media, batch, LogoImporter(context), exporter, repo, WatermarkRenderer { null }, fonts))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Runs all queued work (view model, Room and DataStore share one test dispatcher) and checks it reached [done]. */
    private fun settle(done: () -> Boolean = { vm.state.value.savedProfile != null && !vm.state.value.loading }) {
        stores.drain()
        assertTrue("view model did not settle", done())
    }

    private fun style() = (vm.state.value.profile.source as WatermarkSource.Text).style

    @Test
    fun styleEditedBeforeTheInitialProfileLoadIsNotOverwritten() {
        // The profile is loaded asynchronously; the user may already be tapping chips by then.
        vm.setTextStyle(styleA)
        settle()
        assertEquals(styleA, style())
        assertTrue(vm.state.value.dirty)
        assertNotEquals0(vm.state.value.profile.id)
    }

    @Test
    fun styleEditedAfterTheLoadIsKept() {
        settle()
        vm.setTextStyle(styleA)
        vm.setTextStyle(styleB)
        assertEquals(styleB, style())
        vm.undo()
        assertEquals(WatermarkSource.Text("UltimateGallery").style, style())
        vm.redo()
        assertEquals(styleB, style())
    }

    @Test
    fun styleSurvivesTheJobFileOnTheWayToExport() {
        settle()
        vm.setTextStyle(styleA)
        assertNotNull(vm.startExport())
        val job = exported.single()
        assertEquals(styleA, (job.source as WatermarkSource.Text).style)
        // The worker only ever sees the profile after a trip through ProfileCodec.
        assertEquals(job, ProfileCodec.fromJson(ProfileCodec.toJson(job)))
    }

    @Test
    fun loadedProfileStyleIsKeptWhenSwitchingMarkType() {
        settle()
        val stored = stores.complete { repo.saveAs(WatermarkProfile(source = WatermarkSource.Text("Shop", styleA)), "Styled") }
        vm.selectProfile(stored.id)
        settle { (vm.state.value.profile.source as? WatermarkSource.Text)?.style == styleA }
        vm.setType(MarkType.TILED)
        vm.setType(MarkType.TEXT)
        assertEquals(WatermarkSource.Text("Shop", styleA), vm.state.value.profile.source)
    }

    @Test
    fun fontsComeFromTheLibrary() {
        settle()
        assertEquals(fonts.list.value, vm.fonts.value)
    }

    @Test
    fun importedFontIsSelectedAndAnnounced() {
        settle()
        val font = FontInfo(FontIds.imported("New"), "New", FontKind.IMPORTED)
        fonts.nextImport = FontImportResult.Imported(font)
        vm.importFont(Uri.parse("content://fonts/new.ttf"))
        settle { vm.state.value.message != null }
        assertEquals(font.id, style().fontId)
        assertEquals(EditorMessage.FONT_IMPORTED, vm.state.value.message)
    }

    @Test
    fun alreadyPresentFontIsJustSelected() {
        settle()
        val font = fonts.list.value.first { it.kind == FontKind.BUNDLED }
        fonts.nextImport = FontImportResult.AlreadyPresent(font)
        vm.importFont(Uri.parse("content://fonts/lora.ttf"))
        settle { vm.state.value.message != null }
        assertEquals(font.id, style().fontId)
        assertEquals(EditorMessage.FONT_ALREADY_PRESENT, vm.state.value.message)
    }

    @Test
    fun invalidFontKeepsTheStyleAndReportsIt() {
        settle()
        fonts.nextImport = FontImportResult.Invalid
        vm.importFont(Uri.parse("content://fonts/bad.txt"))
        settle { vm.state.value.message != null }
        assertEquals(FontIds.DEFAULT, style().fontId)
        assertEquals(EditorMessage.FONT_INVALID, vm.state.value.message)
    }

    @Test
    fun removingTheFontInUseFallsBackToTheDefaultInOneUndoStep() {
        settle()
        vm.setTextStyle(styleB)
        vm.removeFont(FontIds.imported("Mine"))
        settle { fonts.removed.isNotEmpty() }
        assertEquals(listOf(FontIds.imported("Mine")), fonts.removed)
        assertEquals(FontIds.DEFAULT, style().fontId)
        assertEquals(styleB.copy(fontId = FontIds.DEFAULT), style())
        vm.undo()
        assertEquals(styleB, style())
    }

    @Test
    fun removingAnotherFontLeavesTheStyleAlone() {
        settle()
        vm.setTextStyle(styleB)
        vm.removeFont(FontIds.imported("Other"))
        settle { fonts.removed.isNotEmpty() }
        assertEquals(styleB, style())
    }

    private fun assertNotEquals0(id: Long) = assertTrue("profile id should come from the store", id != 0L)
}
