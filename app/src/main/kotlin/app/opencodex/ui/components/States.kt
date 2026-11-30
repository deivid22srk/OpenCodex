package app.opencodex.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pending
import androidx.compose.material3.Icon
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

/**
 * Variante COMPACTA de [ErrorState] para espaços restritos (abas do painel):
 * mesma semântica (título + detalhe + "Tentar novamente"), layout em linha e
 * paddings menores. P1-3 (rodada 1, problema 3).
 */
@Composable
fun ErrorStateCompact(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    val c = OCColors.current
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = c.red,
                modifier = Modifier.size(OCSize.iconInline),
            )
            Spacer(Modifier.width(OCSpace.sm))
            Column(Modifier.weight(1f)) {
                Text(title, style = OCType.labelLarge, color = c.text)
                Text(detail, style = OCType.labelSmall, color = c.textMuted)
            }
        }
        if (onRetry != null) {
            Spacer(Modifier.height(OCSpace.xs))
            TextButton(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = OCSize.touch),
            ) {
                Text(
                    stringResource(R.string.oc_setup_retry),
                    style = OCType.labelLarge,
                    color = c.purple,
                )
            }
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
 * Banner discreto de FALHA DE SYNC com dados já em tela: a lista stale
 * permanece visível e este banner ocupa o TOPO com o erro (texto já
 * localizado na origem via `uiErrorFor`) + ação "Tentar novamente".
 * P2-3 (rodada 2, problema 3): fecha o contrato §4 — o [ErrorState] em tela
 * cheia continua reservado para lista vazia. Mesmo padrão visual do
 * [OfflineBanner] (superfície alta, cantos md) e do [PendingApprovalBanner]
 * (ação em TextButton); anunciado por TalkBack via `liveRegion` polite.
 */
@Composable
fun SyncErrorBanner(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (message.isBlank()) return
    val c = OCColors.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceHigh)
            .padding(start = OCSpace.lg, end = OCSpace.xs, top = OCSpace.xs, bottom = OCSpace.xs)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OCSpace.sm),
    ) {
        Icon(
            Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = c.red,
            modifier = Modifier.size(OCSize.iconInline),
        )
        Text(
            message,
            style = OCType.labelMedium,
            color = c.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onRetry != null) {
            TextButton(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = OCSize.touch),
            ) {
                Text(
                    stringResource(R.string.oc_setup_retry),
                    style = OCType.labelLarge,
                    color = c.purple,
                )
            }
        }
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
