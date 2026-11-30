package app.opencodex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/** Semântica do pill: cor + ícone comunicam o estado (nunca só cor). */
enum class OcStatusTone { Info, Warn, Error }

/**
 * Pill de status NÃO-clicável com ícone semântico pequeno + label. Fundo
 * tintado + hairline na mesma cor (nível de status, acima do [SmallPill]
 * puramente informativo), altura visual 32 dp, sem área de clique.
 */
@Composable
fun StatusPill(
    text: String,
    tone: OcStatusTone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    contentDescription: String? = null,
) {
    val c = OCColors.current
    val toneColor = when (tone) {
        OcStatusTone.Info -> c.accent
        OcStatusTone.Warn -> c.amber
        OcStatusTone.Error -> c.red
    }
    val toneBg = when (tone) {
        OcStatusTone.Info -> c.accentTint
        OcStatusTone.Warn -> c.warningTint
        OcStatusTone.Error -> c.dangerTint
    }
    val defaultIcon = when (tone) {
        OcStatusTone.Info -> Icons.Default.Info
        OcStatusTone.Warn -> Icons.Default.WarningAmber
        OcStatusTone.Error -> Icons.Default.ErrorOutline
    }
    val resolvedIcon = icon ?: defaultIcon
    val shape = RoundedCornerShape(OCRadius.pill)
    val base = modifier
        .heightIn(min = OCSize.chipHeight)
        .clip(shape)
        .background(toneBg)
        .border(OCSize.divider, toneColor.copy(alpha = 0.25f), shape)
        .padding(horizontal = OCSpace.md, vertical = OCSpace.xs)
    Row(
        base.then(
            if (contentDescription != null) {
                Modifier.semantics { this.contentDescription = contentDescription }
            } else {
                Modifier
            },
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OCSpace.xxs + OCSpace.xxs),
    ) {
        Icon(
            resolvedIcon,
            contentDescription = null,
            tint = toneColor,
            modifier = Modifier.size(OCSize.iconInline),
        )
        Text(
            text,
            style = OCType.labelSmall,
            color = toneColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}