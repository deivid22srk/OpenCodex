package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.ui.components.AgentTopBar
import app.opencodex.ui.components.CodeBlock
import app.opencodex.ui.components.EmptyState
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

@Composable
fun FilesScreen(files: List<String>, onRead: (String) -> String?, onBack: () -> Unit) {
    val c = OCColors.current
    var selected by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        AgentTopBar(stringResource(R.string.oc_files_title), stringResource(R.string.oc_files_subtitle), c.blue, onBack)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = OCSpace.xl, vertical = OCSpace.lg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.Folder,
                        contentDescription = stringResource(R.string.oc_files_folder_cd),
                        tint = c.blue,
                    )
                    Spacer(Modifier.width(OCSpace.md))
                    Text(stringResource(R.string.oc_files_workspace), style = OCType.titleSmall, color = c.text)
                }
            }
            if (files.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.oc_files_empty_title),
                        message = stringResource(R.string.oc_files_empty_message),
                        accent = c.blue,
                    )
                }
            } else {
                items(files, key = { it }) { name ->
                    val open = selected == name
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(if (open) c.surface else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { selected = if (open) null else name }
                            .padding(horizontal = OCSpace.xl, vertical = OCSpace.md),
                    ) {
                        Row(
                            Modifier.heightIn(min = OCSize.touch),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                name,
                                style = OCType.bodySmall,
                                color = if (open) c.text else c.textMuted,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (open) {
                            Spacer(Modifier.height(OCSpace.sm))
                            val content = remember(name) { onRead(name) }
                            if (content == null) {
                                Text(
                                    stringResource(R.string.oc_files_too_large),
                                    style = OCType.bodySmall,
                                    color = c.amber,
                                    modifier = Modifier
                                        .background(c.surfaceHigh, RoundedCornerShape(OCRadius.md))
                                        .padding(OCSpace.lg),
                                )
                            } else {
                                CodeBlock(content, guessLanguage(name))
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(OCSpace.xxl)) }
        }
    }
}

private fun guessLanguage(name: String): String? = when (name.substringAfterLast('.', "").lowercase()) {
    "kt", "kts" -> "kotlin"
    "java" -> "java"
    "js", "ts", "jsx", "tsx" -> "javascript"
    "py" -> "python"
    "json" -> "json"
    "sh" -> "bash"
    "md" -> "markdown"
    else -> null
}
