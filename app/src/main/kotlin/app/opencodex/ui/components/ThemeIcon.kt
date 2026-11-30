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
 * Ícone do app: a marca (squircle + glifo de prompt) em tamanho pequeno (24 dp
 * por padrão), nas cores do tema. Sem `contentDescription` é decorativa (oculta
 * do TalkBack); com ele, entra na árvore de acessibilidade (top bars/estados).
 */
@Composable
fun ThemeIcon(
    modifier: Modifier = Modifier,
    size: Dp = OCSize.icon,
    color: Color = Color.Unspecified,
    contentDescription: String? = null,
) {
    val c = OCColors.current
    val tint = if (color == Color.Unspecified) c.accent else color
    val a11y = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier.clearAndSetSemantics { }
    }
    BrandMark(
        modifier = modifier.then(a11y),
        size = size,
        tint = tint,
        glyphColor = if (c.isDark) Color(0xFF080A0E) else Color.White,
    )
}