package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.ui.components.CodeBlock
import app.opencodex.ui.components.EmptyState
import app.opencodex.ui.components.OcBackButton
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/**
 * Leitor do workspace (`/root/workspace`). Busca local, ícone por tipo de
 * arquivo, leitura fora da main thread e pré-visualização em sheet com
 * realce de sintaxe. Estados: vazio, busca sem resultado, carregando e erro.
 */
@Composable
fun FilesScreen(
    files: List<String>,
    onRead: suspend (String) -> String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit = {},
    loading: Boolean = false,
) {
    val c = OCColors.current
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val visible = remember(files, query) {
        if (query.isBlank()) files
        else files.filter { it.contains(query, ignoreCase = true) }
    }

    Column(Modifier.fillMaxSize().background(c.bg)) {
        OcTopBar(
            title = stringResource(R.string.oc_files_title),
            subtitle = stringResource(R.string.oc_files_count, files.size),
            navigationIcon = { OcBackButton(onClick = onBack) },
            actions = {
                IconButton(onClick = onRefresh, modifier = Modifier.size(OCSize.touch)) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.oc_action_refresh),
                        tint = c.textMuted,
                    )
                }
            },
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text(stringResource(R.string.oc_files_search), style = OCType.bodyMedium) },
            leadingIcon = {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = c.textMuted,
                    modifier = Modifier.size(OCSize.iconInline),
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs),
            shape = RoundedCornerShape(OCRadius.md),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = c.purple,
                unfocusedBorderColor = c.stroke,
                focusedTextColor = c.text,
                unfocusedTextColor = c.text,
                focusedContainerColor = c.surface,
                unfocusedContainerColor = c.surface,
                cursorColor = c.purple,
            ),
        )

        if (loading && files.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = c.purple)
            }
            return@Column
        }

        if (visible.isEmpty()) {
            Box(Modifier.weight(1f)) {
                if (query.isBlank()) {
                    EmptyState(
                        title = stringResource(R.string.oc_files_empty_title),
                        message = stringResource(R.string.oc_files_empty_message),
                        accent = c.blue,
                        icon = Icons.Default.FolderOpen,
                    )
                } else {
                    EmptyState(
                        title = stringResource(R.string.oc_files_search_empty_title),
                        message = stringResource(R.string.oc_files_search_empty_message),
                        accent = c.textMuted,
                        icon = Icons.Default.SearchOff,
                    )
                }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = OCSpace.lg,
                    end = OCSpace.lg,
                    top = OCSpace.sm,
                    bottom = OCSpace.xxl,
                ),
            ) {
                items(visible, key = { it }, contentType = { fileContentType(it) }) { path ->
                    FileRow(path = path, onClick = { selected = path })
                }
            }
        }
    }

    selected?.let { path ->
        FilePreviewSheet(
            path = path,
            onRead = onRead,
            onDismiss = { selected = null },
        )
    }
}

@Composable
private fun FileRow(path: String, onClick: () -> Unit) {
    val c = OCColors.current
    val name = path.substringAfterLast('/')
    val folder = path.substringBeforeLast('/', "").takeIf { it.isNotEmpty() }
    val code = isCode(path)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = OCSize.row)
            .clip(RoundedCornerShape(OCRadius.md))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = OCSpace.sm, vertical = OCSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(OCRadius.sm))
                .background((if (code) c.purple else c.blue).copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (code) Icons.Default.Code else Icons.Default.Description,
                contentDescription = null,
                tint = if (code) c.purple else c.blue,
                modifier = Modifier.size(OCSize.iconInline),
            )
        }
        Spacer(Modifier.width(OCSpace.md))
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = OCType.titleSmall,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (folder != null) {
                Text(
                    folder,
                    style = OCType.labelSmall,
                    color = c.textFaint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilePreviewSheet(
    path: String,
    onRead: suspend (String) -> String?,
    onDismiss: () -> Unit,
) {
    val c = OCColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var content by remember(path) { mutableStateOf<String?>(null) }
    var loading by remember(path) { mutableStateOf(true) }

    LaunchedEffect(path) {
        loading = true
        content = onRead(path)
        loading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.bg,
        contentColor = c.text,
        shape = OCRadius.sheet,
    ) {
        Column(
            Modifier
                .fillMaxHeight(0.92f)
                .padding(horizontal = OCSpace.lg),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        path.substringAfterLast('/'),
                        style = OCType.titleMedium,
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        path,
                        style = OCType.labelSmall,
                        color = c.textFaint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(OCSize.touch)) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.oc_action_close),
                        tint = c.textMuted,
                    )
                }
            }
            Spacer(Modifier.height(OCSpace.sm))
            when {
                loading -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = c.purple, modifier = Modifier.size(28.dp))
                }
                content == null -> Text(
                    stringResource(R.string.oc_files_too_large),
                    style = OCType.bodySmall,
                    color = c.amber,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(OCRadius.md))
                        .background(c.surfaceHigh)
                        .padding(OCSpace.lg),
                )
                else -> CodeBlock(
                    code = content.orEmpty(),
                    language = guessLanguage(path),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(OCSpace.lg))
        }
    }
}

private fun isCode(path: String): Boolean = path.substringAfterLast('.', "").lowercase() in setOf(
    "kt", "kts", "java", "js", "ts", "jsx", "tsx", "py", "rs", "go", "c", "h", "cpp", "cs",
    "sh", "bash", "json", "yaml", "yml", "toml", "xml", "html", "css", "sql", "gradle",
)

private fun fileContentType(path: String): String = if (isCode(path)) "code" else "text"

internal fun guessLanguage(name: String): String? = when (name.substringAfterLast('.', "").lowercase()) {
    "kt", "kts" -> "kotlin"
    "java" -> "java"
    "js", "ts", "jsx", "tsx" -> "javascript"
    "py" -> "python"
    "rs" -> "rust"
    "go" -> "go"
    "json" -> "json"
    "sh", "bash" -> "bash"
    "md" -> "markdown"
    "yml", "yaml" -> "yaml"
    "xml" -> "xml"
    "html" -> "html"
    "css" -> "css"
    "sql" -> "sql"
    else -> null
}
