package com.alforjadigital.ultimategallery.di

import com.alforjadigital.ultimategallery.data.edit.EditSaver
import com.alforjadigital.ultimategallery.data.edit.EditStore
import com.alforjadigital.ultimategallery.data.edit.MediaEditSaver
import com.alforjadigital.ultimategallery.data.edit.MediaPhotoEditSaver
import com.alforjadigital.ultimategallery.data.edit.MediaStoreEditStore
import com.alforjadigital.ultimategallery.data.edit.PhotoEditSaver
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class EditModule {
    @Binds
    abstract fun editSaver(impl: MediaEditSaver): EditSaver

    @Binds
    abstract fun editStore(impl: MediaStoreEditStore): EditStore

    @Binds
    abstract fun photoEditSaver(impl: MediaPhotoEditSaver): PhotoEditSaver
}
