package io.github.martindavinci.lunaris.readaloud.ui.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.ui.theme.ReadingFont
import kotlin.math.roundToInt

private const val SMALLEST = 0.8f
private const val LARGEST = 1.6f
private const val STEP = 0.1f
private const val SAMPLE_SP = 18

/** "Aa": how large the text of the reading screen is. */
@Composable
internal fun TextSizeDialog(scale: Float, onChange: (Float) -> Unit, onDismiss: () -> Unit) {
    var value by remember { mutableFloatStateOf(scale) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reader_text_size)) },
        text = {
            Column {
                Text(stringResource(R.string.reader_text_sample), style = TextStyle(fontFamily = ReadingFont, fontSize = (SAMPLE_SP * value).sp))
                Slider(
                    value = value,
                    onValueChange = { value = (it / STEP).roundToInt() * STEP },
                    valueRange = SMALLEST..LARGEST,
                    steps = ((LARGEST - SMALLEST) / STEP).roundToInt() - 1,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onChange(value); onDismiss() }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
