package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import app.opencodex.R
import app.opencodex.ui.components.OcCard
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OCWindow

/**
 * Hub de integrações: um lugar só para GitHub, Customize (skills/plugins) e o
 * ambiente virtual. Substitui a fileira de botões no header da Home, que
 * estourava a largura em telas estreitas.
 */
@Composable
fun IntegrationsScreen(
    githubAccount: String?,
    onOpenGitHub: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenSandbox: () -> Unit,
    onBack: () -> Unit,
) {
    val c = OCColors.current
    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OcTopBar(
            title = stringResource(R.string.oc_integrations_title),
            subtitle = stringResource(R.string.oc_integrations_subtitle),
            onBack = onBack,
        )
        androidx.compose.foundation.layout.Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = OCWindow.contentMax)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(OCSpace.xl),
                verticalArrangement = Arrangement.spacedBy(OCSpace.sm),
            ) {
                IntegrationCard(
                    icon = Icons.Default.Tune,
                    title = stringResource(R.string.oc_github_title),
                    description = githubAccount?.let { stringResource(R.string.oc_github_connected_as, it) }
                        ?: stringResource(R.string.oc_integrations_github_desc),
                    onClick = onOpenGitHub,
                )
                IntegrationCard(
                    icon = Icons.Default.Extension,
                    title = stringResource(R.string.oc_cz_title),
                    description = stringResource(R.string.oc_integrations_customize_desc),
                    onClick = onOpenCustomize,
                )
                IntegrationCard(
                    icon = Icons.Default.Android,
                    title = stringResource(R.string.oc_venv_title),
                    description = stringResource(R.string.oc_integrations_sandbox_desc),
                    onClick = onOpenSandbox,
                )
            }
        }
    }
}

@Composable
private fun IntegrationCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    val c = OCColors.current
    OcCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(OCSize.icon))
            Spacer(Modifier.size(OCSpace.md))
            Column(Modifier.weight(1f)) {
                Text(title, style = OCType.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(OCSpace.xxs))
                Text(description, style = OCType.caption, color = c.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}