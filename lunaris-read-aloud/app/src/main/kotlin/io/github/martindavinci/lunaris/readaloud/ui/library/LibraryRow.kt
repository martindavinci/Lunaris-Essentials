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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.store.Format

private val BadgeSize = 44.dp
private val BadgeShape = RoundedCornerShape(10.dp)
private val RowPadding = 16.dp
private val RowVertical = 10.dp
private val RowSpacing = 14.dp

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
        Box(
            Modifier.size(BadgeSize).background(MaterialTheme.colorScheme.secondaryContainer, BadgeShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                formatLabel(row.format),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(row.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                rowLine(row),
                style = MaterialTheme.typography.bodyMedium,
                color = if (row.missing || row.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (row.missing) TextButton(onClick = onFind) { Text(stringResource(R.string.library_find)) }
    }
}

@Composable
private fun formatLabel(format: Format): String = when (format) {
    Format.TEXT, Format.PASTED -> stringResource(R.string.format_text)
    Format.MARKDOWN -> stringResource(R.string.format_markdown)
    Format.EPUB -> stringResource(R.string.format_epub)
    Format.PDF -> stringResource(R.string.format_pdf)
}

@Composable
private fun rowLine(row: LibraryRow): String = when {
    row.failed -> stringResource(R.string.library_failed)
    row.missing -> stringResource(R.string.library_missing)
    row.started -> stringResource(R.string.library_started)
    else -> stringResource(R.string.library_not_started)
}
