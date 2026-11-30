package app.opencodex.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.features.FeatureCommand
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/**
 * Menu de comandos `/` digitado no composer (BUG-004, paridade com o
 * `command_popup` do Codex TUI): lista FILTRADA em tempo real, seleção por
 * teclado (↑/↓/Enter/Esc — tratado no pai via `onPreviewKeyEvent`) e por
 * toque; rows ≥ [OCSize.touch]; estado vazio textual; animação sutil
 * (expande/recolhe verticalmente, desligada com reduced motion).
 *
 * O item selecionado ([selectedIndex]) recebe destaque — NUNCA apenas cor:
 * usa fundo `surfaceHigh` + ícone do lado selecionado. `selectedAnnouncement`
 * (índice/total) alimenta o leitor de tela.
 */
@Composable
fun SlashCommandPopup(
    visible: Boolean,
    commands: List<FeatureCommand>,
    selectedIndex: Int,
    descriptionOf: @Composable (FeatureCommand) -> String,
    onPick: (FeatureCommand) -> Unit,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val c = OCColors.current
    AnimatedVisibility(
        visible = visible && commands.isNotEmpty(),
        enter = if (animated) {
            expandVertically(tween(150)) + fadeIn(tween(150))
        } else {
            fadeIn(tween(0))
        },
        exit = if (animated) {
            shrinkVertically(tween(150)) + fadeOut(tween(150))
        } else {
            fadeOut(tween(0))
        },
        modifier = modifier,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = OCSpace.lg)
                .clip(RoundedCornerShape(OCRadius.md))
                .background(c.surfaceElevated)
                .border(1.dp, c.borderSubtle, RoundedCornerShape(OCRadius.md))
                .heightIn(max = 280.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            commands.forEachIndexed { index, command ->
                val selected = index == selectedIndex
                // stringResource/lambda composable: resolva FORA de lambdas puras.
                val desc = descriptionOf(command)
                val positionAnnouncement = stringResource(
                    R.string.oc_slash_selected_cd,
                    index + 1,
                    commands.size,
                )
                val cd = buildString {
                    append(command.id.label)
                    append(". ")
                    append(desc)
                    if (selected) append(". ")
                    append(positionAnnouncement)
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = OCSize.touch)
                        .background(if (selected) c.surfaceHigh else Color.Transparent)
                        .clickable(role = Role.Button) { onPick(command) }
                        .semantics(mergeDescendants = true) { contentDescription = cd }
                        .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.Terminal,
                        contentDescription = null,
                        tint = if (selected) c.accent else c.textMuted,
                        modifier = Modifier.size(OCSize.iconInline),
                    )
                    Spacer(Modifier.width(OCSpace.md))
                    Column(Modifier.weight(1f)) {
                        Text(
                            command.id.label,
                            style = OCType.titleSmall,
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        // Achado A9 (R1): reusa `desc` (resolvido 1× por row)
                        // em vez de recomputar `descriptionOf` aqui.
                        Text(
                            desc,
                            style = OCType.labelSmall,
                            color = c.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (selected) {
                        Spacer(Modifier.width(OCSpace.sm))
                        Text(
                            stringResource(R.string.oc_slash_enter_hint),
                            style = OCType.labelSmall,
                            color = c.textFaint,
                        )
                    }
                }
            }
        }
    }
    // Estado vazio quando o usuário digitou um filtro sem correspondência
    // (o popup NÃO some em silêncio — orienta e fecha com Esc/back).
    AnimatedVisibility(
        visible = visible && commands.isEmpty(),
        enter = if (animated) fadeIn(tween(150)) else fadeIn(tween(0)),
        exit = if (animated) fadeOut(tween(150)) else fadeOut(tween(0)),
    ) {
        Text(
            stringResource(R.string.oc_slash_empty),
            style = OCType.labelSmall,
            color = c.textFaint,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OCSpace.lg, vertical = OCSpace.md),
        )
    }
}
