package io.github.martindavinci.lunaris.readaloud.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.store.BlockKind
import io.github.martindavinci.lunaris.readaloud.store.Place
import io.github.martindavinci.lunaris.readaloud.ui.theme.ReadingFont
import io.github.martindavinci.lunaris.readaloud.ui.theme.onSentence
import io.github.martindavinci.lunaris.readaloud.ui.theme.sentence

private val SidePadding = 20.dp
private val BlockSpacing = 14.dp
private val CodePadding = 12.dp
private val CodeShape = RoundedCornerShape(12.dp)
private const val BODY_SP = 18
private const val LINE_HEIGHT_EM = 1.6
private const val HEADING_STEP_SP = 2
private const val HEADING_LEVELS = 4
private const val BULLET = "•  "

/** The document as blocks; every sentence answers a tap, the one being read is highlighted. */
@Composable
internal fun BlockList(
    state: ReaderUiState,
    listState: LazyListState,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onTap: (Place) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale = state.settings.textScale
    LazyColumn(modifier, state = listState, contentPadding = PaddingValues(SidePadding, SidePadding, SidePadding, bottomPadding)) {
        itemsIndexed(state.items, key = { _, item -> "${item.section}:${item.block}" }) { index, item ->
            val highlight = if (index == state.current) state.sentence else null
            Column(Modifier.padding(bottom = BlockSpacing)) {
                if (item.spoken) SpokenBlock(item, highlight, scale, onTap) else ShownOnlyBlock(item, scale)
            }
        }
    }
}

@Composable
private fun SpokenBlock(item: ReaderItem, highlight: Int?, scale: Float, onTap: (Place) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text = sentences(item, highlight, SpanStyle(background = colors.sentence, color = colors.onSentence), onTap)
    val heading = item.kind == BlockKind.HEADING
    val size = if (heading) BODY_SP + HEADING_STEP_SP * (HEADING_LEVELS - item.level.coerceIn(1, HEADING_LEVELS)) else BODY_SP
    Text(
        text,
        style = TextStyle(
            fontFamily = ReadingFont,
            fontSize = (size * scale).sp,
            lineHeight = LINE_HEIGHT_EM.em,
            fontWeight = if (heading) FontWeight.SemiBold else FontWeight.Normal,
            color = colors.onBackground,
        ),
    )
}

/** Code and formulas: kept on screen as written, and said to be skipped by the voice. */
@Composable
private fun ShownOnlyBlock(item: ReaderItem, scale: Float) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh, CodeShape).padding(CodePadding)) {
        Text(item.text, fontFamily = FontFamily.Monospace, fontSize = (BODY_SP * scale * CODE_SCALE).sp)
        Text(
            stringResource(R.string.reader_not_spoken),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val CODE_SCALE = 0.8f

private fun sentences(item: ReaderItem, highlight: Int?, current: SpanStyle, onTap: (Place) -> Unit): AnnotatedString =
    buildAnnotatedString {
        if (item.kind == BlockKind.ITEM) append(BULLET)
        var at = 0
        item.sentences.forEachIndexed { i, range ->
            if (range.first > at) append(item.text.substring(at, range.first))
            val link = LinkAnnotation.Clickable(
                tag = "$i",
                styles = TextLinkStyles(SpanStyle(color = Color.Unspecified)),
                linkInteractionListener = { onTap(Place(item.section, item.block, i)) },
            )
            withLink(link) {
                if (i == highlight) withStyle(current) { append(item.text.substring(range)) } else append(item.text.substring(range))
            }
            at = range.last + 1
        }
        if (at < item.text.length) append(item.text.substring(at))
    }
