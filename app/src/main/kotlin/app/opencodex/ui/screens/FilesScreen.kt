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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import app.opencodex.ui.components.AgentTopBar
import app.opencodex.ui.theme.OC

@Composable
fun FilesScreen(files: List<String>, onRead: (String) -> String?, onBack: () -> Unit) {
    var selected by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(OC.Bg)) {
        AgentTopBar("Files", "/root/workspace", OC.Blue, onBack)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Folder, null, tint = OC.Blue)
                    Spacer(Modifier.width(10.dp))
                    Text("workspace", style = app.opencodex.ui.theme.Typography.titleSmall, color = OC.Text)
                }
            }
            if (files.isEmpty()) {
                item {
                    Text(
                        "Pasta vazia. Crie um projeto ou use um comando do Codex para gerar arquivos.",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        style = app.opencodex.ui.theme.Typography.bodySmall,
                        color = OC.TextMuted,
                    )
                }
            } else {
                items(files, key = { it }) { name ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { selected = if (selected == name) null else name }
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            name,
                            fontFamily = FontFamily.Monospace,
                            style = app.opencodex.ui.theme.Typography.bodySmall,
                            color = OC.Text,
                        )
                    }
                    if (selected == name) {
                        Text(
                            onRead(name) ?: "Arquivo muito grande ou binário.",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .background(OC.Surface, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                .padding(14.dp),
                            fontFamily = FontFamily.Monospace,
                            style = app.opencodex.ui.theme.Typography.labelSmall.copy(color = OC.TextMuted),
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}
