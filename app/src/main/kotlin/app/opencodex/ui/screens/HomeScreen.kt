package app.opencodex.ui.screens

import android.text.format.DateUtils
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.codex.ThreadSummary
import app.opencodex.ui.components.BlobAvatar
import app.opencodex.ui.components.BrandMark
import app.opencodex.ui.components.EmptyState
import app.opencodex.ui.components.ErrorState
import app.opencodex.ui.components.OcChip
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.components.SkeletonBar
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/** Sugestões de primeira mensagem: reduzem a "tela em branco" do primeiro uso. */
private data class QuickPrompt(
    val labelRes: Int,
    val promptRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private val quickPrompts = listOf(
    QuickPrompt(R.string.oc_home_quick_explain, R.string.oc_home_quick_explain_prompt, Icons.Default.Translate),
    QuickPrompt(R.string.oc_home_quick_review, R.string.oc_home_quick_review_prompt, Icons.Default.BugReport),
    QuickPrompt(R.string.oc_home_quick_feature, R.string.oc_home_quick_feature_prompt, Icons.Default.RocketLaunch),
    QuickPrompt(R.string.oc_home_quick_tests, R.string.oc_home_quick_tests_prompt, Icons.Default.AutoAwesome),
)

/**
 * Home: identidade no topo, um cartão de ação primária (nova conversa +
 * sugestões) e a lista de conversas reais com todos os estados — carregando
 * (skeleton), erro recuperável, vazio e busca sem resultados.
 */
@Composable
fun HomeScreen(
    threads: List<ThreadSummary>,
    onOpenThread: (String) -> Unit,
    onNewThread: () -> Unit,
    onQuickStart: (String) -> Unit,
    onOpenPanel: () -> Unit = {},
    loading: Boolean = false,
    error: String? = null,
    onRetry: () -> Unit = {},
) {
    val c = OCColors.current
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val visible = remember(threads, query) {
        if (query.isBlank()) {
            threads
        } else {
            threads.filter {
                (it.name ?: it.preview.orEmpty()).contains(query, ignoreCase = true) ||
                    it.preview?.contains(query, ignoreCase = true) == true
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(c.bg)) {
        val expanded = maxWidth >= 720.dp
        val horizontal = if (expanded) OCSpace.xxl else OCSpace.lg
        Column(Modifier.fillMaxSize()) {
            OcTopBar(
                title = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.oc_home_subtitle),
                leading = { BrandMark(size = 38.dp) },
                actions = {
                    IconButton(
                        onClick = onOpenPanel,
                        modifier = Modifier.size(OCSize.touch),
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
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
                            tint = if (searching) c.purple else c.textMuted,
                        )
                    }
                },
            )

            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = OCSpace.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "hero") {
                    Box(Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = horizontal)) {
                        if (searching) {
                            SearchBar(
                                query = query,
                                onQueryChange = { query = it },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            HeroCard(
                                onNewThread = onNewThread,
                                onQuickStart = onQuickStart,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                if (error != null) {
                    item(key = "error") {
                        Box(Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = horizontal)) {
                            ErrorState(
                                title = stringResource(R.string.oc_home_error_title),
                                detail = error,
                                modifier = Modifier.padding(vertical = OCSpace.sm),
                                onRetry = onRetry,
                            )
                        }
                    }
                }

                item(key = "section") {
                    Row(
                        Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .padding(
                                start = horizontal,
                                end = horizontal,
                                top = OCSpace.xxl,
                                bottom = OCSpace.sm,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (searching && query.isNotBlank()) {
                                stringResource(R.string.oc_home_results)
                            } else {
                                stringResource(R.string.oc_home_threads)
                            },
                            style = OCType.titleMedium,
                            color = c.text,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(Modifier.width(OCSpace.sm))
                        if (visible.isNotEmpty()) {
                            Text(
                                visible.size.toString(),
                                style = OCType.labelSmall,
                                color = c.textMuted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(OCRadius.pill))
                                    .background(c.surfaceHigh)
                                    .padding(horizontal = OCSpace.sm, vertical = OCSpace.xxs),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        if (!searching) {
                            Text(
                                stringResource(R.string.oc_home_refresh),
                                style = OCType.labelMedium,
                                color = c.purple,
                                modifier = Modifier
                                    .heightIn(min = OCSize.touch)
                                    .clip(RoundedCornerShape(OCRadius.sm))
                                    .clickable(role = Role.Button, onClick = onRetry)
                                    .padding(horizontal = OCSpace.sm, vertical = OCSpace.md),
                            )
                        }
                    }
                }

                if (loading && threads.isEmpty()) {
                    item(key = "skeleton") {
                        ThreadSkeleton(
                            Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxWidth()
                                .padding(horizontal = horizontal),
                        )
                    }
                } else if (visible.isEmpty()) {
                    item(key = "empty") {
                        Box(Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
                            if (query.isBlank()) {
                                EmptyState(
                                    title = stringResource(R.string.oc_home_empty_title),
                                    message = stringResource(R.string.oc_home_empty_message),
                                    accent = c.purple,
                                    actionLabel = stringResource(R.string.oc_home_new_conversation),
                                    onAction = onNewThread,
                                )
                            } else {
                                EmptyState(
                                    title = stringResource(R.string.oc_home_search_empty_title),
                                    message = stringResource(R.string.oc_home_search_empty_message),
                                    accent = c.textMuted,
                                    icon = Icons.Default.SearchOff,
                                )
                            }
                        }
                    }
                } else {
                    items(visible, key = { it.id }, contentType = { "thread" }) { thread ->
                        Box(
                            Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = horizontal),
                        ) {
                            ThreadCard(thread = thread, onClick = { onOpenThread(thread.id) })
                        }
                    }
                }
            }
        }
    }
}

/** Cartão de destaque: ação principal + sugestões com rolagem horizontal. */
@Composable
private fun HeroCard(
    onNewThread: () -> Unit,
    onQuickStart: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OCColors.current
    val shape = RoundedCornerShape(OCRadius.xl)
    Box(
        modifier
            .clip(shape)
            .background(c.surface)
            .border(OCSize.divider, c.stroke.copy(alpha = 0.6f), shape),
    ) {
        // Brilho sutil de marca no canto superior direito (não é uma cor solta:
        // deriva dos acentos do tema e funciona nos dois modos).
        Box(
            Modifier
                .fillMaxWidth()
                .height(180.dp)
                .background(
                    Brush.linearGradient(
                        listOf(
                            c.purple.copy(alpha = if (c.isDark) 0.22f else 0.12f),
                            c.indigo.copy(alpha = if (c.isDark) 0.08f else 0.05f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Column(Modifier.padding(OCSpace.xl)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(c.green.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(c.green),
                    )
                }
                Spacer(Modifier.width(OCSpace.sm))
                Text(
                    stringResource(R.string.oc_home_status_ready),
                    style = OCType.labelSmall,
                    color = c.green,
                )
            }
            Spacer(Modifier.height(OCSpace.md))
            Text(
                stringResource(R.string.oc_home_hero_title),
                style = OCType.headlineMedium,
                color = c.text,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(OCSpace.xs))
            Text(
                stringResource(R.string.oc_home_hero_subtitle),
                style = OCType.bodyMedium,
                color = c.textMuted,
            )
            Spacer(Modifier.height(OCSpace.lg))
            PrimaryButton(
                text = stringResource(R.string.oc_home_new_conversation),
                modifier = Modifier.fillMaxWidth(),
                onClick = onNewThread,
            )
            Spacer(Modifier.height(OCSpace.lg))
            Text(
                stringResource(R.string.oc_home_quick_label),
                style = OCType.labelSmall,
                color = c.textFaint,
            )
            Spacer(Modifier.height(OCSpace.sm))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(OCSpace.sm),
                contentPadding = PaddingValues(end = OCSpace.xl),
            ) {
                items(quickPrompts, key = { it.labelRes }) { prompt ->
                    val promptText = stringResource(prompt.promptRes)
                    OcChip(
                        label = stringResource(prompt.labelRes),
                        leadingIcon = prompt.icon,
                        onClick = { onQuickStart(promptText) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OCColors.current
    androidx.compose.material3.OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = { Text(stringResource(R.string.oc_home_search), style = OCType.bodyMedium) },
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = c.textMuted,
                modifier = Modifier.size(OCSize.iconInline),
            )
        },
        modifier = modifier.padding(top = OCSpace.sm),
        shape = RoundedCornerShape(OCRadius.md),
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.purple,
            unfocusedBorderColor = c.stroke,
            focusedTextColor = c.text,
            unfocusedTextColor = c.text,
            focusedContainerColor = c.surface,
            unfocusedContainerColor = c.surface,
            cursorColor = c.purple,
        ),
    )
}

@Composable
private fun ThreadCard(
    thread: ThreadSummary,
    onClick: () -> Unit,
) {
    val c = OCColors.current
    val title = thread.name?.takeIf { it.isNotBlank() }
        ?: thread.preview?.take(64)?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.oc_thread_fallback_title, thread.id.take(8))
    val time = remember(thread.updatedAt) { relativeTime(thread.updatedAt) }
    val openLabel = stringResource(R.string.oc_cd_open_thread)

    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = OCSpace.xxs)
            .clip(RoundedCornerShape(OCRadius.lg))
            .clickable(role = Role.Button, onClickLabel = openLabel, onClick = onClick)
            .padding(horizontal = OCSpace.md, vertical = OCSpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BlobAvatar(c.purple, size = 40.dp)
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
                if (time.isNotEmpty()) {
                    Spacer(Modifier.width(OCSpace.sm))
                    Text(time, style = OCType.labelSmall, color = c.textFaint, maxLines = 1)
                }
            }
            val preview = thread.preview
            if (!preview.isNullOrBlank() && preview != title) {
                Spacer(Modifier.height(OCSpace.xxs))
                Text(
                    preview,
                    style = OCType.bodySmall,
                    color = c.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(OCSpace.xs))
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = c.textFaint,
            modifier = Modifier.size(OCSize.iconInline),
        )
    }
}

@Composable
private fun ThreadSkeleton(modifier: Modifier = Modifier) {
    Column(modifier) {
        repeat(4) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = OCSpace.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBar(width = 40.dp, height = 40.dp, shape = RoundedCornerShape(OCRadius.md))
                Spacer(Modifier.width(OCSpace.md))
                Column(Modifier.weight(1f)) {
                    SkeletonBar(width = 180.dp, height = 14.dp)
                    Spacer(Modifier.height(OCSpace.sm))
                    SkeletonBar(width = 260.dp, height = 10.dp)
                }
            }
        }
    }
}

/** Tempo relativo localizado pelo próprio Android (pt-BR/en sem tabela manual). */
private fun relativeTime(epochSeconds: Long): String {
    if (epochSeconds <= 0) return ""
    return runCatching {
        DateUtils.getRelativeTimeSpanString(
            epochSeconds * 1000,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE,
        ).toString()
    }.getOrDefault("")
}
