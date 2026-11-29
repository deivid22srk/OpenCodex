package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.opencodex.codex.ThreadSummary
import app.opencodex.ui.components.BlobAvatar
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.components.SectionHeader
import app.opencodex.ui.theme.OC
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
) {
    LazyColumn(Modifier.fillMaxSize().background(OC.Bg)) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BlobAvatar(OC.Orange, size = 34.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("OpenCodex", style = app.opencodex.ui.theme.Typography.titleLarge, color = OC.Text)
                    Text("Conversas do Codex", style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.TextMuted)
                }
                IconButton(onClick = onOpenChanges) {
                    Icon(Icons.Default.Search, "Mudanças", tint = OC.TextMuted)
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, "Configurações", tint = OC.TextMuted)
                }
            }
        }

        item {
            PrimaryButton(
                text = "Nova conversa",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                color = OC.Purple,
                onClick = onNewThread,
            )
        }

        item {
            Spacer(Modifier.height(18.dp))
            SectionHeader("Conversas", "${threads.size}") { onNewThread() }
        }

        if (threads.isEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "Nenhuma conversa ainda",
                        style = app.opencodex.ui.theme.Typography.titleLarge,
                        color = OC.Text,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Toque em “Nova conversa” para começar a programar com o Codex.",
                        style = app.opencodex.ui.theme.Typography.bodySmall,
                        color = OC.TextMuted,
                    )
                }
            }
        } else {
            items(threads, key = { it.id }) { thread -> ThreadRow(thread) { onOpenThread(thread.id) } }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ThreadRow(thread: ThreadSummary, onClick: () -> Unit) {
    val time = if (thread.updatedAt > 0) {
        runCatching {
            SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()).format(Date(thread.updatedAt * 1000))
        }.getOrDefault("")
    } else ""
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        BlobAvatar(OC.Purple, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    thread.name ?: thread.preview?.take(48) ?: "Conversa ${thread.id.take(8)}",
                    style = app.opencodex.ui.theme.Typography.titleSmall,
                    color = OC.Text,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(time, style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.TextFaint)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                thread.preview.orEmpty(),
                style = app.opencodex.ui.theme.Typography.bodySmall,
                color = OC.TextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
