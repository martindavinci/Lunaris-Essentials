package io.github.martindavinci.lunaris.readaloud.di

import android.content.ContentResolver
import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.martindavinci.lunaris.readaloud.importer.TextImporter
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import io.github.martindavinci.lunaris.readaloud.text.AndroidSentenceBreaker
import io.github.martindavinci.lunaris.readaloud.text.SentenceSplitter
import java.io.File

private const val PASTED_FOLDER = "pasted"

@Module
@InstallIn(SingletonComponent::class)
object ImportModule {

    @Provides
    fun provideResolver(@ApplicationContext context: Context): ContentResolver = context.contentResolver

    @Provides
    fun provideSplitter(): SentenceSplitter = SentenceSplitter(AndroidSentenceBreaker)

    /** Pasted texts live in the app's private storage, out of every backup, until removed from the list. */
    @Provides
    fun provideTextImporter(@ApplicationContext context: Context, store: SentenceStore, splitter: SentenceSplitter) =
        TextImporter(store, splitter, File(context.filesDir, PASTED_FOLDER))
}
