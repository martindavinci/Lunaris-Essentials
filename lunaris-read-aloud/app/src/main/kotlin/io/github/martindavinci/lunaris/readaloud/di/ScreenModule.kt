package io.github.martindavinci.lunaris.readaloud.di

import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.Context
import androidx.core.net.toUri
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.importer.DocumentOpener
import io.github.martindavinci.lunaris.readaloud.importer.LockedPdf
import io.github.martindavinci.lunaris.readaloud.importer.OpenOutcome
import io.github.martindavinci.lunaris.readaloud.ui.incoming.IncomingSources
import io.github.martindavinci.lunaris.readaloud.ui.incoming.IncomingViewModel
import io.github.martindavinci.lunaris.readaloud.engine.TtsHost
import io.github.martindavinci.lunaris.readaloud.ui.library.FileCheck
import io.github.martindavinci.lunaris.readaloud.ui.voice.VoiceSampler
import io.github.martindavinci.lunaris.readaloud.ui.voice.VoiceSource
import io.github.martindavinci.lunaris.readaloud.ui.voice.VoiceViewModel
import java.io.FileNotFoundException
import javax.inject.Named

@Module
@InstallIn(SingletonComponent::class)
object ScreenModule {

    @Provides
    @Named(IncomingViewModel.UNTITLED)
    fun provideUntitled(@ApplicationContext context: Context): String = context.getString(R.string.untitled)

    /** The clipboard is read only when the person taps Paste, never in the background. */
    @Provides
    fun provideSources(@ApplicationContext context: Context, opener: DocumentOpener): IncomingSources =
        object : IncomingSources {
            override fun clipboard(): String? {
                val clip = context.getSystemService(ClipboardManager::class.java).primaryClip ?: return null
                if (clip.itemCount == 0) return null
                return clip.getItemAt(0).coerceToText(context)?.toString()
            }

            override suspend fun open(uri: String, mime: String?): OpenOutcome = opener.open(uri.toUri(), mime)

            override suspend fun unlock(pdf: LockedPdf, password: String): OpenOutcome = opener.unlock(pdf, password)

            override fun forget(pdf: LockedPdf) = opener.forget(pdf)
        }

    @Provides
    @Named(VoiceViewModel.SAMPLE_TEXT)
    fun provideSampleText(@ApplicationContext context: Context): String = context.getString(R.string.reader_text_sample)

    /** Unscoped: each voice screen gets its own engine and shuts it down when it goes away. */
    @Provides
    fun provideVoiceSource(@ApplicationContext context: Context): VoiceSource = VoiceSampler(TtsHost(context))

    @Provides
    fun provideFileCheck(resolver: ContentResolver): FileCheck = FileCheck { uri ->
        try {
            resolver.openFileDescriptor(uri.toUri(), "r")?.use { true } ?: false
        } catch (_: FileNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }
}
