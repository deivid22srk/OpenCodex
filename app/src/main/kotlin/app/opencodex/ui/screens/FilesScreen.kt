package app.opencodex.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import app.opencodex.R
import app.opencodex.ui.theme.OpenCodexTheme
import app.opencodex.ui.components.CodeBlock
import app.opencodex.ui.components.EmptyState
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.components.SkeletonBar
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OCWindow

/**
 * Leitor read-only do workspace. A leitura é async ([onRead] é `suspend`,
 * roteada para `readFileAsync` — BUG #12), com skeleton durante o load,
 * hierarquia por indentação de profundidade e seleção por ícone + cor.
 */
@Composable
fun FilesScreen(
    files: List<String>,
    onRead: suspend (String) -> String?,
    onBack: () -> Unit,
    initialSelected: String? = null,
) {
    val c = OCColors.current
    var selected by rememberSaveable { mutableStateOf(initialSelected) }
    var loading by remember { mutableStateOf(false) }
    var content by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selected) {
        val target = selected ?: return@LaunchedEffect
        loading = true
        content = null
        content = onRead(target)
        loading = false
    }

    BackHandler { onBack() }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        OcTopBar(
            title = stringResource(R.string.oc_files_title),
            subtitle = stringResource(R.string.oc_files_subtitle),
            onBack = onBack,
        )
        // P3-3: conteúdo centralizado com largura máxima (720 dp).
        Box(
            Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(Modifier.widthIn(max = OCWindow.contentMax).fillMaxSize()) {
                item(key = "files-ws-header") {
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
                    item(key = "files-empty") {
                        EmptyState(
                            title = stringResource(R.string.oc_files_empty_title),
                            message = stringResource(R.string.oc_files_empty_message),
                            accent = c.blue,
                        )
                    }
                } else {
                    items(files, key = { it }) { name ->
                        val open = selected == name
                        Column(Modifier.fillMaxWidth()) {
                            FileRow(name = name, open = open) {
                                if (open) {
                                    selected = null
                                } else {
                                    selected = name
                                    loading = true
                                    content = null
                                }
                            }
                            if (open) {
                                FileContent(
                                    name = name,
                                    loading = loading,
                                    content = content,
                                )
                            }
                        }
                    }
                }
                item(key = "files-bottom") { Spacer(Modifier.height(OCSpace.xxl)) }
            }
        }
    }
}

@Composable
private fun FileRow(name: String, open: Boolean, onToggle: () -> Unit) {
    val c = OCColors.current
    // Hierarquia visual: indentação por profundidade do caminho.
    val depth = name.count { it == '/' }
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (open) c.surface else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onToggle)
            .heightIn(min = OCSize.touch)
            .padding(
                start = OCSpace.xl + (OCSpace.lg * depth),
                end = OCSpace.xl,
                top = OCSpace.xs,
                bottom = OCSpace.xs,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.Description,
            contentDescription = null,
            tint = if (open) c.blue else c.textFaint,
            modifier = Modifier.size(OCSize.iconInline),
        )
        Spacer(Modifier.width(OCSpace.sm))
        Text(
            name.substringAfterLast('/'),
            style = OCType.bodySmall,
            color = if (open) c.text else c.textMuted,
            modifier = Modifier.weight(1f),
        )
        Text(
            name.substringBeforeLast('/').takeIf { it.isNotEmpty() && it != name } ?: "",
            style = OCType.labelSmall,
            color = c.textFaint,
            maxLines = 1,
        )
        if (open) {
            Spacer(Modifier.width(OCSpace.sm))
            // Seleção por ícone + cor (nunca só cor).
            Icon(
                Icons.Default.Check,
                contentDescription = stringResource(R.string.oc_files_selected),
                tint = c.blue,
                modifier = Modifier.size(OCSize.iconInline),
            )
        }
    }
}

@Composable
private fun FileContent(name: String, loading: Boolean, content: String?) {
    val c = OCColors.current
    val depth = name.count { it == '/' }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = OCSpace.xl + (OCSpace.lg * depth), end = OCSpace.xl, bottom = OCSpace.md)
            .background(c.surface, RoundedCornerShape(OCRadius.md))
            .padding(OCSpace.lg),
    ) {
        when {
            loading -> {
                SkeletonBar(width = 280.dp)
                Spacer(Modifier.height(OCSpace.sm))
                SkeletonBar(width = 220.dp, height = 10.dp)
            }
            content == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = c.amber,
                    modifier = Modifier.size(OCSize.iconInline),
                )
                Spacer(Modifier.width(OCSpace.sm))
                Text(
                    stringResource(R.string.oc_files_too_large),
                    style = OCType.bodySmall,
                    color = c.amber,
                )
            }
            else -> CodeBlock(content, guessLanguage(name))
        }
    }
}

// (sem helper de dp: alturas de skeleton são do próprio componente)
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

// ---------------------------------------------------------------- Previews

private const val FILES_PREVIEW_LIGHT_BG = 0xFFF7F6FA
private const val FILES_PREVIEW_DARK_BG = 0xFF0A0910

private val filesPreviewList = listOf(
    "README.md",
    "build.gradle.kts",
    "src/main/kotlin/app/opencodex/MainActivity.kt",
    "src/main/kotlin/app/opencodex/codex/CodexClient.kt",
    "src/main/res/values/strings.xml",
)

private const val filesPreviewContent = """fun main() {
    // Exemplo renderizado no CodeBlock do leitor.
    println("Olá, Codex!")
}"""

@Preview(name = "Files · Light (lista)", showBackground = true, backgroundColor = FILES_PREVIEW_LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun FilesScreenLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        FilesScreen(
            files = filesPreviewList,
            onRead = { _ -> filesPreviewContent },
            onBack = {},
        )
    }
}

@Preview(name = "Files · Dark (arquivo selecionado)", showBackground = true, backgroundColor = FILES_PREVIEW_DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FilesScreenDarkSelectedPreview() {
    OpenCodexTheme(darkTheme = true) {
        // P2-3: estado com arquivo selecionado (leitor aberto sob a row).
        FilesScreen(
            files = filesPreviewList,
            onRead = { _ -> filesPreviewContent },
            onBack = {},
            initialSelected = "src/main/kotlin/app/opencodex/MainActivity.kt",
        )
    }
}
