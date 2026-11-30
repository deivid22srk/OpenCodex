package app.opencodex.ui.screens

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.opencodex.R
import app.opencodex.codex.ThreadSummary
import app.opencodex.ui.theme.OpenCodexTheme
import app.opencodex.ui.components.BlobAvatar
import app.opencodex.ui.components.EmptyState
import app.opencodex.ui.components.ErrorState
import app.opencodex.ui.components.OcTextField
import app.opencodex.ui.components.SkeletonBar
import app.opencodex.ui.components.SyncErrorBanner
import app.opencodex.ui.components.ThemeIcon
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OCWindow
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lista de conversas: header com [ThemeIcon] + título + contagem, ações de
 * busca/alterações/recursos/configurações, FAB estendido "Nova conversa"
 * alinhado ao rodapé e skeleton nas 3 primeiras linhas durante a 1ª carga.
 *
 * P1-3 (rodada 1, problema 3): falha de rede/sync na carga NÃO vira
 * EmptyState — [threadsError] não-nulo (com lista vazia) mostra [ErrorState]
 * com "Tentar novamente" ([onRetryThreads] → `AppViewModel.refreshThreads`),
 * distinguindo "vazio real" de "falha de carga". P2-3 (rodada 3): falha com
 * lista JÁ carregada mostra [SyncErrorBanner] discreto no topo — dados stale
 * permanecem visíveis. Parâmetros opcionais (default) para não quebrar
 * hosts/previews existentes.
 */
