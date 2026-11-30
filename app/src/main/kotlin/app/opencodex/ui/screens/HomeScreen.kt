package app.opencodex.ui.screens

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.codex.ThreadSummary
import app.opencodex.ui.components.BrandMark
import app.opencodex.ui.components.EmptyState
import app.opencodex.ui.components.ErrorState
import app.opencodex.ui.components.OcTextField
import app.opencodex.ui.components.SkeletonBar
import app.opencodex.ui.components.SyncErrorBanner
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OCWindow
import app.opencodex.ui.theme.OpenCodexTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lista de conversas.
 *
 * Header compacto com a marca, título "Conversas" e contagem; ações em ícones
 * (painel, busca, alterações, sandbox, configurações) e busca expansível com
 * foco automático. Corpo em cards (no tablet) ou linhas planas (no telefone),
 * com avatar, título, preview, hora e seta de navegação. Estados: skeleton na
 * 1ª carga, erro com retry ([ErrorState]) e banner de sync sobre dados stale.
 */
@Composable
fun HomeScreen(
    threads: List<ThreadSummary>,
    onOpenThread: (String) -> Unit,
    onNewThread: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenChanges: () -> Unit,
    onOpenSandbox: () -> Unit = {},
    onOpenIntegrations: () -> Unit = onOpenSandbox,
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
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = OCWindow.contentMax).fillMaxSize(),
                contentPadding = PaddingValues(bottom = OCSpace.section + OCSize.button + OCSpace.xxxl),
            ) {
                item(key = "home-header") {
                    HomeHeader(
                        count = visible.size,
                        searching = searching,
                        onToggleSearch = {
                            searching = !searching
                            if (!searching) query = ""
                        },
                        onOpenPanel = onOpenPanel,
                        onOpenChanges = onOpenChanges,
                        onOpenSandbox = onOpenSandbox,
                        onOpenIntegrations = onOpenIntegrations,
                        onOpenSettings = onOpenSettings,
                    )
                }

                item(key = "home-search") {
                    AnimatedVisibility(
                        visible = searching,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        OcTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = stringResource(R.string.oc_home_search),
                            singleLine = true,
                            trailing = {
                                if (query.isNotEmpty()) {
                                    IconButton(
                                        onClick = { query = "" },
                                        modifier = Modifier.size(OCSize.iconButton),
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = stringResource(R.string.oc_home_search_close),
                                            tint = c.textMuted,
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester)
                                .padding(horizontal = OCSpace.xl, vertical = OCSpace.sm),
                        )
                    }
                }

                if (loadingThreads) {
                    items(4, key = { "home-skeleton-$it" }) { ThreadRowSkeleton() }
                } else if (threadsError != null && threads.isEmpty()) {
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
                    if (threadsError != null) {
                        item(key = "home-sync-banner") {
                            SyncErrorBanner(
                                message = threadsError,
                                onRetry = onRetryThreads,
                                modifier = Modifier.padding(horizontal = OCSpace.xl, vertical = OCSpace.sm),
                            )
                        }
                    }
                    item(key = "home-list-label") {
                        Text(
                            if (query.isBlank()) {
                                stringResource(R.string.oc_home_recent)
                            } else {
                                stringResource(R.string.oc_home_search_results)
                            },
                            style = OCType.overline,
                            color = c.textFaint,
                            modifier = Modifier.padding(
                                start = OCSpace.xl,
                                end = OCSpace.xl,
                                top = OCSpace.sm,
                                bottom = OCSpace.xs,
                            ),
                        )
                    }
                    items(visible, key = { it.id }) { thread ->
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
            shape = RoundedCornerShape(OCRadius.pill),
        )
    }
}

/**
 * Cabeçalho da Home: marca + título/contagem e a régua de ações. Uma linha de
 * ações "de produto" (busca, painel) e um botão de overflow "mais" não
 * existem no app — mantemos os destinos reais, agrupados à direita.
 */
@Composable
private fun HomeHeader(
    count: Int,
    searching: Boolean,
    onToggleSearch: () -> Unit,
    onOpenPanel: () -> Unit,
    onOpenChanges: () -> Unit,
    onOpenSandbox: () -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val c = OCColors.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = OCSpace.xl, end = OCSpace.sm, top = OCSpace.lg, bottom = OCSpace.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandMark(size = 40.dp)
            Spacer(Modifier.width(OCSpace.md))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.oc_home_threads),
                    style = OCType.headlineMedium,
                    color = c.text,
                )
                Text(
                    pluralStringResource(R.plurals.oc_home_subtitle_count, count, count),
                    style = OCType.labelSmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Régua de ações com "pílulas" de ícone+texto só nos ícones-chave.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs),
            horizontalArrangement = Arrangement.spacedBy(OCSpace.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuickAction(
                icon = Icons.Default.Search,
                label = if (searching) stringResource(R.string.oc_home_search_close) else stringResource(R.string.oc_home_search),
                active = searching,
                onClick = onToggleSearch,
            )
            QuickAction(
                icon = Icons.Default.Description,
                label = stringResource(R.string.oc_home_open_changes),
                onClick = onOpenChanges,
            )
            QuickAction(
                icon = Icons.Default.Extension,
                label = stringResource(R.string.oc_panel_title),
                onClick = onOpenPanel,
            )
            Spacer(Modifier.weight(1f))
            RoundIconAction(
                icon = Icons.Default.Extension,
                contentDescription = stringResource(R.string.oc_home_integrations),
                onClick = onOpenIntegrations,
            )
            RoundIconAction(
                icon = Icons.Default.Settings,
                contentDescription = stringResource(R.string.oc_home_open_settings),
                onClick = onOpenSettings,
            )
        }
    }
}

