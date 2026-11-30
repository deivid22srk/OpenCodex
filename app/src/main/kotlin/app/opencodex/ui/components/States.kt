package app.opencodex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/**
 * Estado de erro com caminho de recuperação: ícone em círculo tintado, título,
 * detalhe e "Tentar novamente". Ícone semântico (não emoji), cores do tema.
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
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(c.dangerTint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = c.red,
                modifier = Modifier.size(28.dp),
            )
        }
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
 * mesma semântica, layout em linha, faixa tintada de erro.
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
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.sm)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.dangerTint)
            .border(OCSize.divider, c.red.copy(alpha = 0.25f), RoundedCornerShape(OCRadius.md))
            .padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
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
                    color = c.accent,
                )
            }
        }
    }
}

/** Banner discreto de offline: ícone + texto sobre superfície elevada. */
@Composable
fun OfflineBanner(visible: Boolean, modifier: Modifier = Modifier) {
    if (!visible) return
    val c = OCColors.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceElevated)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.md))
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.md)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OCSpace.sm),
    ) {
        Icon(
            Icons.Default.CloudOff,
            contentDescription = null,
            tint = c.amber,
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
 * permanece visível e este banner ocupa o TOPO com o erro + "Tentar
 * novamente". Mesmo padrão visual do [OfflineBanner]; anunciado por TalkBack.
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
            .background(c.dangerTint)
            .border(OCSize.divider, c.red.copy(alpha = 0.22f), RoundedCornerShape(OCRadius.md))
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
                    color = c.accent,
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
            .background(c.warningTint)
            .border(OCSize.divider, c.amber.copy(alpha = 0.22f), RoundedCornerShape(OCRadius.md))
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
                color = c.accent,
            )
        }
    }
}