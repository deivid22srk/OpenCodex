package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.opencodex.data.Seed
import app.opencodex.data.Thread
import app.opencodex.ui.components.BlobAvatar
import app.opencodex.ui.components.SectionHeader
import app.opencodex.ui.components.SmallPill
import app.opencodex.ui.theme.OC

@Composable
fun HomeScreen(
    onOpenThread: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenChanges: () -> Unit,
) {
    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(OC.Bg),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BlobAvatar(OC.Orange, size = 34.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("OpenCodex", style = app.opencodex.ui.theme.Typography.titleLarge, color = OC.Text)
                    Text(Seed.project.updated, style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.TextMuted)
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
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Seed.agents.take(4).forEach { agent ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { onOpenThread(agent.id) },
                    ) {
                        BlobAvatar(Color(agent.color), size = 48.dp)
                        Spacer(Modifier.height(8.dp))
                        Text(agent.name, style = app.opencodex.ui.theme.Typography.labelMedium, color = OC.Text)
                        Text(
                            agent.role,
                            style = app.opencodex.ui.theme.Typography.labelSmall,
                            color = OC.TextFaint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(14.dp))
            SectionHeader("Agents", "3") { onOpenThread("campaign") }
        }

        items(Seed.threads, key = { it.id }) { thread ->
            ThreadRow(thread) { onOpenThread(thread.id) }
        }

        item {
            Spacer(Modifier.height(12.dp))
            SectionHeader("Channels")
        }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .clickable { onOpenThread("launch") },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(38.dp)
                        .background(OC.Indigo.copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("#", style = app.opencodex.ui.theme.Typography.titleLarge, color = OC.Indigo)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("launch-room", style = app.opencodex.ui.theme.Typography.titleSmall, color = OC.Text)
                    Text("5 agents · launch work", style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.TextMuted)
                }
                Text("3:02 PM", style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.TextFaint)
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(46.dp)
                    .background(OC.Surface, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null, tint = OC.TextFaint, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Search or type @ to start a thread", style = app.opencodex.ui.theme.Typography.bodySmall, color = OC.TextFaint)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ThreadRow(thread: Thread, onClick: () -> Unit) {
    val agent = Seed.agents.firstOrNull { it.id == thread.agentId }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        BlobAvatar(if (agent != null) Color(agent.color) else OC.Purple, size = 40.dp, sleepy = thread.id == "travel")
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(thread.title, style = app.opencodex.ui.theme.Typography.titleSmall, color = OC.Text, modifier = Modifier.weight(1f))
                Text(thread.time, style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.TextFaint)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                thread.preview,
                style = app.opencodex.ui.theme.Typography.bodySmall,
                color = OC.TextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (thread.unread > 0) {
            Spacer(Modifier.width(8.dp))
            SmallPill("${thread.unread}", OC.Purple)
        }
    }
}
