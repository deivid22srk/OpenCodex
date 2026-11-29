package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.opencodex.R
import app.opencodex.data.ApprovalChoice
import app.opencodex.data.ApprovalRequest
import app.opencodex.data.ChatMessage
import app.opencodex.features.FeatureCommandId
import app.opencodex.features.FeatureProtocol
import app.opencodex.features.FeatureViewModel
import app.opencodex.features.featureCommands
import app.opencodex.ui.components.AgentTopBar
import app.opencodex.ui.components.MessageBubble
import app.opencodex.ui.components.SmallPill
import app.opencodex.ui.components.ThinkingDots
import app.opencodex.ui.theme.OC

/**
 * Chat screen with the slash-command bar and `@` file mentions. It reuses the
 * existing design-system components and the normal AppViewModel callbacks, so
 * enabling/disabling it only changes MainActivity wiring.
 */
@Composable
fun FeatureChatScreen(
    threadId: String,
    title: String,
    messages: List<ChatMessage>,
    thinking: Boolean,
    feature: FeatureViewModel,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onOpenPanel: () -> Unit,
) {
    var input by remember(threadId) { mutableStateOf("") }
    val disabled by feature.disabled.collectAsStateWithLifecycle()
    val model by feature.model.collectAsStateWithLifecycle()
    val effort by feature.effort.collectAsStateWithLifecycle()
    val approval by feature.approval.collectAsStateWithLifecycle()
    val sandbox by feature.sandbox.collectAsStateWithLifecycle()
    val matches by feature.matches.collectAsStateWithLifecycle()
    val pendingMention by feature.pendingMention.collectAsStateWithLifecycle()

    val commands = remember(threadId, thinking, disabled) {
        featureCommands(threadId, thinking, disabled)
    }
    val mentionQuery = remember(input) {
        val at = input.lastIndexOf('@')
        if (at >= 0) {
            val q = input.substring(at + 1)
            q.takeIf { it.isNotEmpty() && !it.contains(' ') && !it.contains('\n') }
        } else null
    }

    LaunchedEffect(mentionQuery) {
        if (mentionQuery.isNullOrBlank()) feature.clearSearch() else feature.searchFiles(mentionQuery)
    }
    LaunchedEffect(pendingMention) {
        pendingMention?.let { path ->
            val at = input.lastIndexOf('@')
            input = if (at >= 0) input.substring(0, at) + "@$path " else input + "@$path "
            feature.consumeMention()
        }
    }

    Box(Modifier.fillMaxSize().background(OC.Bg)) {
        Column(Modifier.fillMaxSize()) {
            AgentTopBar(
                title = title,
                subtitle = stringResource(R.string.oc_chat_subtitle, threadId.take(8)),
                color = OC.Indigo,
                onBack = onBack,
                onMenu = onOpenPanel,
            )

            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(messages, key = { it.id }) { message -> MessageBubble(message) }
                if (thinking) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ThinkingDots()
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.oc_chat_thinking),
                                style = app.opencodex.ui.theme.Typography.labelSmall,
                                color = OC.TextFaint,
                            )
                        }
                    }
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                commands.forEach { command ->
                    Text(
                        command.id.label,
                        modifier = Modifier
                            .alpha(if (command.enabled) 1f else 0.38f)
                            .background(OC.SurfaceHigh, RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .let { m -> if (command.enabled) m.clickableSafe { onCommand(command.id, feature, threadId, onOpenPanel) } else m },
                        style = app.opencodex.ui.theme.Typography.labelSmall,
                        color = if (command.enabled) OC.Purple else OC.TextFaint,
                    )
                }
            }
            commands.firstOrNull { !it.enabled && it.reason != null }?.reason?.let { reason ->
                Text(
                    stringResource(R.string.oc_chat_command_reason, reason),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    style = app.opencodex.ui.theme.Typography.labelSmall,
                    color = OC.Amber,
                )
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                val modelLabel = model ?: stringResource(R.string.oc_chat_model_default)
                val effortValue = effort
                val modelPill = if (effortValue != null) {
                    stringResource(R.string.oc_chat_model_effort, modelLabel, effortValue)
                } else modelLabel
                SmallPill(modelPill, OC.Purple)
                Spacer(Modifier.width(6.dp))
                SmallPill(
                    if (approval == "never") {
                        stringResource(R.string.oc_chat_approval_none)
                    } else {
                        stringResource(R.string.oc_chat_approval_ask)
                    },
                    OC.Amber,
                )
                Spacer(Modifier.width(6.dp))
                if (sandbox != null && sandbox != "danger-full-access") {
                    SmallPill(stringResource(R.string.oc_chat_sandbox_untrusted), OC.Red)
                }
                Spacer(Modifier.weight(1f))
                if (thinking) {
                    IconButton(onClick = onStop) {
                        Icon(Icons.Default.Stop, stringResource(R.string.oc_chat_stop), tint = OC.Red)
                    }
                }
            }

            if (mentionQuery != null && matches.isNotEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .background(OC.SurfaceHigh, RoundedCornerShape(12.dp)),
                ) {
                    matches.take(6).forEach { match ->
                        Text(
                            match.fileName,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .let { m -> m.clickableSafe { feature.pickFile(match.path) } },
                            style = app.opencodex.ui.theme.Typography.labelSmall,
                            color = OC.Text,
                        )
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
                                    stringResource(R.string.oc_chat_hint),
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
                            val steered = if (thinking) feature.steer(threadId, input.trim()) else false
                            if (!steered) onSend(input.trim())
                            input = ""
                        }
                    },
                    modifier = Modifier.size(38.dp).background(OC.Purple, CircleShape),
                ) {
                    Icon(
                        Icons.Default.Send,
                        if (thinking) {
                            stringResource(R.string.oc_chat_send_steer)
                        } else {
                            stringResource(R.string.oc_chat_send)
                        },
                        tint = OC.Bg,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun onCommand(
    id: FeatureCommandId,
    feature: FeatureViewModel,
    threadId: String,
    openPanel: () -> Unit,
) {
    feature.runCommand(id, threadId)
    if (id == FeatureCommandId.RESUME || id == FeatureCommandId.DIFF ||
        id == FeatureCommandId.STATUS || id == FeatureCommandId.INIT
    ) openPanel()
}

private fun Modifier.clickableSafe(onClick: () -> Unit): Modifier =
    clickable(onClick = onClick)
