package dev.couvrefeu.ui.common

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import dev.couvrefeu.domain.EmergencyPinVerifier
import dev.couvrefeu.ui.theme.Tokens

/** Champ de code numérique masqué ; le clavier n'apprend pas la saisie (NumberPassword). */
@Composable
fun PinField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    onDone: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = { text -> onValueChange(text.filter(Char::isDigit).take(EmergencyPinVerifier.MAX_LENGTH)) },
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            autoCorrectEnabled = false,
            imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default
        ),
        keyboardActions = KeyboardActions(onDone = onDone?.let { done -> { done() } }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Tokens.Accent,
            unfocusedBorderColor = Tokens.Border,
            focusedLabelColor = Tokens.Accent,
            cursorColor = Tokens.Accent
        ),
        modifier = modifier
    )
}
