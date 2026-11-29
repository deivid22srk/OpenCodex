package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.opencodex.data.DiffInfo
import app.opencodex.ui.components.AgentTopBar
import app.opencodex.ui.components.DiffCard
import app.opencodex.ui.theme.OC

@Composable
fun ChangesScreen(diffs: List<DiffInfo>, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(OC.Bg)) {
        AgentTopBar("Changes", "${diffs.size} arquivo(s)", OC.Green, onBack)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            if (diffs.isEmpty()) {
                item {
                    Text(
                        "Nenhuma alteração de arquivo nesta conversa ainda.",
                        modifier = Modifier.padding(20.dp),
                        style = app.opencodex.ui.theme.Typography.bodySmall,
                        color = OC.TextMuted,
                    )
                }
            } else {
                items(diffs, key = { it.path + it.patch.hashCode() }) { DiffCard(it) }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
