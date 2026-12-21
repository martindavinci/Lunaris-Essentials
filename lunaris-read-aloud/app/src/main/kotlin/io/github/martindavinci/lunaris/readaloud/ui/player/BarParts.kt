package io.github.martindavinci.lunaris.readaloud.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.ui.library.rateLabel
import io.github.martindavinci.lunaris.readaloud.ui.theme.onReaderBarSoft
import io.github.martindavinci.lunaris.readaloud.ui.theme.readerBarTrack

internal val BarRadius = 20.dp
internal val HandleTop = 7.dp
private val ProgressHeight = 4.5.dp
private val ProgressShape = RoundedCornerShape(2.dp)
private val HandleWidth = 40.dp
private val HandleHeight = 4.dp
private val HandleShape = RoundedCornerShape(2.dp)
private const val HANDLE_ALPHA = 0.6f
private val BoltSize = 20.dp
private val ChipHeight = 35.dp

/** The bar is drawn 10% larger than the Material defaults, for reading at arm's length. */
internal const val BAR_SCALE = 1.1f

/** How far the voice is in the chapter, 0 to 1. [sentence] counts from 1. */
internal fun chapterProgress(sentence: Int, sentences: Int): Float =
    if (sentences <= 0) 0f else (sentence.toFloat() / sentences).coerceIn(0f, 1f)

/** The chapter so far, kept clear of the bar's rounded corners. */
@Composable
internal fun ChapterLine(progress: Float, modifier: Modifier = Modifier) {
    Box(
        modifier.padding(start = BarRadius, end = BarRadius).fillMaxWidth().height(ProgressHeight)
            .background(MaterialTheme.colorScheme.readerBarTrack, ProgressShape),
    ) {
        Box(Modifier.fillMaxWidth(progress).height(ProgressHeight).background(MaterialTheme.colorScheme.primary, ProgressShape))
    }
}

/** The grab handle that says the bar can be pulled up. */
@Composable
internal fun Handle(modifier: Modifier) {
    Box(
        modifier.size(HandleWidth, HandleHeight)
            .background(MaterialTheme.colorScheme.onReaderBarSoft.copy(alpha = HANDLE_ALPHA), HandleShape),
    )
}

/** Boost on or off, with the speed it reads at now. */
@Composable
internal fun BoostChip(on: Boolean, rate: Float, onToggle: () -> Unit) {
    FilterChip(
        selected = on,
        onClick = onToggle,
        modifier = Modifier.height(ChipHeight),
        label = { Text(rateLabel(rate), style = MaterialTheme.typography.labelLarge.scaled()) },
        leadingIcon = {
            Icon(
                painterResource(if (on) R.drawable.ic_boost_on else R.drawable.ic_boost),
                contentDescription = stringResource(R.string.action_boost),
                modifier = Modifier.size(BoltSize),
            )
        },
    )
}

/** [this] at the bar's size. */
internal fun TextStyle.scaled(): TextStyle = copy(fontSize = fontSize * BAR_SCALE)
