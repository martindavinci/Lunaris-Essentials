package io.github.martindavinci.lunaris.readaloud.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.martindavinci.lunaris.readaloud.R

/** "3,4x" in the phone's own number format. */
@Composable
internal fun rateLabel(rate: Float): String = stringResource(R.string.rate_value, rate)
