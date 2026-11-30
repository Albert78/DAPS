package de.dh.daps.plugin.simbody.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import de.dh.daps.plugin.simbody.R
import de.dh.daps.ui.common.composables.AppAlertDialog

@Composable
fun EditDoubleDialog(
    title: String,
    initialValue: Double,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    val locale = LocalLocale.current.platformLocale
    var textValue by remember { mutableStateOf(if (initialValue == 0.0) "" else String.format(locale, "%.1f", initialValue)) }
    AppAlertDialog(
        titleText = stringResource(R.string.dialog_title_edit_param, title),
        onDismissRequest = onDismiss,
        onConfirm = {
            textValue.replace(',', '.').toDoubleOrNull()?.let { onConfirm(it) }
            onDismiss()
        },
    ) {
        OutlinedTextField(
            value = textValue,
            onValueChange = { textValue = it },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}