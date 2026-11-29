package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.opencodex.data.ApprovalChoice
import app.opencodex.data.ApprovalRequest
import app.opencodex.data.ChatMessage
import app.opencodex.data.Seed
import app.opencodex.ui.components.AgentTopBar
import app.opencodex.ui.components.ApprovalSheet
import app.opencodex.ui.components.MessageBubble
import app.opencodex.ui.components.SmallPill
import app.opencodex.ui.components.ThinkingDots
import app.opencodex.ui.theme.OC

@Composable
fun AgentScreen(
    threadId: String,
    messages: List<ChatMessage>,
    thinking: Boolean,
    approval: ApprovalRequest?,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onChoice: (ApprovalChoice) -> Unit,
    onOpenChanges: () -> Unit,
) {
    var input by remember(threadId) { mutableStateOf("") }
    val thread = Seed.threads.firstOrNull { it.id == threadId }
    val agent = Seed.agents.firstOrNull { it.id == thread?.agentId }

    Box(Modifier.fillMaxSize().background(OC.Bg)) {
        Column(Modifier.fillMaxSize()) {
            AgentTopBar(
                title = thread?.title ?: "launch-room",
                subtitle = if (threadId == "launch") "Channel" else "Main chat",
                color = if (agent != null) Color(agent.color) else OC.Indigo,
                onBack = onBack,
                onMenu = onOpenChanges,
            )

            LazyColumn(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                reverseLayout = false,
            ) {
                items(messages, key = { it.id }) { message ->
                    MessageBubble(message)
                }
                if (thinking) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ThinkingDots()
                            Spacer(Modifier.width(8.dp))
                            Text("Codex está pensando…", style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.TextFaint)
                        }
                    }
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallPill("gpt-5-codex", OC.Purple)
                Spacer(Modifier.width(6.dp))
                SmallPill("ask to approve", OC.Amber)
                Spacer(Modifier.weight(1f))
                if (thinking) {
                    IconButton(onClick = onStop) {
                        Icon(Icons.Default.Stop, "Interromper", tint = OC.Red)
                    }
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { },
                    modifier = Modifier
                        .size(38.dp)
                        .background(OC.SurfaceHigh, CircleShape),
                ) {
                    Icon(Icons.Default.Add, "Anexar", tint = OC.TextMuted)
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .height(46.dp)
                        .background(OC.SurfaceHigh, RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        singleLine = false,
                        maxLines = 3,
                        textStyle = app.opencodex.ui.theme.Typography.bodyMedium.copy(color = OC.Text),
                        decorationBox = { inner ->
                            if (input.isEmpty()) {
                                Text(
                                    "Ask ${thread?.title ?: "Codex"}",
                                    style = app.opencodex.ui.theme.Typography.bodyMedium,
                                    color = OC.TextFaint,
                                )
                            }
                            inner()
                        },
                    )
                }
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (input.isNotBlank()) {
                            onSend(input)
                            input = ""
                        }
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .background(OC.Purple, CircleShape),
                ) {
                    Icon(
                        if (input.isBlank()) Icons.Default.Mic else Icons.Default.Send,
                        "Enviar",
                        tint = OC.Bg,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        approval?.let { ApprovalSheet(it, onChoice) }
    }
}
