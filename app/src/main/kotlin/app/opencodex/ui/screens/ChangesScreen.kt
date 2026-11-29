package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.opencodex.data.Seed
import app.opencodex.ui.components.AgentTopBar
import app.opencodex.ui.components.DiffCard
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.theme.OC

@Composable
fun ChangesScreen(onBack: () -> Unit, onApproveAll: () -> Unit) {
    Column(Modifier.fillMaxSize().background(OC.Bg)) {
        AgentTopBar("Changes", "1 file · 2 edits", OC.Green, onBack)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Review changes", style = app.opencodex.ui.theme.Typography.headlineMedium, color = OC.Text)
                }
            }
            items(listOf(Seed.sampleDiff), key = { it.path }) { diff ->
                DiffCard(diff)
            }
        }
        PrimaryButton(
            text = "Aprovar mudanças",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            color = OC.Green,
            onClick = onApproveAll,
        )
        Spacer(Modifier.height(20.dp))
    }
}
