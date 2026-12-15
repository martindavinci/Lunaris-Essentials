package io.github.martindavinci.lunaris.readaloud.service

import io.github.martindavinci.lunaris.readaloud.engine.OpenResult
import io.github.martindavinci.lunaris.readaloud.engine.SpeechSource
import io.github.martindavinci.lunaris.readaloud.player.Book
import io.github.martindavinci.lunaris.readaloud.player.EngineCommand
import io.github.martindavinci.lunaris.readaloud.player.FailReason
import io.github.martindavinci.lunaris.readaloud.player.NavigatorCache
import io.github.martindavinci.lunaris.readaloud.player.PauseReason
import io.github.martindavinci.lunaris.readaloud.player.ReadingEvent
import io.github.martindavinci.lunaris.readaloud.player.ReadingMachine
import io.github.martindavinci.lunaris.readaloud.player.ReadingState
import io.github.martindavinci.lunaris.readaloud.player.SleepTimer
import io.github.martindavinci.lunaris.readaloud.player.Status
import io.github.martindavinci.lunaris.readaloud.player.Step
import io.github.martindavinci.lunaris.readaloud.settings.AppSettings
import io.github.martindavinci.lunaris.readaloud.settings.AudioMode
import io.github.martindavinci.lunaris.readaloud.store.DocumentRecord
import io.github.martindavinci.lunaris.readaloud.store.ImportStatus
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.store.SectionInfo
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The reading, for the whole app: one document at a time, read through [ReadingMachine] by the source of
 * the audio mode chosen in the settings. Every change goes through one lock, in the order it came.
 */