/** Ação rápida: ícone + rótulo em pílula (≥ 48 dp de toque). */
@Composable
private fun QuickAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val c = OCColors.current
    Row(
        Modifier
            .heightIn(min = OCSize.touch)
            .clip(RoundedCornerShape(OCRadius.pill))
            .background(if (active) c.accentTint else c.surfaceElevated)
            .border(
                OCSize.divider,
                if (active) c.accent.copy(alpha = 0.4f) else c.borderSubtle,
                RoundedCornerShape(OCRadius.pill),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = OCSpace.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OCSpace.xs),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (active) c.accent else c.textMuted,
            modifier = Modifier.size(OCSize.iconInline),
        )
        Text(
            label,
            style = OCType.labelMedium,
            color = if (active) c.accent else c.text,
            maxLines = 1,
        )
    }
}

/** Ícone redondo sem rótulo (alvo 48 dp). */
@Composable
private fun RoundIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val c = OCColors.current
    IconButton(onClick = onClick, modifier = Modifier.size(OCSize.touch)) {
        Icon(icon, contentDescription = contentDescription, tint = c.textMuted)
    }
}

/** Skeleton na forma de uma ThreadRow (durante a primeira carga). */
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
        Box(
            Modifier
                .size(44.dp)
                .background(c.surfaceHigh, RoundedCornerShape(OCRadius.md)),
        )
        Spacer(Modifier.width(OCSpace.md))
        Column(Modifier.weight(1f)) {
            SkeletonBar(width = 160.dp)
            Spacer(Modifier.height(OCSpace.sm))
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
    val title = thread.name?.takeIf { it.isNotBlank() }
        ?: thread.preview?.trim()?.takeIf { it.isNotBlank() }?.take(48)
        ?: stringResource(R.string.oc_thread_fallback_title, thread.id.take(8))

    Row(
        modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (card) OCSpace.xl else OCSpace.md,
                vertical = if (card) OCSpace.xs else 0.dp,
            )
            .clip(RoundedCornerShape(OCRadius.md))
            .background(if (card) c.surfaceElevated else androidx.compose.ui.graphics.Color.Transparent)
            .then(
                if (card) Modifier.border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.md))
                else Modifier,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = OCSpace.md, vertical = OCSpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(OCRadius.md))
                .background(c.accentTint),
            contentAlignment = Alignment.Center,
        ) {
            BrandMark(size = 26.dp)
        }
        Spacer(Modifier.width(OCSpace.md))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = OCType.titleSmall,
                    color = c.text,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(OCSpace.sm))
                Text(time, style = OCType.caption, color = c.textFaint)
            }
            if (!thread.preview.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    thread.preview,
                    style = OCType.bodySmall,
                    color = c.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(OCSpace.xs))
        Icon(
            Icons.Default.ArrowForward,
            contentDescription = null,
            tint = c.textFaint,
            modifier = Modifier.size(OCSize.iconInline),
        )
    }
}

// ---------------------------------------------------------------- Previews

private const val HOME_PREVIEW_LIGHT_BG = 0xFFF4F6F9
private const val HOME_PREVIEW_DARK_BG = 0xFF0B0D11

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