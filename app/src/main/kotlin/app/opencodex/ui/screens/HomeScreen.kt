package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.codex.ThreadSummary
import app.opencodex.ui.components.BlobAvatar
import app.opencodex.ui.components.EmptyState
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.components.SectionHeader
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    threads: List<ThreadSummary>,
    onOpenThread: (String) -> Unit,
    onNewThread: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenChanges: () -> Unit,
    onOpenPanel: () -> Unit = {},
) {
    val c = OCColors.current
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val visible = remember(threads, query) {
        if (query.isBlank()) threads
        else threads.filter {
            (it.name ?: it.preview.orEmpty()).contains(query, ignoreCase = true) ||
                it.preview?.contains(query, ignoreCase = true) == true
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(c.bg)) {
        val wide = maxWidth >= 600.dp
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl, vertical = OCSpace.lg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BlobAvatar(c.orange, size = 34.dp)
                    Spacer(Modifier.width(OCSpace.md))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.app_name), style = OCType.titleLarge, color = c.text)
                        Text(stringResource(R.string.oc_home_subtitle), style = OCType.labelSmall, color = c.textMuted)
                    }
                    IconButton(onClick = onOpenPanel, modifier = Modifier.size(OCSize.touch)) {
                        Icon(
                            Icons.Default.Extension,
                            contentDescription = stringResource(R.string.oc_panel_title),
                            tint = c.textMuted,
                        )
                    }
                    IconButton(
                        onClick = { searching = !searching },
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
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(stringResource(R.string.oc_home_search)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = OCSpace.xl, vertical = OCSpace.sm),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(OCRadius.md),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.purple,
                            unfocusedBorderColor = c.stroke,
                            focusedTextColor = c.text,
                            unfocusedTextColor = c.text,
                            focusedLabelColor = c.textMuted,
                            unfocusedLabelColor = c.textFaint,
                        ),
                    )
                }
            }

            item {
                PrimaryButton(
                    text = stringResource(R.string.oc_home_new_conversation),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl),
                    color = c.purple,
                    onClick = onNewThread,
                )
            }

            item {
                Spacer(Modifier.height(OCSpace.lg))
                SectionHeader(stringResource(R.string.oc_home_threads), stringResource(R.string.oc_home_thread_count, visible.size)) { onNewThread() }
            }

            if (visible.isEmpty()) {
                item {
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
                        accent = c.purple,
                        actionLabel = if (query.isBlank()) stringResource(R.string.oc_home_new_conversation) else null,
                        onAction = onNewThread,
                    )
                }
            } else {
                items(visible, key = { it.id }) { thread ->
                    androidx.compose.foundation.layout.Box(
                        Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        ThreadRow(
                            thread,
                            card = wide,
                            modifier = if (wide) Modifier.widthIn(max = 520.dp) else Modifier,
                        ) { onOpenThread(thread.id) }
                    }
                }
            }
            item { Spacer(Modifier.height(OCSpace.xxl)) }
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
            .background(if (card) c.surface else Color.Transparent, androidx.compose.foundation.shape.RoundedCornerShape(if (card) OCRadius.lg else 0.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.md)
            .then(if (card) Modifier.padding(horizontal = OCSpace.xs, vertical = OCSpace.xs) else Modifier),
        verticalAlignment = Alignment.Top,
    ) {
        BlobAvatar(c.purple, size = 40.dp)
        Spacer(Modifier.width(OCSpace.md))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    thread.name ?: thread.preview?.take(48)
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
