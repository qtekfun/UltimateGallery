package com.alforjadigital.ultimategallery.di

import com.alforjadigital.ultimategallery.domain.watermark.FontLibrary
import com.alforjadigital.ultimategallery.render.WatermarkBitmapStore
import com.alforjadigital.ultimategallery.render.WatermarkRenderer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RenderModule {
    @Provides
    @Singleton
    fun watermarkRenderer(store: WatermarkBitmapStore, fontLibrary: FontLibrary): WatermarkRenderer = WatermarkRenderer(store::get, fontLibrary::typeface)
}
