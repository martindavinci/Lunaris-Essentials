package io.github.martindavinci.lunaris.readaloud.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.martindavinci.lunaris.readaloud.player.ReadingMachine
import io.github.martindavinci.lunaris.readaloud.player.Status
import io.github.martindavinci.lunaris.readaloud.player.Step
import io.github.martindavinci.lunaris.readaloud.service.ReadingControls
import io.github.martindavinci.lunaris.readaloud.service.SessionUi
import io.github.martindavinci.lunaris.readaloud.settings.AppSettings
import io.github.martindavinci.lunaris.readaloud.settings.SettingsStore
import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.store.SentenceStore
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A block as the reading screen shows it. [spoken]: false for code and formulas, shown but not read. */
data class ReaderItem(
    val section: Int,
    val block: Int,
    val kind: BlockKind,
    val level: Int,
    val text: String,
    val sentences: List<IntRange>,
    val spoken: Boolean,
)

enum class SleepChoice(val minutes: Int?) { OFF(null), MINUTES_15(15), MINUTES_30(30), MINUTES_60(60), CHAPTER_END(null) }

data class ReaderUiState(
    val session: SessionUi = SessionUi(),
    val items: List<ReaderItem> = emptyList(),
    /** Index in [items] of the block being read, and of its sentence. */
    val current: Int? = null,
    val sentence: Int? = null,
    val sentenceInChapter: Int = 0,
    val sentencesInChapter: Int = 0,
    val minutesLeftInChapter: Int = 0,
    /** While paused: the start of the sentence the reading resumes from. */
    val resumeFrom: String? = null,
    val settings: AppSettings = AppSettings(),
    val sleep: SleepChoice = SleepChoice.OFF,
)

sealed interface ReaderAction {
    data class Tap(val place: Place) : ReaderAction
    data object PlayPause : ReaderAction
    data object ToggleBoost : ReaderAction
    data class Skip(val step: Step, val forward: Boolean) : ReaderAction
    data class SetRates(val normal: Float, val boost: Float) : ReaderAction
    data class Sleep(val choice: SleepChoice) : ReaderAction
    data class TextScale(val scale: Float) : ReaderAction
    data object Stop : ReaderAction
}

@HiltViewModel
class ReaderViewModel @Inject constructor(
    private val store: SentenceStore,
    private val controls: ReadingControls,
    private val settingsStore: SettingsStore,
) : ViewModel() {
    private val sleep = MutableStateFlow(SleepChoice.OFF)
    private val settings = settingsStore.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    private val items = controls.state.map { it.docId to it.sections }.distinctUntilChanged()
        .map { (id, _) -> id?.let { load(it) }.orEmpty() }

    val state: StateFlow<ReaderUiState> = combine(controls.state, items, settings, sleep) { session, items, settings, sleep ->
        ReaderState.of(session, items, settings, sleep)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ReaderUiState())

    fun onAction(action: ReaderAction) {
        viewModelScope.launch {
            when (action) {
                is ReaderAction.Tap -> controls.tap(action.place)
                ReaderAction.PlayPause -> if (controls.state.value.reading) controls.pause() else controls.resume()
                ReaderAction.ToggleBoost -> controls.toggleBoost()
                is ReaderAction.Skip -> controls.skip(action.step, action.forward)
                is ReaderAction.SetRates -> {
                    settingsStore.setNormalRate(action.normal)
                    settingsStore.setBoostRate(action.boost)
                }
                is ReaderAction.Sleep -> setSleep(action.choice)
                is ReaderAction.TextScale -> settingsStore.setTextScale(action.scale)
                ReaderAction.Stop -> controls.stop()
            }
        }
    }

    private suspend fun setSleep(choice: SleepChoice) {
        sleep.value = choice
        controls.setSleepTimer(choice.minutes?.let { it * MINUTE })
        settingsStore.setStopAtChapterEnd(choice == SleepChoice.CHAPTER_END)
    }

    private suspend fun load(docId: Long): List<ReaderItem> = store.sections(docId).flatMap { section ->
        store.blocks(docId, section.index).mapIndexed { b, block ->
            val shownOnly = block.kind == BlockKind.CODE || block.kind == BlockKind.FORMULA
            ReaderItem(section.index, b, block.kind, block.level, block.text, block.sentences, spoken = !shownOnly)
        }
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}

/** The numbers of the reading screen, from the session and the blocks. */
internal object ReaderState {
    private const val RESUME_CHARS = 40
    private const val SECONDS = 60f

    fun of(session: SessionUi, items: List<ReaderItem>, settings: AppSettings, sleep: SleepChoice): ReaderUiState {
        val place = session.place
        val current = place?.let { p -> items.indexOfFirst { it.section == p.section && it.block == p.block } }?.takeIf { it >= 0 }
        val chapter = items.filter { it.section == place?.section && it.spoken }
        val before = chapter.takeWhile { it.block < (place?.block ?: 0) }
        val sentenceInChapter = before.sumOf { it.sentences.size } + (place?.sentence ?: 0) + 1
        val left = chapter.dropWhile { it.block < (place?.block ?: 0) }.sumOf { it.text.length }
        val sentenceText = current?.let { items[it] }?.let { item -> place?.sentence?.let { item.sentences.getOrNull(it) }?.let(item.text::substring) }
        val paused = session.status is Status.Paused || session.status == Status.Idle
        return ReaderUiState(
            session = session, items = items, current = current, sentence = place?.sentence,
            sentenceInChapter = sentenceInChapter, sentencesInChapter = chapter.sumOf { it.sentences.size },
            minutesLeftInChapter = (left / (ReadingMachine.SEED_CHARS_PER_SECOND * session.rate) / SECONDS).roundToInt(),
            resumeFrom = sentenceText?.takeIf { paused }?.let { if (it.length > RESUME_CHARS) it.take(RESUME_CHARS).trimEnd() + "…" else it },
            settings = settings, sleep = if (settings.stopAtChapterEnd) SleepChoice.CHAPTER_END else sleep,
        )
    }
}
