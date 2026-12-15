package io.github.martindavinci.lunaris.readaloud.ui.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.ui.theme.LunarisReadAloudTheme

private val IconSize = 28.dp
private val IconCorner = 8.dp
private val BarPadding = 16.dp
private val EmptyPadding = 32.dp

@Composable
fun LibraryRoute(onOpenSettings: () -> Unit) {
    LibraryScreen(onOpenSettings)
}

@Composable
internal fun LibraryScreen(onOpenSettings: () -> Unit) {
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = BarPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BarPadding / 2),
        ) {
            Image(
                painter = painterResource(R.drawable.lunaris_icon),
                contentDescription = null,
                modifier = Modifier.size(IconSize).clip(RoundedCornerShape(IconCorner)),
            )
            Text(
                stringResource(R.string.library_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title))
            }
        }
        Box(Modifier.fillMaxSize().padding(EmptyPadding), contentAlignment = Alignment.Center) {
            Text(
                stringResource(R.string.library_empty),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview
@Composable
private fun LibraryScreenPreview() {
    LunarisReadAloudTheme {
        Surface { LibraryScreen(onOpenSettings = {}) }
    }
}
