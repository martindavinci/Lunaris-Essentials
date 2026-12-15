package io.github.martindavinci.lunaris.readaloud.ui.incoming

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.martindavinci.lunaris.readaloud.R
import io.github.martindavinci.lunaris.readaloud.importer.LockedPdf
import io.github.martindavinci.lunaris.readaloud.ui.theme.LunarisReadAloudTheme

private val Spacing = 8.dp

/** Asks a PDF's password. Plain remember, not rememberSaveable: the password is never written anywhere. */
@Composable
internal fun PasswordDialog(ask: PasswordAsk, onAction: (IncomingAction) -> Unit) {
    var password by remember(ask) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { onAction(IncomingAction.CancelPassword) },
        title = { Text(stringResource(R.string.password_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing)) {
                Text(stringResource(R.string.password_hint))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.password_label)) },
                    isError = ask.wrong,
                    supportingText = if (ask.wrong) ({ Text(stringResource(R.string.password_wrong)) }) else null,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAction(IncomingAction.Unlock(password)) }, enabled = password.isNotEmpty()) {
                Text(stringResource(R.string.password_open))
            }
        },
        dismissButton = { TextButton(onClick = { onAction(IncomingAction.CancelPassword) }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Preview
@Composable
private fun PasswordDialogPreview() {
    LunarisReadAloudTheme { Surface { PasswordDialog(PasswordAsk(LockedPdf("", "Registro", null, ""), wrong = true)) {} } }
}
