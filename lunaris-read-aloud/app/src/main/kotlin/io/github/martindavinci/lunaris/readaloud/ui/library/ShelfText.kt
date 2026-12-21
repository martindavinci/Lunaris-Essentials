package io.github.martindavinci.lunaris.readaloud.ui.library

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.store.Format
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

private const val DAY_AND_MONTH = "dMMM"

/** "2 h 10 min" or "9 min". */
@Composable
internal fun durationText(minutes: Int): String {
    val d = Duration.of(minutes)
    return if (d.hours > 0) stringResource(R.string.library_hours_minutes, d.hours, d.minutes)
    else pluralStringResource(R.plurals.reader_minutes, d.minutes, d.minutes)
}

/** "today, 8:02", "yesterday", "Monday" or "14 Dec", in the phone's language. */
@Composable
internal fun openedText(millis: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return when (val opened = Opened.of(millis, System.currentTimeMillis(), ZoneId.systemDefault())) {
        is Opened.Today -> stringResource(
            R.string.library_opened_today,
            opened.time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)),
        )
        Opened.Yesterday -> stringResource(R.string.library_opened_yesterday)
        is Opened.ThisWeek -> opened.day.getDisplayName(TextStyle.FULL_STANDALONE, locale)
        is Opened.Older -> opened.date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, DAY_AND_MONTH), locale))
    }
}

@Composable
internal fun kindText(format: Format): String = stringResource(
    when (format) {
        Format.PASTED -> R.string.kind_pasted
        Format.TEXT -> R.string.kind_text
        Format.MARKDOWN -> R.string.kind_markdown
        Format.EPUB -> R.string.kind_epub
        Format.PDF -> R.string.kind_pdf
    },
)
