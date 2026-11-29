package app.opencodex.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.opencodex.R
import app.opencodex.data.DiffInfo
import app.opencodex.ui.components.DiffCard
import app.opencodex.ui.components.EmptyState
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCSpace

/**
 * Diffs gerados pelo agente: recebidos como estado observável do VM
 * (`vm.diffs` StateFlow — nunca `vm.diffs()` na composição). Cards de diff
 * retokenizados em [DiffCard]; voltar retorna à Home.
 */
@Composable
fun ChangesScreen(diffs: List<DiffInfo>, onBack: () -> Unit) {
    val c = OCColors.current
    BackHandler { onBack() }
    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OcTopBar(
            title = stringResource(R.string.oc_changes_title),
            subtitle = pluralStringResource(R.plurals.oc_changes_file_count, diffs.size, diffs.size),
            onBack = onBack,
        )
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            if (diffs.isEmpty()) {
                item(key = "changes-empty") {
                    EmptyState(
                        title = stringResource(R.string.oc_changes_empty_title),
                        message = stringResource(R.string.oc_changes_empty_message),
                        accent = c.green,
                    )
                }
            } else {
                items(diffs, key = { it.path + it.patch.hashCode() }) { DiffCard(it) }
            }
            item(key = "changes-bottom") { Spacer(Modifier.height(OCSpace.xxl)) }
        }
    }
}
