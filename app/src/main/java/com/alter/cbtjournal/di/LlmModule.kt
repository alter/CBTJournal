package com.alter.cbtjournal.di

import com.alter.cbtjournal.data.llm.LlmRepositoryImpl
import com.alter.cbtjournal.domain.repository.LlmRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class LlmModule {

    @Binds
    @Singleton
    abstract fun bindLlmRepository(impl: LlmRepositoryImpl): LlmRepository
}
