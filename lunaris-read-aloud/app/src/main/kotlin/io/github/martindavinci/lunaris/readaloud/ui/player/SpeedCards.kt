package io.github.martindavinci.lunaris.readaloud.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.settings.AppSettings
import io.github.martindavinci.lunaris.readaloud.ui.library.rateLabel
import kotlin.math.roundToInt

private val CardShape = RoundedCornerShape(16.dp)
private val CardPadding = 12.dp
private val CardSpacing = 8.dp
private val SelectedBorder = 2.dp
private const val STEP = 0.1f

/** Normal and Boost speed: tap a card to pick which one the slider and the minus and plus buttons change. */
@Composable
internal fun SpeedCards(settings: AppSettings, boostOn: Boolean, onChange: (normal: Float, boost: Float) -> Unit) {
    var editingBoost by remember { mutableStateOf(boostOn) }
    // While dragging only the slider moves: the reading restarts its sentence once, when the finger lifts.
    var draft by remember { mutableStateOf<Float?>(null) }
    val value = if (editingBoost) settings.boostRate else settings.normalRate
    fun set(rate: Float) {
        val snapped = ((rate / STEP).roundToInt() * STEP).coerceIn(AppSettings.MIN_RATE, AppSettings.MAX_RATE)
        if (editingBoost) onChange(settings.normalRate, snapped) else onChange(snapped, settings.boostRate)
    }
    Column(verticalArrangement = Arrangement.spacedBy(CardSpacing)) {
        Text(stringResource(R.string.player_speed_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(CardSpacing)) {
            SpeedCard(stringResource(R.string.player_normal), settings.normalRate, !editingBoost, Modifier.weight(1f)) { editingBoost = false }
            SpeedCard(stringResource(R.string.action_boost), settings.boostRate, editingBoost, Modifier.weight(1f)) { editingBoost = true }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedIconButton(onClick = { set(value - STEP) }) {
                Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.player_slower))
            }
            Slider(
                value = draft ?: value,
                onValueChange = { draft = it },
                onValueChangeFinished = {
                    draft?.let(::set)
                    draft = null
                },
                valueRange = AppSettings.MIN_RATE..AppSettings.MAX_RATE,
                modifier = Modifier.weight(1f).padding(horizontal = CardSpacing),
            )
            OutlinedIconButton(onClick = { set(value + STEP) }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.player_faster))
            }
        }
    }
}

@Composable
private fun SpeedCard(label: String, rate: Float, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CardShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        border = if (selected) BorderStroke(SelectedBorder, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(Modifier.padding(CardPadding)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(rateLabel(rate), style = MaterialTheme.typography.headlineSmall)
        }
    }
}
