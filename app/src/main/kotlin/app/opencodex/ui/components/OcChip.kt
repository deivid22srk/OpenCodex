package app.opencodex.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCMotion
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/**
 * Chip acessível: altura VISUAL ~32 dp, área de toque ≥ 48 dp (a caixa
 * clicável usa [OCSize.chipMinHeight] e o pill interno mantém
 * [OCSize.chipHeight]). Estado por cor + texto + borda; transição animada.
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
    val containerColor by animateColorAsState(
        targetValue = when {
            !enabled -> Color.Transparent
            selected -> c.accentTint
            else -> c.surfaceHigh
        },
        animationSpec = tween(OCMotion.short),
        label = "chip-container",
    )
    val contentColor = when {
        !enabled -> c.textFaint
        selected -> c.accent
        else -> c.text
    }
    val borderColor = when {
        selected && enabled -> c.accent.copy(alpha = 0.5f)
        !enabled -> c.borderSubtle
        else -> c.borderSubtle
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