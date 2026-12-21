package io.github.martindavinci.lunaris.readaloud.ui.library

import com.google.common.truth.Truth.assertThat
import io.github.martindavinci.lunaris.readaloud.store.Format
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Test

class ShelfTest {
    private val zone = ZoneOffset.UTC
    private val now = LocalDateTime.of(2026, 12, 21, 9, 0).toInstant(zone).toEpochMilli()
    private val hour = 3_600_000L
    private val day = 24 * hour

    private fun row(id: Long, opened: Long, progress: Float? = null, failed: Boolean = false) = LibraryRow(
        id = id, title = "Doc $id", format = Format.PASTED, started = progress != null, failed = failed, missing = false,
        progress = progress, minutesLeft = 5, openedMillis = opened, chapter = null,
    )

    @Test fun currentIsTheSessionDocument_evenWhenNotTheLatest() {
        val rows = listOf(row(1, now - hour, 0.2f), row(2, now - 2 * hour, 0.5f))
        val shelf = Shelf.of(rows, sessionDoc = 2, now = now, zone = zone)
        assertThat(shelf.current?.id).isEqualTo(2)
        assertThat(shelf.today.map { it.id }).containsExactly(1L)
    }

    @Test fun withoutASession_currentIsTheLatestStartedDocument() {
        val rows = listOf(row(1, now - hour), row(2, now - 2 * hour, 0.3f), row(3, now - 3 * hour, 0.6f))
        assertThat(Shelf.of(rows, sessionDoc = null, now = now, zone = zone).current?.id).isEqualTo(2)
    }

    @Test fun nothingStarted_noCurrent() {
        val shelf = Shelf.of(listOf(row(1, now - hour), row(2, now - 2 * hour, failed = true)), null, now, zone)
        assertThat(shelf.current).isNull()
        assertThat(shelf.today.map { it.id }).containsExactly(1L, 2L).inOrder()
    }

    @Test fun rowsSplitAtMidnight() {
        val rows = listOf(row(1, now - 8 * hour), row(2, now - 10 * hour), row(3, now - 3 * day))
        val shelf = Shelf.of(rows, null, now, zone)
        assertThat(shelf.today.map { it.id }).containsExactly(1L)
        assertThat(shelf.earlier.map { it.id }).containsExactly(2L, 3L).inOrder()
    }

    @Test fun openedLabels() {
        assertThat(Opened.of(now - hour, now, zone)).isEqualTo(Opened.Today(LocalDateTime.of(2026, 12, 21, 8, 0).toLocalTime()))
        assertThat(Opened.of(now - 10 * hour, now, zone)).isEqualTo(Opened.Yesterday)
        assertThat(Opened.of(now - 3 * day, now, zone)).isEqualTo(Opened.ThisWeek(java.time.DayOfWeek.FRIDAY))
        assertThat(Opened.of(now - 9 * day, now, zone)).isEqualTo(Opened.Older(java.time.LocalDate.of(2026, 12, 12)))
    }

    @Test fun durationsSplitIntoHours() {
        assertThat(Duration.of(9)).isEqualTo(Duration(hours = 0, minutes = 9))
        assertThat(Duration.of(130)).isEqualTo(Duration(hours = 2, minutes = 10))
        assertThat(Duration.of(0)).isEqualTo(Duration(hours = 0, minutes = 1))
    }

    @Test fun minutesLeft_atTheReadingSpeed() {
        assertThat(minutesLeft(chars = 0, rate = 1f)).isEqualTo(0)
        assertThat(minutesLeft(chars = 9_000, rate = 1f)).isEqualTo(minutesLeft(chars = 22_500, rate = 2.5f))
    }
}
