package com.alter.cbtjournal.di

import com.alter.cbtjournal.data.local.db.JournalRepositoryImpl
import com.alter.cbtjournal.data.local.export.ExportRepositoryImpl
import com.alter.cbtjournal.domain.repository.ExportRepository
import com.alter.cbtjournal.domain.repository.JournalRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    @Singleton
    abstract fun bindJournalRepository(impl: JournalRepositoryImpl): JournalRepository

    @Binds
    @Singleton
    abstract fun bindExportRepository(impl: ExportRepositoryImpl): ExportRepository
}
