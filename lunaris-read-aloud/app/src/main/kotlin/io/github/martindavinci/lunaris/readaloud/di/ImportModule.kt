package io.github.martindavinci.lunaris.readaloud.di

import android.content.ContentResolver
import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.importer.DocumentOpener
import io.github.martindavinci.lunaris.readaloud.importer.EpubImporter
import io.github.martindavinci.lunaris.readaloud.importer.IngestPage
import io.github.martindavinci.lunaris.readaloud.importer.PdfImporter
import io.github.martindavinci.lunaris.readaloud.importer.PdfReader
import io.github.martindavinci.lunaris.readaloud.importer.SafeArchive
import io.github.martindavinci.lunaris.readaloud.importer.SectionReaders
import io.github.martindavinci.lunaris.readaloud.importer.TextImporter
import io.github.martindavinci.lunaris.readaloud.service.ReadingSession
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import io.github.martindavinci.lunaris.readaloud.text.AndroidSentenceBreaker
import io.github.martindavinci.lunaris.readaloud.text.SentenceSplitter
import java.io.File
import javax.inject.Named
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

private const val PASTED_FOLDER = "pasted"
private const val BOOKS_FOLDER = "books"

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

    /** A book being imported is kept here until it is all in the store; an import stopped halfway goes on from it. */
    @Provides
    @Named(DocumentOpener.BOOKS)
    fun provideBooksDir(@ApplicationContext context: Context) = File(context.filesDir, BOOKS_FOLDER)

    @Provides
    @Singleton
    fun provideEpubImporter(
        @ApplicationContext context: Context,
        store: SentenceStore,
        splitter: SentenceSplitter,
        session: Provider<ReadingSession>,
    ): EpubImporter {
        val readers = object : SectionReaders {
            override suspend fun open(archive: SafeArchive) = IngestPage.open(context, archive)
        }
        return EpubImporter(store, splitter, readers, importScope) { session.get().textArrived(it) }
    }

    /** A whole PDF is read on its own page, closed when done; "Page 24 has no text" stands for a page that is a picture. */
    @Provides
    fun providePdfImporter(@ApplicationContext context: Context, store: SentenceStore, splitter: SentenceSplitter): PdfImporter {
        val reader = PdfReader { file, password -> IngestPage.readPdf(context, file, password) }
        return PdfImporter(store, splitter, reader) { page -> context.getString(R.string.pdf_page_without_text, page) }
    }

    private val importScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}
