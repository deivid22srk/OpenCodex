package app.opencodex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import app.opencodex.R
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/**
 * Barra de input do chat: card `surfaceHigh` com raio [OCRadius.xl],
 * `BasicTextField` multi-linha (até 4 linhas) e botão circular de 48 dp
 * ([OCSize.sendButton]) que alterna entre **Enviar** (`Send`, fundo `purple`,
 * ícone `onPrimary`) e **Interromper** (`Stop`, fundo `surfaceHigh`, ícone
 * `red`) conforme [isBusy].
 *
 * Após enviar, limpe o `value` via `onValueChange("")` (o componente é
 * stateless). Aplique `imePadding()` em quem usa o componente. O alvo de
 * toque do campo é ≥ 48 dp.
 */
@Composable
fun ComposerBar(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isBusy: Boolean = false,
    enabled: Boolean = true,
    placeholder: String = "",
    onSend: (String) -> Unit = {},
    onStop: () -> Unit = {},
    sendContentDescription: String = stringResource(R.string.oc_chat_send),
    stopContentDescription: String = stringResource(R.string.oc_chat_stop),
) {
    val c = OCColors.current
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(OCSpace.sm),
    ) {
        Row(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(OCRadius.xl))
                .background(c.surface)
                .then(Modifier.border(OCSize.divider, c.stroke, RoundedCornerShape(OCRadius.xl)))
                .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = OCSize.touch)
                    // R5/R6 (regra de nomes, SemanticsA11yTest): campo de texto
                    // sem label é "mudo" para o TalkBack (o placeholder é
                    // apenas visual). O propósito entra como
                    // `contentDescription` — apenas quando vazio: com texto
                    // digitado o TalkBack lê o próprio conteúdo (R6, Crítico:
                    // CD fixo em TextField é anti-pattern).
                    .then(
                        if (value.isEmpty() && placeholder.isNotBlank()) {
                            Modifier.semantics { contentDescription = placeholder }
                        } else {
                            Modifier
                        },
                    ),
                enabled = enabled,
                singleLine = false,
                maxLines = 4,
                textStyle = OCType.bodyLarge.copy(color = c.text),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Default,
                ),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(
                                placeholder,
                                style = OCType.bodyLarge,
                                color = c.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    }
                },
            )
        }
        if (isBusy) {
            OcRoundIconButton(
                icon = Icons.Default.Stop,
                contentDescription = stopContentDescription,
                container = c.surfaceHigh,
                contentTint = c.red,
                enabled = true,
                onClick = onStop,
            )
        } else {
            OcRoundIconButton(
                icon = Icons.Default.Send,
                contentDescription = sendContentDescription,
                container = c.accent,
                contentTint = c.onAccent,
                enabled = enabled && value.isNotBlank(),
                onClick = { onSend(value.trim()) },
            )
        }
    }
}

/** Botão circular de 48 dp com ícone central (enviar/parar). */
@Composable
private fun OcRoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    container: Color,
    contentTint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(OCSize.sendButton)
            .background(container, CircleShape),
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = contentTint,
            modifier = Modifier.size(OCSize.icon),
        )
    }
}
