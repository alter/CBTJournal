package com.alter.cbtjournal.di

import com.alter.cbtjournal.data.stt.SttRepositoryImpl
import com.alter.cbtjournal.domain.repository.SttRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SttModule {

    @Binds
    @Singleton
    abstract fun bindSttRepository(impl: SttRepositoryImpl): SttRepository
}
