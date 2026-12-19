package com.gympro.app.presentation.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gympro.app.presentation.theme.GymColors

/** Themed outlined text field with inline error text and optional unit [suffix]. */
@Composable
fun CustomTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    suffix: String? = null,
    leadingIcon: ImageVector? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        isError = errorText != null,
        supportingText = if (errorText != null) ({ Text(errorText) }) else null,
        suffix = if (suffix != null) ({ Text(suffix, color = GymColors.TextSecondary) }) else null,
        leadingIcon = if (leadingIcon != null) ({ Icon(leadingIcon, contentDescription = null) }) else null,
        singleLine = singleLine,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = keyboardActions,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = GymColors.TextPrimary,
            unfocusedTextColor = GymColors.TextPrimary,
            focusedBorderColor = GymColors.Purple,
            unfocusedBorderColor = Color(0xFF3A4566),
            focusedLabelColor = GymColors.PurpleLight,
            unfocusedLabelColor = GymColors.TextSecondary,
            cursorColor = GymColors.Orange,
            focusedContainerColor = GymColors.Card,
            unfocusedContainerColor = GymColors.Card
        )
    )
}
