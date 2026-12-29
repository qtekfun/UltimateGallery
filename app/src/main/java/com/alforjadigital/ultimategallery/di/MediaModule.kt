package com.alforjadigital.ultimategallery.di

import com.alforjadigital.ultimategallery.data.folders.AndroidDeviceStorage
import com.alforjadigital.ultimategallery.data.folders.DeviceStorage
import com.alforjadigital.ultimategallery.data.media.MediaRepository
import com.alforjadigital.ultimategallery.data.media.MediaStoreRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class MediaModule {
    @Binds
    @Singleton
    abstract fun mediaRepository(impl: MediaStoreRepository): MediaRepository

    @Binds
    abstract fun deviceStorage(impl: AndroidDeviceStorage): DeviceStorage
}
