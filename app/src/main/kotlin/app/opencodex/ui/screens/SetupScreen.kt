package app.opencodex.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.opencodex.runtime.InstallProgress
import app.opencodex.runtime.SetupPhase
import app.opencodex.ui.components.BlobAvatar
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.theme.OC

@Composable
fun SetupScreen(
    progress: InstallProgress?,
    error: String?,
    busy: Boolean,
    onRetry: () -> Unit,
    onImportCodex: (android.net.Uri) -> Unit,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onImportCodex(uri)
    }
    val phases = SetupPhase.entries
    val current = progress?.phase
    val fraction = progress?.fraction ?: 0f

    Column(
        Modifier
            .fillMaxSize()
            .background(OC.Bg)
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(72.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BlobAvatar(OC.Purple, size = 46.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Preparing your environment", style = app.opencodex.ui.theme.Typography.headlineMedium, color = OC.Text)
                Text("Debian + Codex, instalados sob demanda", style = app.opencodex.ui.theme.Typography.bodySmall, color = OC.TextMuted)
            }
        }
        Spacer(Modifier.height(28.dp))

        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
            color = OC.Purple,
            trackColor = OC.SurfaceHigh,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            progress?.detail ?: "Aguardando início…",
            style = app.opencodex.ui.theme.Typography.labelSmall,
            color = OC.TextMuted,
        )

        Spacer(Modifier.height(28.dp))
        phases.forEachIndexed { index, phase ->
            val done = current != null && phase.ordinal < current.ordinal
            val active = current == phase
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (done) OC.Green else if (active) OC.Purple else OC.SurfaceHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) {
                        Icon(Icons.Default.Check, null, tint = OC.Bg, modifier = Modifier.size(16.dp))
                    } else {
                        Text("${index + 1}", style = app.opencodex.ui.theme.Typography.labelSmall, color = if (active) OC.Bg else OC.TextFaint)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(phase.title, style = app.opencodex.ui.theme.Typography.titleSmall, color = if (done || active) OC.Text else OC.TextFaint)
                    Text(phase.detail, style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.TextFaint)
                }
            }
        }

        Spacer(Modifier.weight(1f))
        if (error != null) {
            Text(error, style = app.opencodex.ui.theme.Typography.bodySmall, color = OC.Red)
            Spacer(Modifier.height(12.dp))
            PrimaryButton("Tentar novamente", Modifier.fillMaxWidth(), OC.Pink, enabled = !busy) { onRetry() }
            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                "Importar codex musl.tar.gz do dispositivo",
                Modifier.fillMaxWidth(),
                OC.SurfaceHigh,
                OC.Text,
                enabled = !busy,
            ) { picker.launch("application/gzip") }
        } else {
            Text(
                "Não desinstale o app durante a instalação. O download é retomável.",
                style = app.opencodex.ui.theme.Typography.labelSmall,
                color = OC.TextFaint,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
