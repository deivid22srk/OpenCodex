package app.opencodex.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.background
import androidx.compose.ui.unit.dp
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/**
 * Diálogo de confirmação M3 para ações destrutivas (logout, apagar conversa).
 * Ícone em círculo tintado quando `destructive`, título/mensagem claros e
 * todos os alvos de toque em [OCSize.touch] (48 dp).
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String,
    destructive: Boolean = false,
    confirmIcon: ImageVector? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = OCColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(OCRadius.xl),
        containerColor = c.surfaceElevated,
        icon = if (destructive) {
            {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(c.dangerTint),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        confirmIcon ?: Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = c.red,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        } else {
            null
        },
        title = {
            Column(horizontalAlignment = if (destructive) Alignment.CenterHorizontally else Alignment.Start) {
                Text(title, style = OCType.titleLarge, color = c.text)
            }
        },
        text = {
            Text(message, style = OCType.bodyMedium, color = c.textMuted)
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.heightIn(min = OCSize.touch),
            ) {
                Text(
                    confirmLabel,
                    style = OCType.labelLarge,
                    color = if (destructive) c.red else c.accent,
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