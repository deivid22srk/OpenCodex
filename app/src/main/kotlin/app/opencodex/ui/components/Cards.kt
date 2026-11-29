package app.opencodex.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.opencodex.data.ApprovalChoice
import app.opencodex.data.ApprovalRequest
import app.opencodex.data.ChatMessage
import app.opencodex.data.CommandInfo
import app.opencodex.data.CommandStatus
import app.opencodex.data.DiffInfo
import app.opencodex.ui.theme.OC

@Composable
fun MessageBubble(message: ChatMessage) {
    when {
        message.kind == app.opencodex.data.MessageKind.COMMAND && message.command != null ->
            CommandCard(message.command)
        message.kind == app.opencodex.data.MessageKind.DIFF && message.diff != null ->
            DiffCard(message.diff)
        else -> {
            val bubble = if (message.fromUser) Color(message.authorColor) else OC.SurfaceHigh
            val textColor = if (message.fromUser) OC.Bg else OC.Text
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 5.dp),
                horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start,
            ) {
                if (!message.fromUser) {
                    Text(
                        message.author,
                        style = app.opencodex.ui.theme.Typography.labelSmall,
                        color = OC.TextMuted,
                        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                    )
                }
                Text(
                    message.body,
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .background(bubble, RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    style = app.opencodex.ui.theme.Typography.bodyLarge,
                    color = textColor,
                )
            }
        }
    }
}

@Composable
fun CommandCard(command: CommandInfo) {
    var expanded by remember { mutableStateOf(false) }
    val statusColor = when (command.status) {
        CommandStatus.DONE -> OC.Green
        CommandStatus.FAILED -> OC.Red
        CommandStatus.RUNNING -> OC.Amber
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .background(OC.Surface, RoundedCornerShape(16.dp))
            .clickable { expanded = !expanded }
            .animateContentSize()
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Terminal, null, tint = OC.Purple, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Ran a command", style = app.opencodex.ui.theme.Typography.labelMedium, color = OC.TextMuted)
            Spacer(Modifier.weight(1f))
            Text(
                when (command.status) {
                    CommandStatus.DONE -> "${command.durationMs / 1000}s"
                    CommandStatus.FAILED -> "failed"
                    CommandStatus.RUNNING -> "running"
                },
                style = app.opencodex.ui.theme.Typography.labelSmall,
                color = statusColor,
            )
            Icon(Icons.Default.KeyboardArrowDown, null, tint = OC.TextFaint, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            command.command,
            fontFamily = FontFamily.Monospace,
            style = app.opencodex.ui.theme.Typography.bodySmall.copy(color = OC.Text),
        )
        if (expanded) {
            Spacer(Modifier.height(10.dp))
            Text(
                command.output.ifBlank { "Sem saída." },
                fontFamily = FontFamily.Monospace,
                style = app.opencodex.ui.theme.Typography.labelSmall.copy(color = OC.TextMuted),
            )
        }
    }
}

@Composable
fun DiffCard(diff: DiffInfo) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .background(OC.Surface, RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(diff.path, style = app.opencodex.ui.theme.Typography.labelMedium, color = OC.Text)
            Spacer(Modifier.weight(1f))
            Text("+${diff.added}", color = OC.Green, style = app.opencodex.ui.theme.Typography.labelSmall)
            Text(" −${diff.removed}", color = OC.Red, style = app.opencodex.ui.theme.Typography.labelSmall)
        }
        Spacer(Modifier.height(10.dp))
        diff.patch.lineSequence().forEach { line ->
            val color = when {
                line.startsWith("+") -> OC.Green
                line.startsWith("-") -> OC.Red
                line.startsWith("@@") -> OC.Purple
                else -> OC.TextMuted
            }
            Text(
                line,
                fontFamily = FontFamily.Monospace,
                style = app.opencodex.ui.theme.Typography.labelSmall.copy(color = color),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApprovalSheet(request: ApprovalRequest, onChoice: (ApprovalChoice) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { onChoice(ApprovalChoice.DENY) },
        sheetState = state,
        containerColor = OC.SurfaceSheet,
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text("${request.title} asks for approval", style = app.opencodex.ui.theme.Typography.labelMedium, color = OC.TextFaint)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("⚠", style = app.opencodex.ui.theme.Typography.titleLarge, color = OC.Amber)
                Spacer(Modifier.width(8.dp))
                Text(request.title, style = app.opencodex.ui.theme.Typography.titleLarge, color = Color(0xFF111114), fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
            Text(
                request.command,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFE9E9EE), RoundedCornerShape(14.dp))
                    .padding(16.dp),
                fontFamily = FontFamily.Monospace,
                style = app.opencodex.ui.theme.Typography.bodyMedium.copy(color = Color(0xFF33333A)),
            )
            Spacer(Modifier.height(8.dp))
            Text(request.reason, style = app.opencodex.ui.theme.Typography.bodySmall, color = Color(0xFF6B6B75))
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Allow
                androidx.compose.material3.Button(
                    onClick = { onChoice(ApprovalChoice.ONCE) },
                    modifier = Modifier.height(46.dp).weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE9E9EE),
                        contentColor = Color(0xFF111114),
                    ),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Allow", style = app.opencodex.ui.theme.Typography.labelLarge)
                    }
                }
                // Deny
                androidx.compose.material3.Button(
                    onClick = { onChoice(ApprovalChoice.DENY) },
                    modifier = Modifier.height(46.dp).weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE9E9EE),
                        contentColor = Color(0xFF111114),
                    ),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Close, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Deny", style = app.opencodex.ui.theme.Typography.labelLarge)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Sempre permitir nesta sessão",
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onChoice(ApprovalChoice.ALWAYS) }
                    .padding(vertical = 10.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                style = app.opencodex.ui.theme.Typography.labelMedium,
                color = Color(0xFF6B6B75),
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}
