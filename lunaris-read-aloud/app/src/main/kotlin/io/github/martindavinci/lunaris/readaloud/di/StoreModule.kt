package io.github.martindavinci.lunaris.readaloud.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.martindavinci.lunaris.readaloud.store.DocumentDao
import io.github.martindavinci.lunaris.readaloud.store.ReadDatabase
import javax.inject.Singleton

private const val DATABASE_NAME = "read_aloud.db"

@Module
@InstallIn(SingletonComponent::class)
object StoreModule {

    /** In the app's private storage, which system backup never copies (backup is off for the whole app). */
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ReadDatabase =
        Room.databaseBuilder(context, ReadDatabase::class.java, DATABASE_NAME).build()

    @Provides
    fun provideDocuments(database: ReadDatabase): DocumentDao = database.documents()
}
