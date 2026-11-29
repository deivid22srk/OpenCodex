package app.opencodex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/**
 * Chip acessível: altura VISUAL ~32 dp, área de toque ≥ 48 dp (a caixa
 * clicável usa [OCSize.chipMinHeight] e o pill interno mantém [OCSize.chipHeight]).
 * Estados por cor + texto: selecionado = `purple` translúcido/texto `purple`;
 * desabilitado = `textFaint` com borda `stroke` (sem affordance falsa).
 */
@Composable
fun OcChip(
    label: String,
    selected: Boolean = false,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val c = OCColors.current
    val containerColor = when {
        !enabled -> Color.Transparent
        selected -> c.purple.copy(alpha = 0.18f)
        else -> c.surfaceHigh
    }
    val contentColor = when {
        !enabled -> c.textFaint
        selected -> c.purple
        else -> c.text
    }
    val borderColor = when {
        selected && enabled -> c.purple.copy(alpha = 0.45f)
        else -> c.stroke
    }
    val pillShape = RoundedCornerShape(OCRadius.pill)
    Box(
        modifier = modifier
            .heightIn(min = OCSize.chipMinHeight)
            .clip(pillShape)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = OCSpace.sm),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .heightIn(min = OCSize.chipHeight)
                .clip(pillShape)
                .background(containerColor)
                .border(width = OCSize.divider, color = borderColor, shape = pillShape)
                .padding(horizontal = OCSpace.md, vertical = OCSpace.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OCSpace.xs),
        ) {
            val icon = leadingIcon
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(OCSize.iconInline),
                )
            }
            Text(
                label,
                style = OCType.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