@Composable
fun HomeScreen(
    threads: List<ThreadSummary>,
    onOpenThread: (String) -> Unit,
    onNewThread: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenChanges: () -> Unit,
    onOpenSandbox: () -> Unit = {},
    onOpenPanel: () -> Unit = {},
    threadsError: String? = null,
    onRetryThreads: (() -> Unit)? = null,
) {
    val c = OCColors.current
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val visible = remember(threads, query) {
        if (query.isBlank()) threads
        else threads.filter {
            (it.name ?: it.preview.orEmpty()).contains(query, ignoreCase = true) ||
                it.preview?.contains(query, ignoreCase = true) == true
        }
    }

    // Skeleton apenas na primeira carga da lista (sem sinal no VM — estado
    // simples: some quando chegam dados ou após um timeout honesto).
    var threadsLoadedOnce by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(threads) { if (threads.isNotEmpty()) threadsLoadedOnce = true }
    LaunchedEffect(Unit) {
        delay(1_500)
        threadsLoadedOnce = true
    }
    val loadingThreads = threads.isEmpty() && !threadsLoadedOnce

    BackHandler(enabled = searching) {
        searching = false
        query = ""
    }

    // Abrir a busca já posiciona o teclado no campo (UX de busca padrão).
    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(searching) {
        if (searching) searchFocusRequester.requestFocus()
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val wide = maxWidth >= 600.dp
        // P3-3: lista centralizada com largura máxima (720 dp) — reutiliza o
        // BoxWithConstraints já existente; o FAB fica alinhado à janela.
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                Modifier.widthIn(max = OCWindow.contentMax).fillMaxSize(),
                contentPadding = PaddingValues(bottom = OCSpace.section + OCSize.button + OCSpace.xxxl),
            ) {
                item(key = "home-header") {
                    // R3 problema 5: SEM heightIn fixa — a linha cresce com o
                    // wrap do subtítulo em fontScale alto (maxLines = 2 no
                    // subtítulo abaixo) e o padding vertical (xl) mantém o
                    // respiro header → 1ª row no ritmo da lista.
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl, vertical = OCSpace.xl),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ThemeIcon(size = 34.dp)
                        Spacer(Modifier.width(OCSpace.md))
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.oc_home_threads),
                                style = OCType.titleLarge,
                                color = c.text,
                            )
                            Text(
                                // Contagem no subtítulo via plurais: mais informativa
                                // que uma pílula de número solto e lida corretamente
                                // pelo TalkBack ("3 conversas do Codex").
                                pluralStringResource(
                                    R.plurals.oc_home_subtitle_count,
                                    visible.size,
                                    visible.size,
                                ),
                                // R3 problema 5: em fontScale 1.3 o wrap é ACEITO —
                                // mas deliberado: 2 linhas com interlinha próprio
                                // (16 sp), nunca espremido nem cortado.
                                style = OCType.labelSmall.copy(lineHeight = 16.sp),
                                color = c.textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = onOpenPanel, modifier = Modifier.size(OCSize.touch)) {
                            Icon(
                                Icons.Default.Extension,
                                contentDescription = stringResource(R.string.oc_panel_title),
                                tint = c.textMuted,
                            )
                        }
                        IconButton(
                            onClick = {
                                searching = !searching
                                if (!searching) query = ""
                            },
                            modifier = Modifier.size(OCSize.touch),
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = if (searching) {
                                    stringResource(R.string.oc_home_search_close)
                                } else {
                                    stringResource(R.string.oc_home_search)
                                },
                                tint = c.textMuted,
                            )
                        }
                        IconButton(onClick = onOpenChanges, modifier = Modifier.size(OCSize.touch)) {
                            Icon(
                                Icons.Default.Description,
                                contentDescription = stringResource(R.string.oc_home_open_changes),
                                tint = c.textMuted,
                            )
                        }
                        IconButton(onClick = onOpenSandbox, modifier = Modifier.size(OCSize.touch)) {
                            Icon(
                                Icons.Default.Android,
                                contentDescription = stringResource(R.string.oc_home_open_sandbox),
                                tint = c.textMuted,
                            )
                        }
                        IconButton(onClick = onOpenSettings, modifier = Modifier.size(OCSize.touch)) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = stringResource(R.string.oc_home_open_settings),
                                tint = c.textMuted,
                            )
                        }
                    }
                }

                if (searching) {
                    item(key = "home-search") {
                        OcTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = stringResource(R.string.oc_home_search),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester)
                                .padding(horizontal = OCSpace.xl, vertical = OCSpace.sm),
                        )
                    }
                }

                if (loadingThreads) {
                    items(3, key = { "home-skeleton-$it" }) { ThreadRowSkeleton() }
                } else if (threadsError != null && threads.isEmpty()) {
                    // P1-3: erro SÓ quando a carga de fato falhou (sinal do VM) e
                    // não há dados — o EmptyState real (sem conversas) permanece
                    // intacto nos demais casos.
                    item(key = "home-error") {
                        ErrorState(
                            title = stringResource(R.string.oc_state_error_threads_title),
                            detail = buildString {
                                append(stringResource(R.string.oc_state_error_detail_generic))
                                threadsError?.takeIf { it.isNotBlank() }?.let {
                                    append('\n')
                                    append(it)
                                }
                            },
                            onRetry = onRetryThreads,
                        )
                    }
                } else if (visible.isEmpty()) {
                    item(key = "home-empty") {
                        EmptyState(
                            title = if (query.isBlank()) {
                                stringResource(R.string.oc_home_empty_title)
                            } else {
                                stringResource(R.string.oc_home_search_empty_title)
                            },
                            message = if (query.isBlank()) {
                                stringResource(R.string.oc_home_empty_message)
                            } else {
                                stringResource(R.string.oc_home_search_empty_message)
                            },
                            accent = c.accent,
                            actionLabel = if (query.isBlank()) stringResource(R.string.oc_home_new_conversation) else null,
                            onAction = onNewThread,
                        )
                    }
                } else {
                    // P2-3 (rodada 3): refresh falhou com lista EXISTENTE —
                    // banner discreto de sync no topo (erro + retry); o
                    // ErrorState em tela cheia segue reservado à lista vazia.
                    if (threadsError != null) {
                        item(key = "home-sync-banner") {
                            SyncErrorBanner(
                                message = threadsError,
                                onRetry = onRetryThreads,
                                modifier = Modifier
                                    .padding(horizontal = OCSpace.xl, vertical = OCSpace.sm),
                            )
                        }
                    }
                    items(visible, key = { it.id }) { thread ->
                        // R3 problema 1: UM só raio de largura em `wide` — os
                        // cards compartilham a MESMA coluna de 720 dp
                        // (`OCWindow.contentMax`, já aplicado ao LazyColumn
                        // acima) do header e do banner de sync; sem o cap de
                        // 520 dp que desalinhava as colunas no tablet.
                        ThreadRow(thread, card = wide) { onOpenThread(thread.id) }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            text = { Text(stringResource(R.string.oc_home_new_conversation)) },
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            onClick = onNewThread,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(OCSpace.xl),
            containerColor = c.accent,
            contentColor = c.onAccent,
        )
    }
}

