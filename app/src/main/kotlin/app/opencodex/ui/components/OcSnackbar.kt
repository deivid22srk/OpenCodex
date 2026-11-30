package app.opencodex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/**
 * Snackbar estilizado com os tokens do app: superfície elevada com hairline,
 * texto pleno e ação em acento. Anunciado por TalkBack (`liveRegion` polite) e
 * limitado a 3 linhas.
 */
@Composable
fun OcSnackbar(data: SnackbarData, modifier: Modifier = Modifier) {
    val c = OCColors.current
    Snackbar(
        modifier = modifier
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm)
            .clip(RoundedCornerShape(OCRadius.md))
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(OCRadius.md),
        containerColor = c.surfaceElevated,
        contentColor = c.text,
        action = data.visuals.actionLabel?.let { actionLabel ->
            {
                TextButton(onClick = { data.performAction() }) {
                    Text(
                        actionLabel,
                        style = OCType.labelLarge,
                        color = c.accent,
                        maxLines = 1,
                    )
                }
            }
        },
    ) {
        Text(
            data.visuals.message,
            style = OCType.bodyMedium,
            color = c.text,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Host de snackbar para o `Scaffold`/caixa raiz: use este, não o padrão. */
@Composable
fun OcSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState, modifier) { data -> OcSnackbar(data) }
}