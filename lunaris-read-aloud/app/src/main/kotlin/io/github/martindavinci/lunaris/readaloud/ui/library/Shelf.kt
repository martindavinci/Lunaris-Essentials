package io.github.martindavinci.lunaris.readaloud.ui.library

import io.github.martindavinci.lunaris.readaloud.player.ReadingMachine
import io.github.martindavinci.lunaris.readaloud.store.Format
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * One document of the list. [missing]: its file is gone; the text stays readable, "Find" opens it again.
 * [progress] is null until the voice has started it; [minutesLeft] is at the speed in use now.
 */
data class LibraryRow(
    val id: Long,
    val title: String,
    val format: Format,
    val started: Boolean,
    val failed: Boolean,
    val missing: Boolean,
    val progress: Float? = null,
    val minutesLeft: Int = 0,
    val openedMillis: Long = 0,
    val chapter: String? = null,
)

/** The list as shown: the document to continue on top, then the others opened today and before. */
data class Shelf(val current: LibraryRow? = null, val today: List<LibraryRow> = emptyList(), val earlier: List<LibraryRow> = emptyList()) {
    companion object {
        /** [rows] newest first. The reading under way comes first, otherwise the latest document already started. */
        fun of(rows: List<LibraryRow>, sessionDoc: Long?, now: Long, zone: ZoneId): Shelf {
            val current = rows.firstOrNull { it.id == sessionDoc }
                ?: rows.firstOrNull { it.progress != null && !it.failed && !it.missing }
            val today = day(now, zone)
            val (opened, before) = rows.filter { it.id != current?.id }.partition { day(it.openedMillis, zone) == today }
            return Shelf(current, opened, before)
        }
    }
}

/** When a document was last opened, as the list says it. */
sealed interface Opened {
    data class Today(val time: LocalTime) : Opened
    data object Yesterday : Opened
    data class ThisWeek(val day: DayOfWeek) : Opened
    data class Older(val date: LocalDate) : Opened

    companion object {
        private const val WEEK_DAYS = 7L

        fun of(millis: Long, now: Long, zone: ZoneId): Opened {
            val day = day(millis, zone)
            val today = day(now, zone)
            return when {
                day == today -> Today(Instant.ofEpochMilli(millis).atZone(zone).toLocalTime())
                day == today.minusDays(1) -> Yesterday
                day.isAfter(today.minusDays(WEEK_DAYS)) -> ThisWeek(day.dayOfWeek)
                else -> Older(day)
            }
        }
    }
}

/** A time to read, in hours and minutes; never under a minute. */
data class Duration(val hours: Int, val minutes: Int) {
    companion object {
        private const val HOUR = 60

        fun of(minutes: Int): Duration = minutes.coerceAtLeast(1).let { Duration(it / HOUR, it % HOUR) }
    }
}

private const val SECONDS = 60f

/** Minutes to read [chars] at [rate], with the voice's usual pace. */
fun minutesLeft(chars: Long, rate: Float): Int = (chars / (ReadingMachine.SEED_CHARS_PER_SECOND * rate) / SECONDS).roundToInt()

private fun day(millis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