class ReadingSession(
    private val store: SentenceStore,
    private val settings: Flow<AppSettings>,
    private val saveBoost: suspend (Boolean) -> Unit,
    recordVoiceMax: suspend (String, Float) -> Unit,
    private val sourceFor: (AudioMode) -> SpeechSource,
    private val hooks: SessionHooks,
    private val marker: DeathMarker,
    override val log: EventLog,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
    codeWord: String,
) : ReadingControls {
    private val machine = ReadingMachine(codeWord)
    private val navigator = NavigatorCache(codeWord)
    private val lock = Mutex()
    private val focus = FocusPolicy()
    private val sleep = SleepTimer()
    private val voices = SessionVoices(recordVoiceMax, scope)
    private val _state = MutableStateFlow(SessionUi())
    override val state: StateFlow<SessionUi> = _state.asStateFlow()

    private var doc: DocumentRecord? = null
    private var sections: List<SectionInfo> = emptyList()
    private var reading: ReadingState? = null
    private var source: SpeechSource? = null
    private var sourceJob: Job? = null
    private var ticker: Job? = null
    private var alarmOn = true
    private var stopped = false

    init {
        scope.launch {
            settings.collect { s ->
                lock.withLock {
                    alarmOn = s.alarmOnFailure
                    val voiceChanged = voices.update(s.voices)
                    val current = reading ?: return@withLock
                    if (voiceChanged && source != null) reopen()
                    reading = reading?.copy(stopAtSectionEnd = s.stopAtChapterEnd)
                    if (current.normalRate != s.normalRate || current.boostRate != s.boostRate) {
                        dispatch(ReadingEvent.SetRates(s.normalRate, s.boostRate))
                    }
                }
            }
        }
    }

    override suspend fun play(docId: Long, place: Place?) = lock.withLock {
        if (doc?.id != docId || reading == null) load(docId) ?: return@withLock
        place?.let { dispatch(ReadingEvent.Tap(it)) }
        val opened = ensureSource() ?: return@withLock
        if (!opened) return@withLock
        dispatch(ReadingEvent.Play)
    }

    /** Play for the document already loaded. */
    override suspend fun resume() {
        doc?.id?.let { play(it, null) }
    }

    override suspend fun pause() = lock.withLock {
        focus.userPaused()
        dispatch(ReadingEvent.Pause(PauseReason.USER))
    }

    /** Pause and let go of everything: the notification goes away. */
    override suspend fun stop() = lock.withLock {
        focus.userPaused()
        dispatch(ReadingEvent.Pause(PauseReason.USER))
        closeSource()
        hooks.reading(false)
        hooks.holdFocus(false)
        reading = reading?.copy(status = Status.Idle)
        stopped = true
        publish()
    }

    override suspend fun tap(place: Place) = lock.withLock { dispatch(ReadingEvent.Tap(place)) }

    override suspend fun skip(step: Step, forward: Boolean) = lock.withLock { dispatch(ReadingEvent.Skip(step, forward)) }

    override suspend fun toggleBoost() {
        val on = lock.withLock {
            dispatch(ReadingEvent.ToggleBoost)
            reading?.boostOn
        } ?: return
        saveBoost(on)
    }

    override suspend fun setSleepTimer(millis: Long?) = lock.withLock {
        sleep.set(millis)
        if (reading?.isActive == true) sleep.run(clock())
    }

    suspend fun focusChanged(change: FocusChange) = lock.withLock {
        when (val action = focus.onChange(change, reading?.isActive == true)) {
            is FocusAction.Pause -> dispatch(ReadingEvent.Pause(action.reason))
            FocusAction.Resume -> if (ensureSource() == true) dispatch(ReadingEvent.Play)
            FocusAction.None -> Unit
        }
    }

    /** An import stored more of [docId]: if it is the one loaded, the reading goes on into it. */
    suspend fun textArrived(docId: Long) = lock.withLock {
        if (doc?.id != docId) return@withLock
        val record = store.document(docId) ?: return@withLock
        sections = store.sections(docId)
        val book = Book(sections.map { store.blocks(docId, it.index) }, complete = record.status !is ImportStatus.Importing)
        dispatch(ReadingEvent.TextArrived(book))
    }

    private suspend fun load(docId: Long): Unit? {
        if (reading?.isActive == true) dispatch(ReadingEvent.Pause(PauseReason.USER))
        closeSource()
        val record = store.document(docId) ?: return null
        val s = settings.first()
        sections = store.sections(docId)
        val book = Book(sections.map { store.blocks(docId, it.index) }, complete = record.status !is ImportStatus.Importing)
        doc = record
        reading = ReadingState(
            book = book, place = navigator.of(book).nearest(record.place), normalRate = s.normalRate,
            boostRate = s.boostRate, boostOn = s.boostOn, stopAtSectionEnd = s.stopAtChapterEnd,
        )
        publish()
        return Unit
    }

    /** The source of the current mode, open; false when it cannot read (the state says why), null without a document. */
    private suspend fun ensureSource(): Boolean? {
        val current = reading ?: return null
        if (source != null) return true
        val created = sourceFor(settings.first().audioMode)
        val result = created.open(voices.choiceFor(doc), current.rate)
        if (result !is OpenResult.Ready) {
            created.close()
            val reason = if (result is OpenResult.NoVoice) FailReason.NO_VOICE else FailReason.ENGINE_SILENT
            reading = current.copy(status = Status.Failed(reason))
            publish()
            return false
        }
        voices.current = result.voice?.name
        log.note("Voice ${result.voice?.name ?: "default"}")
        source = created
        reading = current.copy(networkVoice = created.usesNetwork, onFallbackVoice = false)
        sourceJob = scope.launch { created.events.collect { event -> lock.withLock { dispatch(event) } } }
        return true
    }

    /** Another voice was chosen: the sentence being read starts again with it. */
    private suspend fun reopen() {
        val wasActive = reading?.isActive == true
        if (wasActive) dispatch(ReadingEvent.Pause(PauseReason.USER))
        closeSource()
        if (wasActive && ensureSource() == true) dispatch(ReadingEvent.Play)
    }

    private fun closeSource() {
        sourceJob?.cancel()
        source?.close()
        source = null
    }

    private suspend fun dispatch(event: ReadingEvent) {
        val current = reading ?: return
        val wasActive = current.isActive
        log.event(event)
        val (next, commands) = machine.reduce(current, event, clock())
        reading = next
        if (event is ReadingEvent.EngineDone && next !== current) voices.finished(current.rate)
        val replies = commands.mapNotNull { run(it) }
        if (next.isActive) stopped = false
        if (next.isActive != wasActive) activeChanged(next.isActive)
        publish()
        replies.forEach { dispatch(it) }
    }

    /** Runs [command]; the answer the machine is waiting for, if it waits for one, comes back to be dispatched. */
    private suspend fun run(command: EngineCommand): ReadingEvent? {
        log.command(command)
        when (command) {
            is EngineCommand.Speak -> source?.enqueue(command.id, command.text, command.rate)
            EngineCommand.Flush -> source?.flush()
            EngineCommand.RecreateEngine -> return ReadingEvent.EngineRestarted(source?.recreate() == true)
            EngineCommand.FallbackVoice -> {
                val fallback = source?.useFallbackVoice() ?: return ReadingEvent.NoOfflineVoice
                voices.current = fallback.name
                reading = reading?.copy(networkVoice = false)
            }
            EngineCommand.PlayAlarm -> if (alarmOn) hooks.alarm()
            is EngineCommand.SavePlace -> doc?.id?.let { id -> scope.launch { store.savePlace(id, command.place) } }
        }
        return null
    }

    private fun activeChanged(active: Boolean) {
        val id = doc?.id
        if (active && id != null) marker.reading(id) else marker.stopped()
        if (active) sleep.run(clock()) else sleep.hold(clock())
        hooks.reading(active)
        hooks.holdFocus(active || focus.waitingToResume)
        ticker?.cancel()
        ticker = if (active) scope.launch { tick() } else null
    }

    private suspend fun tick() {
        while (true) {
            delay(TICK_MS)
            lock.withLock {
                hooks.stillReading()
                dispatch(if (sleep.poll(clock())) ReadingEvent.SleepEnded else ReadingEvent.Tick)
            }
        }
    }

    private fun publish() {
        val current = reading ?: return
        _state.value = SessionText.ui(doc, sections, current, navigator.of(current.book), stopped)
    }

    private companion object {
        const val TICK_MS = 500L
    }
}
