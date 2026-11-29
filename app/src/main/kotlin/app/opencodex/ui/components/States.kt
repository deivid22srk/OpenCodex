package app.opencodex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pending
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import app.opencodex.R
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/**
 * Estado de erro com caminho de recuperação: título + detalhe + "Tentar
 * novamente". Ícone semântico (não emoji), cores do tema.
 */
@Composable
fun ErrorState(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    val c = OCColors.current
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xxl, vertical = OCSpace.section),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = c.red,
            modifier = Modifier.size(OCSize.icon),
        )
        Spacer(Modifier.height(OCSpace.lg))
        Text(
            title,
            style = OCType.titleLarge,
            color = c.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(OCSpace.sm))
        Text(
            detail,
            style = OCType.bodySmall,
            color = c.textMuted,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
            Spacer(Modifier.height(OCSpace.xl))
            SecondaryButton(
                text = stringResource(R.string.oc_setup_retry),
                modifier = Modifier.fillMaxWidth(),
                onClick = onRetry,
            )
        }
    }
}

/** Banner discreto de offline: ícone + texto sobre `surfaceHigh`. */
@Composable
fun OfflineBanner(visible: Boolean, modifier: Modifier = Modifier) {
    if (!visible) return
    val c = OCColors.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceHigh)
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.md)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OCSpace.sm),
    ) {
        Icon(
            Icons.Default.CloudOff,
            contentDescription = null,
            tint = c.textMuted,
            modifier = Modifier.size(OCSize.iconInline),
        )
        Text(
            stringResource(R.string.oc_state_offline),
            style = OCType.labelMedium,
            color = c.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Aprovação pendente depois que o usuário FECHOU (não negou) o sheet:
 * discreto, no topo, com ação "Revisar" que reabre o [ApprovalSheet].
 * Anunciado por TalkBack via `liveRegion` polite.
 */
@Composable
fun PendingApprovalBanner(onReview: () -> Unit, modifier: Modifier = Modifier) {
    val c = OCColors.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceHigh)
            .padding(start = OCSpace.lg, end = OCSpace.xs, top = OCSpace.xs, bottom = OCSpace.xs)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.Pending,
            contentDescription = null,
            tint = c.amber,
            modifier = Modifier.size(OCSize.iconInline),
        )
        Spacer(Modifier.width(OCSpace.sm))
        Text(
            stringResource(R.string.oc_state_approval_pending),
            style = OCType.labelMedium,
            color = c.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = onReview,
            modifier = Modifier.heightIn(min = OCSize.touch),
        ) {
            Text(
                stringResource(R.string.oc_state_approval_review),
                style = OCType.labelLarge,
                color = c.purple,
            )
        }
    }
}

/**
 * Banner de erro recuperável exibido sobre o conteúdo (chat, listas).
 * Fundo `surfaceHigh` com borda de erro, ícone + mensagem em até 3 linhas e
 * ação "Tentar novamente". Anunciado por TalkBack via `liveRegion` polite.
 */
@Composable
fun ErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
) {
    val c = OCColors.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceHigh)
            .border(OCSize.divider, c.red.copy(alpha = 0.45f), RoundedCornerShape(OCRadius.md))
            .padding(start = OCSpace.md, end = OCSpace.xs, top = OCSpace.sm, bottom = OCSpace.sm)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = c.red,
            modifier = Modifier.size(OCSize.iconInline),
        )
        Spacer(Modifier.width(OCSpace.sm))
        Text(
            message,
            style = OCType.bodySmall,
            color = c.text,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onRetry != null) {
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = OCSize.touch)) {
                Text(
                    stringResource(R.string.oc_state_retry),
                    style = OCType.labelMedium,
                    color = c.purple,
                )
            }
        }
        if (onDismiss != null) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(OCSize.touch)) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = stringResource(R.string.oc_action_dismiss),
                    tint = c.textMuted,
                    modifier = Modifier.size(OCSize.iconInline),
                )
            }
        }
    }
}
