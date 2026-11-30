package app.opencodex.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import android.content.res.Configuration
import app.opencodex.R
import app.opencodex.ui.theme.OpenCodexTheme
import app.opencodex.data.DiffInfo
import app.opencodex.ui.components.DiffCard
import app.opencodex.ui.components.EmptyState
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OCWindow

/**
 * Diffs gerados pelo agente: recebidos como estado observável do VM
 * (`vm.diffs` StateFlow — nunca `vm.diffs()` na composição). Cards de diff
 * retokenizados em [DiffCard]; voltar retorna à Home.
 */
@Composable
fun ChangesScreen(diffs: List<DiffInfo>, onBack: () -> Unit) {
    val c = OCColors.current
    BackHandler { onBack() }
    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OcTopBar(
            title = stringResource(R.string.oc_changes_title),
            subtitle = pluralStringResource(R.plurals.oc_changes_file_count, diffs.size, diffs.size),
            onBack = onBack,
        )
        // P3-3: conteúdo centralizado com largura máxima (720 dp).
        Box(
            Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(Modifier.widthIn(max = OCWindow.contentMax).fillMaxSize()) {
                if (diffs.isEmpty()) {
                    item(key = "changes-empty") {
                        EmptyState(
                            title = stringResource(R.string.oc_changes_empty_title),
                            message = stringResource(R.string.oc_changes_empty_message),
                            accent = c.green,
                        )
                    }
                } else {
                    item(key = "changes-summary") {
                        val added = diffs.sumOf { it.added }
                        val removed = diffs.sumOf { it.removed }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm)
                                .clip(RoundedCornerShape(OCRadius.md))
                                .background(c.surfaceElevated)
                                .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.md))
                                .padding(horizontal = OCSpace.lg, vertical = OCSpace.md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Default.CompareArrows,
                                contentDescription = null,
                                tint = c.accent,
                                modifier = Modifier.size(OCSize.icon),
                            )
                            Spacer(Modifier.width(OCSpace.md))
                            Text(
                                pluralStringResource(
                                    R.plurals.oc_changes_file_count,
                                    diffs.size,
                                    diffs.size,
                                ),
                                style = OCType.titleSmall,
                                color = c.text,
                                modifier = Modifier.weight(1f),
                            )
                            Text("+$added", color = c.diffAddFg, style = OCType.labelLarge)
                            Spacer(Modifier.width(OCSpace.sm))
                            Text("−$removed", color = c.diffDelFg, style = OCType.labelLarge)
                        }
                    }
                    items(diffs, key = { it.path + it.patch.hashCode() }) { DiffCard(it) }
                }
                item(key = "changes-bottom") { Spacer(Modifier.height(OCSpace.xxl)) }
            }
        }
    }
}

// ---------------------------------------------------------------- Previews

private const val CHANGES_PREVIEW_LIGHT_BG = 0xFFF7F6FA
private const val CHANGES_PREVIEW_DARK_BG = 0xFF0A0910

@Preview(name = "Changes · Light (2 diffs)", showBackground = true, backgroundColor = CHANGES_PREVIEW_LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun ChangesScreenLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        ChangesScreen(diffs = fakeDiffs, onBack = {})
    }
}

@Preview(name = "Changes · Dark (2 diffs)", showBackground = true, backgroundColor = CHANGES_PREVIEW_DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ChangesScreenDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        ChangesScreen(diffs = fakeDiffs, onBack = {})
    }
}
