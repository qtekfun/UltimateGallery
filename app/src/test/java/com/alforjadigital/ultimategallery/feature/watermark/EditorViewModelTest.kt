package com.alforjadigital.ultimategallery.feature.watermark

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.alforjadigital.ultimategallery.data.media.MediaRepository
import com.alforjadigital.ultimategallery.data.profile.ProfileRepository
import com.alforjadigital.ultimategallery.domain.BatchSelection
import com.alforjadigital.ultimategallery.domain.Folder
import com.alforjadigital.ultimategallery.domain.MediaItem
import com.alforjadigital.ultimategallery.domain.export.ExportController
import com.alforjadigital.ultimategallery.domain.export.ExportStatus
import com.alforjadigital.ultimategallery.domain.watermark.FontIds
import com.alforjadigital.ultimategallery.domain.watermark.WatermarkProfile
import com.alforjadigital.ultimategallery.domain.watermark.WatermarkSource
import com.alforjadigital.ultimategallery.render.WatermarkRenderer
import com.alforjadigital.ultimategallery.testing.TestStores
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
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
class EditorViewModelTest {
    @get:Rule val stores = TestStores()

    private val dispatcher get() = stores.dispatcher

    private val media = object : MediaRepository {
        override fun observeFolders(): Flow<List<Folder>> = flowOf(emptyList())

        override fun observeItems(bucketId: Long): Flow<List<MediaItem>> = flowOf(emptyList())

        override suspend fun loadItems(ids: List<Long>): List<MediaItem> = emptyList()
    }
    private val exporter = object : ExportController {
        override fun start(itemIds: List<Long>, profile: WatermarkProfile) = "job"

        override fun observe(jobId: String): Flow<ExportStatus> = flowOf(ExportStatus.Queued)

        override fun cancel(jobId: String) = Unit
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(): WatermarkEditorViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return stores.track(
            WatermarkEditorViewModel(
                SavedStateHandle(),
                media,
                BatchSelection(),
                LogoImporter(context),
                exporter,
                ProfileRepository(stores.database().profileDao(), stores.settings()),
                WatermarkRenderer { null },
                FakeFontLibrary()
            )
        )
    }

    @Test
    fun changingTheTextStyleUpdatesTheProfile() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.setTextStyle((vm.state.value.profile.source as WatermarkSource.Text).style.copy(fontId = FontIds.bundled("Lora"), weight = 900, italic = true))
        advanceUntilIdle()
        val style = (vm.state.value.profile.source as WatermarkSource.Text).style
        assertEquals(FontIds.bundled("Lora"), style.fontId)
        assertEquals(900, style.weight)
        assertTrue(style.italic)
        vm.setText("Hello")
        advanceUntilIdle()
        val after = vm.state.value.profile.source as WatermarkSource.Text
        assertEquals("Hello", after.text)
        assertEquals(FontIds.bundled("Lora"), after.style.fontId)
    }
}
