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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.opencodex.R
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
        AgentTopBar(
            stringResource(R.string.oc_changes_title),
            pluralStringResource(R.plurals.oc_changes_file_count, diffs.size, diffs.size),
            c.green,
            onBack,
        )
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            if (diffs.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.oc_changes_empty_title),
                        message = stringResource(R.string.oc_changes_empty_message),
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
