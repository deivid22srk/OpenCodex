package app.opencodex.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCMotion
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.rememberReducedMotion

/**
 * Barra de composição do chat: card `surfaceElevated` com hairline, que ganha
 * halo de acento ao focar. Campo multi-linha (até 6) e botão circular que
 * alterna **Enviar** (seta em fundo de acento, desabilitado quando vazio) e
 * **Interromper** (quadrado vermelho) conforme [isBusy].
 *
 * Stateless: limpe o `value` via `onValueChange("")` após enviar. Aplique
 * `imePadding()` em quem usa. Alvo de toque do campo ≥ 48 dp.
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
    leading: (@Composable () -> Unit)? = null,
) {
    val c = OCColors.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val container by animateColorAsState(
        targetValue = if (focused) c.surfaceHigh else c.surfaceElevated,
        animationSpec = tween(OCMotion.short),
        label = "composer-bg",
    )
    val borderColor = when {
        focused -> c.accent.copy(alpha = 0.6f)
        else -> c.borderSubtle
    }
    val shape = RoundedCornerShape(OCRadius.xl)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm),
        verticalAlignment = Alignment.Bottom,
    ) {
        Row(
            Modifier
                .weight(1f)
                .clip(shape)
                .background(container)
                .border(1.dp, borderColor, shape)
                .padding(start = OCSpace.lg, end = OCSpace.xs, top = OCSpace.sm, bottom = OCSpace.xs),
            verticalAlignment = Alignment.Bottom,
        ) {
            leading?.let {
                Box(Modifier.padding(bottom = OCSpace.xs)) { it() }
                Spacer(Modifier.width(OCSpace.sm))
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = OCSize.touch)
                    .then(
                        if (value.isEmpty() && placeholder.isNotBlank()) {
                            Modifier.semantics { contentDescription = placeholder }
                        } else {
                            Modifier
                        },
                    ),
                enabled = enabled,
                singleLine = false,
                maxLines = 6,
                textStyle = OCType.bodyLarge.copy(color = c.text),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Default,
                ),
                interactionSource = interaction,
                decorationBox = { inner ->
                    Box(
                        Modifier.padding(vertical = OCSpace.sm),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(
                                placeholder,
                                style = OCType.bodyLarge,
                                color = c.textFaint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    }
                },
            )
        }
        Spacer(Modifier.width(OCSpace.sm))
        if (isBusy) {
            RoundSendButton(
                icon = Icons.Default.Stop,
                contentDescription = stopContentDescription,
                container = c.surfaceHigh,
                contentTint = c.red,
                enabled = true,
                onClick = onStop,
            )
        } else {
            RoundSendButton(
                icon = Icons.Default.ArrowUpward,
                contentDescription = sendContentDescription,
                container = if (value.isNotBlank()) c.accent else c.surfaceHigh,
                contentTint = if (value.isNotBlank()) c.onAccent else c.textFaint,
                enabled = enabled && value.isNotBlank(),
                onClick = { onSend(value.trim()) },
            )
        }
    }
}

/**
 * Botão de envio/interromper. Sobe 1 px e ganha leve glow quando habilitado;
 * com reduce-motion fica estático.
 */
@Composable
private fun RoundSendButton(
    icon: ImageVector,
    contentDescription: String,
    container: Color,
    contentTint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val reduced = rememberReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (enabled && !reduced) 1f else 0.94f,
        animationSpec = tween(OCMotion.short),
        label = "send-scale",
    )
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(OCSize.sendButton)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(container, CircleShape),
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = contentTint,
            modifier = Modifier.size(OCSize.icon - 2.dp),
        )
    }
}