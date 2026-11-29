package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import app.opencodex.R
import app.opencodex.data.DiffInfo
import app.opencodex.ui.components.DiffCard
import app.opencodex.ui.components.EmptyState
import app.opencodex.ui.components.OcBackButton
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/**
 * Alterações da sessão: resumo agregado (arquivos, linhas adicionadas e
 * removidas) + cartões de diff por arquivo. Sem alterações, mostra um estado
 * vazio explicativo em vez de uma tela em branco.
 */
@Composable
fun ChangesScreen(
    diffs: List<DiffInfo>,
    onBack: () -> Unit,
) {
    val c = OCColors.current
    val added = remember(diffs) { diffs.sumOf { it.added } }
    val removed = remember(diffs) { diffs.sumOf { it.removed } }

    Column(Modifier.fillMaxSize().background(c.bg)) {
        OcTopBar(
            title = stringResource(R.string.oc_changes_title),
            subtitle = if (diffs.isEmpty()) {
                stringResource(R.string.oc_changes_none)
            } else {
                stringResource(R.string.oc_changes_summary, diffs.size, added, removed)
            },
            navigationIcon = { OcBackButton(onClick = onBack) },
        )

        if (diffs.isEmpty()) {
            Box(Modifier.weight(1f)) {
                EmptyState(
                    title = stringResource(R.string.oc_changes_empty_title),
                    message = stringResource(R.string.oc_changes_empty_message),
                    accent = c.green,
                    icon = Icons.Default.Difference,
                )
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = OCSpace.xxl),
            ) {
                item(key = "summary") {
                    SummaryCard(
                        files = diffs.size,
                        added = added,
                        removed = removed,
                        modifier = Modifier.padding(
                            start = OCSpace.lg,
                            end = OCSpace.lg,
                            top = OCSpace.sm,
                            bottom = OCSpace.xs,
                        ),
                    )
                }
                items(diffs, key = { it.path + it.patch.hashCode() }) { diff ->
                    DiffCard(diff)
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(
    files: Int,
    added: Int,
    removed: Int,
    modifier: Modifier = Modifier,
) {
    val c = OCColors.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OCRadius.lg))
            .background(c.surface)
            .padding(OCSpace.lg),
    ) {
        Text(
            stringResource(R.string.oc_changes_session_title),
            style = OCType.titleMedium,
            color = c.text,
        )
        Spacer(Modifier.height(OCSpace.xxs))
        Text(
            stringResource(R.string.oc_changes_session_subtitle),
            style = OCType.labelSmall,
            color = c.textMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(OCSpace.md))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(OCSpace.lg),
        ) {
            Metric(stringResource(R.string.oc_changes_metric_files), files.toString(), c.text)
            Metric(stringResource(R.string.oc_changes_metric_added), "+$added", c.green)
            Metric(stringResource(R.string.oc_changes_metric_removed), "−$removed", c.red)
        }
    }
}

@Composable
private fun Metric(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(value, style = OCType.titleLarge, color = color)
        Text(label, style = OCType.labelSmall, color = OCColors.current.textFaint)
    }
}