/** Skeleton na forma de uma ThreadRow (3 linhas durante a primeira carga). */
@Composable
private fun ThreadRowSkeleton() {
    val c = OCColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.sm)
            .heightIn(min = OCSize.row),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier
                .size(OCSize.chipMinHeight)
                .background(c.surfaceHigh, RoundedCornerShape(OCRadius.lg)),
        )
        Spacer(Modifier.width(OCSpace.md))
        Column(Modifier.weight(1f)) {
            SkeletonBar(width = 160.dp)
            Spacer(Modifier.height(OCSpace.xs))
            SkeletonBar(width = 260.dp, height = 10.dp)
        }
    }
}

@Composable
private fun ThreadRow(
    thread: ThreadSummary,
    card: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = OCColors.current
    val time = if (thread.updatedAt > 0) {
        runCatching {
            SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()).format(Date(thread.updatedAt * 1000))
        }.getOrDefault("")
    } else ""
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = OCSize.row)
            // `clip` ANTES de background/clickable: o ripple respeita o raio do
            // card em vez de desenhar cantos retos sobre a superfície arredondada.
            .clip(RoundedCornerShape(if (card) OCRadius.lg else 0.dp))
            .background(if (card) c.surface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.md)
            // R5 (observação 6): SEM padding horizontal extra no modo card —
            // o avatar fica no MESMO raio `xl` do ícone do header e do banner
            // de sync (antes somava `xs` = offset de 4 dp no tablet); o
            // respiro vertical do card permanece.
            .then(if (card) Modifier.padding(vertical = OCSpace.xs) else Modifier),
        verticalAlignment = Alignment.Top,
    ) {
        BlobAvatar(c.accent, size = 40.dp)
        Spacer(Modifier.width(OCSpace.md))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    // P2-4 (rodada 3): título derivado de CONTEÚDO — nome,
                    // depois preview trimmed (preview só de espaços NÃO vira
                    // título); "Conversa <id8>" é o último recurso.
                    thread.name?.takeIf { it.isNotBlank() }
                        ?: thread.preview?.trim()?.takeIf { it.isNotBlank() }?.take(48)
                        ?: stringResource(R.string.oc_thread_fallback_title, thread.id.take(8)),
                    style = OCType.titleSmall,
                    color = c.text,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(OCSpace.xs))
                Text(time, style = OCType.labelSmall, color = c.textFaint)
            }
            Spacer(Modifier.height(OCSpace.xs))
            Text(
                thread.preview.orEmpty(),
                style = OCType.bodySmall,
                color = c.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------- Previews

private const val HOME_PREVIEW_LIGHT_BG = 0xFFF7F6FA
private const val HOME_PREVIEW_DARK_BG = 0xFF0A0910

@Preview(name = "Home · Light", showBackground = true, backgroundColor = HOME_PREVIEW_LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun HomeScreenLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        HomeScreen(
            threads = fakeThreads,
            onOpenThread = {},
            onNewThread = {},
            onOpenSettings = {},
            onOpenChanges = {},
            onOpenPanel = {},
        )
    }
}

@Preview(name = "Home · Dark (vazio)", showBackground = true, backgroundColor = HOME_PREVIEW_DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeScreenDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        HomeScreen(
            threads = emptyList(),
            onOpenThread = {},
            onNewThread = {},
            onOpenSettings = {},
            onOpenChanges = {},
            onOpenPanel = {},
        )
    }
}

@Preview(name = "Home · Dark (erro + retry)", showBackground = true, backgroundColor = HOME_PREVIEW_DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeScreenDarkErrorPreview() {
    OpenCodexTheme(darkTheme = true) {
        // P1-3: estado de erro com retry — nunca EmptyState quando a carga falhou.
        HomeScreen(
            threads = emptyList(),
            threadsError = "connection reset by peer",
            onRetryThreads = {},
            onOpenThread = {},
            onNewThread = {},
            onOpenSettings = {},
            onOpenChanges = {},
            onOpenPanel = {},
        )
    }
}

@Preview(name = "Home · Dark (sync falho + lista)", showBackground = true, backgroundColor = HOME_PREVIEW_DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeScreenDarkSyncBannerPreview() {
    OpenCodexTheme(darkTheme = true) {
        // P2-3 (rodada 3): refresh falhou com lista EXISTENTE — banner discreto
        // no topo, dados stale visíveis (erro já localizado via uiErrorFor).
        HomeScreen(
            threads = fakeThreads,
            threadsError = fakeThreadsSyncError,
            onRetryThreads = {},
            onOpenThread = {},
            onNewThread = {},
            onOpenSettings = {},
            onOpenChanges = {},
            onOpenPanel = {},
        )
    }
}
