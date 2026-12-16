package io.github.martindavinci.lunaris.readaloud.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class SettingsStore @Inject constructor(private val dataStore: DataStore<Preferences>) {

    val settings: Flow<AppSettings> = dataStore.dataOrEmpty().map { prefs ->
        val defaults = AppSettings()
        AppSettings(
            theme = ThemeMode.entries.firstOrNull { it.name == prefs[THEME] } ?: defaults.theme,
            normalRate = prefs[NORMAL_RATE]?.let(::clampRate) ?: defaults.normalRate,
            boostRate = prefs[BOOST_RATE]?.let(::clampRate) ?: defaults.boostRate,
            boostOn = prefs[BOOST_ON] ?: defaults.boostOn,
            audioMode = AudioMode.entries.firstOrNull { it.name == prefs[AUDIO_MODE] } ?: defaults.audioMode,
            alarmOnFailure = prefs[ALARM] ?: defaults.alarmOnFailure,
            stopAtChapterEnd = prefs[CHAPTER_END] ?: defaults.stopAtChapterEnd,
            followEachParagraph = prefs[FOLLOW] ?: defaults.followEachParagraph,
            textScale = prefs[TEXT_SCALE] ?: defaults.textScale,
            voices = PairList.read(prefs[VOICES]),
            voiceMax = PairList.read(prefs[VOICE_MAX]).mapNotNull { (k, v) -> v.toFloatOrNull()?.let { k to it } }.toMap(),
        )
    }

    suspend fun setTheme(theme: ThemeMode) = dataStore.editIfPossible { it[THEME] = theme.name }

    suspend fun setNormalRate(rate: Float) = dataStore.editIfPossible { it[NORMAL_RATE] = clampRate(rate) }

    suspend fun setBoostRate(rate: Float) = dataStore.editIfPossible { it[BOOST_RATE] = clampRate(rate) }

    suspend fun setBoostOn(on: Boolean) = dataStore.editIfPossible { it[BOOST_ON] = on }

    suspend fun setAudioMode(mode: AudioMode) = dataStore.editIfPossible { it[AUDIO_MODE] = mode.name }

    suspend fun setAlarmOnFailure(on: Boolean) = dataStore.editIfPossible { it[ALARM] = on }

    suspend fun setStopAtChapterEnd(on: Boolean) = dataStore.editIfPossible { it[CHAPTER_END] = on }

    suspend fun setFollowEachParagraph(on: Boolean) = dataStore.editIfPossible { it[FOLLOW] = on }

    suspend fun setTextScale(scale: Float) = dataStore.editIfPossible { it[TEXT_SCALE] = scale }

    /** One voice per language: choosing another for the same language replaces it. */
    suspend fun setVoice(lang: String, voice: String) = dataStore.editIfPossible {
        it[VOICES] = PairList.write(PairList.read(it[VOICES]) + (lang to voice))
    }

    /** Remembers [rate] for [voice] if it is faster than any it read at before. */
    suspend fun raiseVoiceMax(voice: String, rate: Float) = dataStore.editIfPossible { prefs ->
        val known = PairList.read(prefs[VOICE_MAX])
        if ((known[voice]?.toFloatOrNull() ?: 0f) < rate) prefs[VOICE_MAX] = PairList.write(known + (voice to rate.toString()))
    }

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val NORMAL_RATE = floatPreferencesKey("normal_rate")
        val BOOST_RATE = floatPreferencesKey("boost_rate")
        val BOOST_ON = booleanPreferencesKey("boost_on")
        val AUDIO_MODE = stringPreferencesKey("audio_mode")
        val ALARM = booleanPreferencesKey("alarm_on_failure")
        val CHAPTER_END = booleanPreferencesKey("stop_at_chapter_end")
        val FOLLOW = booleanPreferencesKey("follow_each_paragraph")
        val TEXT_SCALE = floatPreferencesKey("text_scale")
        val VOICES = stringPreferencesKey("voices")
        val VOICE_MAX = stringPreferencesKey("voice_max")

        fun clampRate(rate: Float) = rate.coerceIn(AppSettings.MIN_RATE, AppSettings.MAX_RATE)
    }
}
