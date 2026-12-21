package io.github.martindavinci.lunaris.readaloud.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.store.Format
import io.github.martindavinci.lunaris.readaloud.ui.theme.iconTile
import kotlin.math.roundToInt

private val TileSize = 36.dp
private val TileIcon = 20.dp
private val TileShape = RoundedCornerShape(10.dp)
private val RowPadding = 16.dp
private val RowVertical = 9.dp
private val RowSpacing = 14.dp
private val RingSize = 36.dp
private val RingStroke = 3.dp
private const val PERCENT = 100
private const val SEPARATOR = " · "

/** A document: a tap reads it, a long press offers to remove it. A missing file offers "Find". */
@Composable
internal fun LibraryRowItem(row: LibraryRow, onPlay: () -> Unit, onRemove: () -> Unit, onFind: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .combinedClickable(onClick = onPlay, onLongClick = onRemove, onLongClickLabel = stringResource(R.string.library_remove))
            .padding(horizontal = RowPadding, vertical = RowVertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowSpacing),
    ) {
        KindTile(row.format)
        Column(Modifier.weight(1f)) {
            Text(row.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                rowLine(row),
                style = MaterialTheme.typography.bodySmall,
                color = if (row.missing || row.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            row.missing -> TextButton(onClick = onFind) { Text(stringResource(R.string.library_find)) }
            row.progress != null -> Ring(row.progress)
            !row.failed -> Text(
                stringResource(R.string.library_not_started),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** What kind of document it is, as a small icon. */
@Composable
internal fun KindTile(format: Format) {
    Box(Modifier.size(TileSize).background(MaterialTheme.colorScheme.iconTile, TileShape), contentAlignment = Alignment.Center) {
        Icon(kindIcon(format), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(TileIcon))
    }
}

private fun kindIcon(format: Format): ImageVector = when (format) {
    Format.PASTED -> Icons.Outlined.ContentPaste
    Format.EPUB -> Icons.AutoMirrored.Outlined.MenuBook
    Format.TEXT, Format.MARKDOWN, Format.PDF -> Icons.Outlined.Description
}

/** How far the voice is, as a ring with the percentage inside. */
@Composable
private fun Ring(progress: Float) {
    Box(Modifier.size(RingSize), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { progress },
            modifier = Modifier.size(RingSize),
            strokeWidth = RingStroke,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
        )
        Text(
            stringResource(R.string.progress_percent, (progress * PERCENT).roundToInt()),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "Pasted · 9 min · today, 8:02", or what went wrong. */
@Composable
private fun rowLine(row: LibraryRow): String = when {
    row.failed -> stringResource(R.string.library_failed)
    row.missing -> stringResource(R.string.library_missing)
    else -> listOf(kindText(row.format), durationText(row.minutesLeft), openedText(row.openedMillis)).joinToString(SEPARATOR)
}
