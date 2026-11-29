package app.opencodex.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCType

/**
 * Diálogo de confirmação M3 para ações destrutivas (logout, apagar conversa).
 * Com `destructive = true` a ação de confirmação usa `red`; todos os alvos de
 * toque ficam em [OCSize.touch] (48 dp).
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = OCColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(OCRadius.lg),
        containerColor = c.surface,
        title = { Text(title, style = OCType.titleLarge, color = c.text) },
        text = { Text(message, style = OCType.bodyMedium, color = c.textMuted) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.heightIn(min = OCSize.touch),
            ) {
                Text(
                    confirmLabel,
                    style = OCType.labelLarge,
                    color = if (destructive) c.red else c.purple,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = OCSize.touch),
            ) {
                Text(dismissLabel, style = OCType.labelLarge, color = c.textMuted)
            }
        },
    )
}
