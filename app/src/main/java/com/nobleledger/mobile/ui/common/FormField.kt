package com.nobleledger.mobile.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType

/**
 * The form field every create/edit sheet uses — the Compose counterpart to the
 * shared `FormField` in the iOS app.
 */
@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    supportingText: String? = null,
    isError: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        enabled = enabled,
        isError = isError,
        supportingText = supportingText?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
    )
}

/**
 * A read-only field that opens a picker. Used for dates and for the vendor,
 * fund and account choosers, where free text would let a caller submit an id
 * the server has never heard of.
 */
@Composable
fun PickerField(
    label: String,
    value: String,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxWidth(),
        ) {
            Text(
                label,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                value.ifEmpty { placeholder },
                style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
                color = if (value.isEmpty()) {
                    androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    androidx.compose.material3.MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
        }
    }
}
