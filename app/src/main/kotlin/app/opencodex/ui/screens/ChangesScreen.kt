package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.opencodex.data.DiffInfo
import app.opencodex.ui.components.AgentTopBar
import app.opencodex.ui.components.DiffCard
import app.opencodex.ui.components.EmptyState
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCSpace

@Composable
fun ChangesScreen(diffs: List<DiffInfo>, onBack: () -> Unit) {
    val c = OCColors.current
    Column(Modifier.fillMaxSize().background(c.bg)) {
        AgentTopBar("Alterações", "${diffs.size} arquivo(s)", c.green, onBack)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            if (diffs.isEmpty()) {
                item {
                    EmptyState(
                        title = "Nenhuma alteração",
                        message = "Os arquivos modificados pelo Codex aparecem aqui com diff unificado ou lado a lado.",
                        accent = c.green,
                    )
                }
            } else {
                items(diffs, key = { it.path + it.patch.hashCode() }) { DiffCard(it) }
            }
            item { Spacer(Modifier.height(OCSpace.xxl)) }
        }
    }
}
