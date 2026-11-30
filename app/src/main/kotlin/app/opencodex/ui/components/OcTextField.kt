package app.opencodex.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCType

/**
 * O único campo de texto do app: toda a paleta vem de [OCColors.current],
 * shape [OCRadius.md], alvo de toque garantido por [OCSize.input] (52 dp).
 * `isError` + `supportingText` cobrem validação inline; o slot `trailing`
 * recebe toggles de senha/botão de limpar (o chamador fornece alvo ≥ 48 dp,
 * ex.: `IconButton(Modifier.size(OCSize.iconButton))`).
 */
@Composable
fun OcTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    isError: Boolean = false,
    supportingText: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Unspecified,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = OCColors.current
    val colors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.text,
        unfocusedTextColor = c.text,
        disabledTextColor = c.textFaint,
        errorTextColor = c.text,
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        errorContainerColor = Color.Transparent,
        cursorColor = c.purple,
        focusedBorderColor = c.purple,
        unfocusedBorderColor = c.stroke,
        disabledBorderColor = c.stroke,
        errorBorderColor = c.red,
        focusedLabelColor = c.purple,
        unfocusedLabelColor = c.textMuted,
        disabledLabelColor = c.textFaint,
        errorLabelColor = c.red,
        focusedTrailingIconColor = c.textMuted,
        unfocusedTrailingIconColor = c.textMuted,
        disabledTrailingIconColor = c.textFaint,
        errorTrailingIconColor = c.red,
    )
    val currentLabel = label
    val currentPlaceholder = placeholder
    val currentSupporting = supportingText
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().heightIn(min = OCSize.input),
        enabled = enabled,
        singleLine = singleLine,
        textStyle = OCType.bodyMedium.copy(color = if (enabled) c.text else c.textFaint),
        label = currentLabel?.let { text -> { Text(text, style = OCType.bodyMedium) } },
        placeholder = currentPlaceholder?.let { text ->
            {
                Text(
                    text,
                    style = OCType.bodyMedium,
                    color = c.textFaint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        trailingIcon = trailing,
        supportingText = currentSupporting?.let { text ->
            {
                Text(
                    text,
                    style = OCType.labelSmall,
                    color = if (isError) c.red else c.textMuted,
                )
            }
        },
        isError = isError,
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = if (onImeAction != null) {
            KeyboardActions(onAny = { onImeAction() })
        } else {
            KeyboardActions.Default
        },
        shape = RoundedCornerShape(OCRadius.md),
        colors = colors,
    )
}
