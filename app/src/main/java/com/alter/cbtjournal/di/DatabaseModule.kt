package com.alter.cbtjournal.di

import android.content.Context
import androidx.room.Room
import com.alter.cbtjournal.data.local.db.CbtDatabase
import com.alter.cbtjournal.data.local.db.dao.ActionItemDao
import com.alter.cbtjournal.data.local.db.dao.AutomaticThoughtDao
import com.alter.cbtjournal.data.local.db.dao.EmotionDao
import com.alter.cbtjournal.data.local.db.dao.JournalEntryDao
import com.alter.cbtjournal.data.local.db.dao.TherapySessionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): CbtDatabase =
        Room.databaseBuilder(context, CbtDatabase::class.java, "cbt_journal.db")
            .apply {
                if (com.alter.cbtjournal.BuildConfig.DEBUG) {
                    fallbackToDestructiveMigration(dropAllTables = true)
                }
            }
            .build()

    @Provides
    fun provideJournalEntryDao(db: CbtDatabase): JournalEntryDao = db.journalEntryDao()

    @Provides
    fun provideEmotionDao(db: CbtDatabase): EmotionDao = db.emotionDao()

    @Provides
    fun provideAutomaticThoughtDao(db: CbtDatabase): AutomaticThoughtDao = db.automaticThoughtDao()

    @Provides
    fun provideTherapySessionDao(db: CbtDatabase): TherapySessionDao = db.therapySessionDao()

    @Provides
    fun provideActionItemDao(db: CbtDatabase): ActionItemDao = db.actionItemDao()
}
