package app.opencodex.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import app.opencodex.R
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/**
 * Abas do painel de recursos (ordem de exibição no [FeaturePanelSheet]).
 * O rótulo de cada aba é resolvido por recursos via [titleRes] (`@StringRes`,
 * pt-BR/en) — nenhuma string de UI no código.
 */
enum class PanelTab(@StringRes val titleRes: Int) {
    MODELS(R.string.oc_panel_tab_model),
    SECURITY(R.string.oc_panel_tab_security),
    THREADS(R.string.oc_panel_tab_threads),
    FILES(R.string.oc_panel_tab_files),
    STATUS(R.string.oc_panel_tab_status),
}

/**
 * SHELL do painel de recursos: [ModalBottomSheet] M3 (`skipPartiallyExpanded
 * = false`, drag handle padrão, superfície `surfaceSheet`) com `TabRow`
 * scrollável de 5 abas (altura ≥ 48 dp, indicador `purple`) e slot
 * `content(tab)` para o conteúdo de cada aba. O estado da aba é do dono
 * (host) via [selectedTab]/[onTabSelected], salvo com `rememberSaveable`.
 *
 * P3-1 (rodada 2): o M3 1.3 NÃO aplica insets de IME ao conteúdo por padrão
 * (`contentWindowInsets` = systemBars; teclado não levanta o sheet). Para o
 * campo de renomear/busca nunca ficar sob o teclado: insets zerados +
 * `navigationBarsPadding()` no shell + `imePadding()` nos blocos inferiores
 * (conteúdo da aba e mensagem) — o sheet cresce para cima quando o teclado
 * abre. (Confirmação em device segue pendente — sem emulador neste ambiente.)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeaturePanelSheet(
    selectedTab: PanelTab,
    onTabSelected: (PanelTab) -> Unit,
    onDismiss: () -> Unit,
    message: String?,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PanelTab) -> Unit,
) {
    val c = OCColors.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val onSheetMuted = c.onSurfaceSheet.copy(alpha = 0.7f)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = c.surfaceSheet,
        contentColor = c.onSurfaceSheet,
        shape = OCRadius.sheet,
        // Insets controlados manualmente (ver doc do componente): a barra de
        // navegação entra via navigationBarsPadding(); o IME via imePadding().
        // (M3 1.3 espera uma lambda @Composable aqui.)
        contentWindowInsets = { WindowInsets.systemBars.only(WindowInsetsSides.Horizontal) },
        modifier = modifier,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = OCSpace.xl, vertical = OCSpace.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ThemeIcon(size = OCSize.icon)
            Spacer(Modifier.width(OCSpace.sm))
            Column {
                Text(
                    stringResource(R.string.oc_panel_title),
                    style = OCType.titleMedium,
                    color = c.onSurfaceSheet,
                )
                Text(
                    stringResource(R.string.oc_panel_subtitle),
                    style = OCType.labelSmall,
                    color = onSheetMuted,
                )
            }
        }
        ScrollableTabRow(
            selectedTabIndex = selectedTab.ordinal,
            modifier = Modifier.fillMaxWidth().heightIn(min = OCSize.touch),
            containerColor = Color.Transparent,
            contentColor = c.onSurfaceSheet,
            edgePadding = OCSpace.xl,
            indicator = { tabPositions ->
                if (selectedTab.ordinal < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab.ordinal]),
                        color = c.purple,
                    )
                }
            },
        ) {
            PanelTab.entries.forEach { tab ->
                Tab(
                    selected = tab == selectedTab,
                    onClick = { onTabSelected(tab) },
                    text = {
                        Text(
                            stringResource(tab.titleRes),
                            style = OCType.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .imePadding()
                .padding(vertical = OCSpace.md),
        ) {
            // Conteúdo por aba: cada aba é um LazyColumn próprio (reciclagem real);
            // o container NÃO rola — evita scroll aninhado na mesma direção.
            content(selectedTab)
        }
        // Mensagem do FeatureViewModel: dispensável com alvo de toque ≥ 48 dp.
        val currentMessage = message
        if (currentMessage != null) {
            Row(
                Modifier
                    .padding(horizontal = OCSpace.xl)
                    .fillMaxWidth()
                    .heightIn(min = OCSize.touch)
                    .imePadding()
                    .clip(RoundedCornerShape(OCRadius.md))
                    .background(c.surfaceSheetControl)
                    .clickable(onClick = onDismissMessage)
                    .padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    currentMessage,
                    style = OCType.labelSmall,
                    color = c.onSurfaceSheet,
                    textAlign = TextAlign.Start,
                )
            }
        }
        Spacer(Modifier.height(OCSpace.xl))
        // navigationBarsPadding no fim do shell (insets horizontais só no M3):
        // mantém o respiro inferior da barra de navegação.
        Spacer(Modifier.navigationBarsPadding())
    }
}
