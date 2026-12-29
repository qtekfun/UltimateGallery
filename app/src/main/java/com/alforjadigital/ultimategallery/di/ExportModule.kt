package com.alforjadigital.ultimategallery.di

import com.alforjadigital.ultimategallery.data.export.WorkManagerExportController
import com.alforjadigital.ultimategallery.domain.export.ExportController
import com.alforjadigital.ultimategallery.render.export.ExportSink
import com.alforjadigital.ultimategallery.render.export.MediaStoreExportSink
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ExportModule {
    @Binds
    @Singleton
    abstract fun exportController(impl: WorkManagerExportController): ExportController

    @Binds
    abstract fun exportSink(impl: MediaStoreExportSink): ExportSink
}
