package io.github.martindavinci.lunaris.readaloud.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.engine.DirectSource
import io.github.martindavinci.lunaris.readaloud.engine.ExoClipPlayer
import io.github.martindavinci.lunaris.readaloud.engine.PreparedSource
import io.github.martindavinci.lunaris.readaloud.engine.SentenceFiles
import io.github.martindavinci.lunaris.readaloud.engine.SpeechSource
import io.github.martindavinci.lunaris.readaloud.engine.TtsHost
import io.github.martindavinci.lunaris.readaloud.service.AndroidHooks
import io.github.martindavinci.lunaris.readaloud.service.DeathMarker
import io.github.martindavinci.lunaris.readaloud.service.EventLog
import io.github.martindavinci.lunaris.readaloud.service.PreferenceMarker
import io.github.martindavinci.lunaris.readaloud.service.ReadingControls
import io.github.martindavinci.lunaris.readaloud.service.ReadingSession
import io.github.martindavinci.lunaris.readaloud.settings.AudioMode
import io.github.martindavinci.lunaris.readaloud.settings.SettingsStore
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import java.io.File
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

private const val SPEECH_FOLDER = "speech"

@Module
@InstallIn(SingletonComponent::class)
object ReadingModule {
    /** The reading outlives screens: it lives as long as the app, on the main thread. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Provides
    @Singleton
    fun provideDeathMarker(@ApplicationContext context: Context) = DeathMarker(PreferenceMarker(context))

    @Provides
    @Singleton
    fun provideHooks(@ApplicationContext context: Context, session: Provider<ReadingSession>) =
        AndroidHooks(context, session, appScope)

    @Provides
    @Singleton
    fun provideSession(
        @ApplicationContext context: Context,
        store: SentenceStore,
        settings: SettingsStore,
        hooks: AndroidHooks,
        marker: DeathMarker,
    ) = ReadingSession(
        store = store,
        settings = settings.settings,
        saveBoost = settings::setBoostOn,
        recordVoiceMax = settings::raiseVoiceMax,
        sourceFor = { mode -> source(context, mode) },
        hooks = hooks,
        marker = marker,
        log = EventLog(System::currentTimeMillis),
        scope = appScope,
        clock = android.os.SystemClock::elapsedRealtime,
        codeWord = context.getString(R.string.spoken_code),
    )

    @Provides
    fun provideControls(session: ReadingSession): ReadingControls = session

    private fun source(context: Context, mode: AudioMode): SpeechSource = when (mode) {
        AudioMode.DIRECT -> DirectSource(TtsHost(context))
        AudioMode.PREPARED ->
            PreparedSource(TtsHost(context), SentenceFiles(File(context.cacheDir, SPEECH_FOLDER)), ExoClipPlayer(context))
    }
}
