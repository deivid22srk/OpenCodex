package app.opencodex.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCSize

/**
 * Ícone do app: o blob mascote em tamanho pequeno (24 dp por padrão), com as
 * cores do tema atual. Sem `contentDescription` ele é decorativo (oculto do
 * TalkBack); com ele, entra na árvore de acessibilidade (top bars/estados
 * vazios).
 */
@Composable
fun ThemeIcon(
    modifier: Modifier = Modifier,
    size: Dp = OCSize.icon,
    color: Color = Color.Unspecified,
    contentDescription: String? = null,
) {
    val c = OCColors.current
    val iconColor = if (color == Color.Unspecified) c.purple else color
    val a11y = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier.clearAndSetSemantics { }
    }
    BlobAvatar(
        color = iconColor,
        modifier = modifier.then(a11y),
        size = size,
    )
}
