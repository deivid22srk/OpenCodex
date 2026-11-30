package app.opencodex.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import android.content.res.Configuration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.runtime.InstallProgress
import app.opencodex.runtime.SetupPhase
import app.opencodex.ui.components.BrandMark
import app.opencodex.ui.components.ErrorState
import app.opencodex.ui.components.OfflineBanner
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.components.SecondaryButton
import app.opencodex.ui.components.SmallPill
import app.opencodex.ui.components.rememberIsOnline
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OpenCodexTheme
import kotlinx.coroutines.delay
import java.util.Locale

/** Pesos aproximados de cada fase no tempo total de instalação. */
private val phaseWeights = floatArrayOf(0.42f, 0.05f, 0.20f, 0.06f, 0.20f, 0.07f)

/** Título de cada [SetupPhase] resolvido por recursos (pt-BR/en). */
@Composable
private fun setupPhaseTitle(phase: SetupPhase): String = stringResource(
    when (phase) {
        SetupPhase.ROOTFS -> R.string.oc_setup_phase_rootfs_title
        SetupPhase.VERIFY -> R.string.oc_setup_phase_verify_title
        SetupPhase.EXTRACT -> R.string.oc_setup_phase_extract_title
        SetupPhase.PROOT -> R.string.oc_setup_phase_proot_title
        SetupPhase.CODEX -> R.string.oc_setup_phase_codex_title
        SetupPhase.CONFIG -> R.string.oc_setup_phase_config_title
    },
)

/** Detalhe de cada [SetupPhase] resolvido por recursos (pt-BR/en). */
@Composable
private fun setupPhaseDetail(phase: SetupPhase): String = stringResource(
    when (phase) {
        SetupPhase.ROOTFS -> R.string.oc_setup_phase_rootfs_detail
        SetupPhase.VERIFY -> R.string.oc_setup_phase_verify_detail
        SetupPhase.EXTRACT -> R.string.oc_setup_phase_extract_detail
        SetupPhase.PROOT -> R.string.oc_setup_phase_proot_detail
        SetupPhase.CODEX -> R.string.oc_setup_phase_codex_detail
        SetupPhase.CONFIG -> R.string.oc_setup_phase_config_detail
    },
)

@Composable
fun SetupScreen(
    progress: InstallProgress?,
    error: String?,
    busy: Boolean,
    onRetry: () -> Unit,
    onImportCodex: (android.net.Uri) -> Unit,
) {
    val c = OCColors.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onImportCodex(uri)
    }
    val isOnline = rememberIsOnline()
    val phases = SetupPhase.entries
    val current = progress?.phase
    val fraction = progress?.fraction?.coerceIn(0f, 1f) ?: 0f

    // Cronômetro zera a cada nova tentativa (BUG #1): o efeito é re-criado por
    // transição de `busy`, e o elapsed volta a 0 no início.
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(busy) {
        elapsedSeconds = 0
        while (busy) {
            delay(1_000)
            elapsedSeconds++
        }
    }

    val phaseIndex = current?.ordinal ?: 0
    val overall = if (progress == null) 0f else {
        (phaseWeights.take(phaseIndex).sum() + phaseWeights[phaseIndex] * fraction).coerceIn(0f, 1f)
    }
    val eta = estimateRemaining(overall, elapsedSeconds)
    val speed = downloadSpeed(progress, elapsedSeconds)

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = OCSpace.xxl),
    ) {
        Spacer(Modifier.height(OCSpace.xxxl))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(size = 44.dp)
            Spacer(Modifier.width(OCSpace.md))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.oc_setup_title),
                    style = OCType.headlineMedium,
                    color = c.text,
                )
                Text(
                    stringResource(R.string.oc_setup_subtitle),
                    style = OCType.bodySmall,
                    color = c.textMuted,
                )
            }
        }
        Spacer(Modifier.height(OCSpace.xxl))

        if (busy && !isOnline) {
            OfflineBanner(visible = true)
            Spacer(Modifier.height(OCSpace.lg))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${(overall * 100).toInt()}%",
                style = OCType.headlineMedium,
                color = c.text,
            )
            Spacer(Modifier.weight(1f))
            SmallPill(stringResource(R.string.oc_setup_resumable), c.green)
        }
        Spacer(Modifier.height(OCSpace.sm))
        LinearProgressIndicator(
            progress = { overall },
            modifier = Modifier
                .fillMaxWidth()
                .height(OCSize.progress)
                .clip(RoundedCornerShape(OCRadius.pill)),
            color = c.accent,
            trackColor = c.surfaceHigh,
        )
        Spacer(Modifier.height(OCSpace.sm))
        Text(
            listOfNotNull(
                progress?.detail?.ifBlank { current?.let { setupPhaseTitle(it) } },
                speed?.let { stringResource(R.string.oc_setup_speed, it) },
                eta?.let { stringResource(R.string.oc_setup_eta_remaining, formatEta(it)) },
            ).joinToString(" · "),
            style = OCType.labelSmall,
            color = c.textMuted,
            modifier = Modifier.animateContentSize(),
        )
        Spacer(Modifier.height(OCSpace.xxl))

        phases.forEachIndexed { index, phase ->
            val done = current != null && phase.ordinal < current.ordinal
            val active = current == phase
            val failed = error != null && active
            val stepState = when {
                done -> stringResource(R.string.oc_setup_step_done)
                else -> stringResource(R.string.oc_setup_step_state, index + 1, phases.size)
            }
            SetupStepRow(
                index = index,
                phase = phase,
                done = done,
                active = active,
                failed = failed,
                stepState = stepState,
                fraction = fraction,
            )
        }

        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(OCSpace.xl))
        val currentError = error
        if (currentError != null) {
            ErrorState(
                title = stringResource(R.string.oc_state_error_title),
                detail = currentError,
                onRetry = onRetry,
            )
            Spacer(Modifier.height(OCSpace.md))
            SecondaryButton(
                text = stringResource(R.string.oc_setup_import_codex),
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                onClick = { picker.launch("application/gzip") },
            )
        } else {
            Text(
                stringResource(R.string.oc_setup_warning),
                style = OCType.labelSmall,
                color = c.textFaint,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(OCSpace.xl))
    }
}

/** Um passo do wizard, com trilho vertical conectando os passos. */
@Composable
private fun SetupStepRow(
    index: Int,
    phase: SetupPhase,
    done: Boolean,
    active: Boolean,
    failed: Boolean,
    stepState: String,
    fraction: Float,
) {
    val c = OCColors.current
    val dotBg = when {
        failed -> c.dangerTint
        done -> c.green
        active -> c.accentTint
        else -> c.surfaceHigh
    }
    val dotBorder = when {
        failed -> c.red
        active -> c.accent
        else -> null
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = OCSize.touch)
            .semantics { stateDescription = stepState }
            .padding(vertical = OCSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(OCSize.chipHeight)
                    .clip(CircleShape)
                    .background(dotBg)
                    .then(
                        if (dotBorder != null) Modifier.border(2.dp, dotBorder, CircleShape) else Modifier,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (done) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = stringResource(R.string.oc_setup_step_done),
                        tint = c.onAccent,
                        modifier = Modifier.size(OCSize.iconInline),
                    )
                } else {
                    Text(
                        "${index + 1}",
                        style = OCType.labelSmall,
                        color = when {
                            failed -> c.red
                            active -> c.accent
                            else -> c.textFaint
                        },
                    )
                }
            }
        }
        Spacer(Modifier.width(OCSpace.md))
        Column(Modifier.weight(1f)) {
            Text(
                setupPhaseTitle(phase),
                style = OCType.titleSmall,
                color = if (done || active) c.text else c.textFaint,
            )
            Text(setupPhaseDetail(phase), style = OCType.labelSmall, color = c.textFaint)
        }
        if (active && !failed) {
            Text(
                "${(fraction * 100).toInt()}%",
                style = OCType.labelMedium,
                color = c.accent,
            )
        }
    }
}

/** Segundos restantes estimados (ou null antes de haver base de cálculo). */
private fun estimateRemaining(overall: Float, elapsedSeconds: Long): Long? {
    if (overall < 0.04f || elapsedSeconds < 3) return null
    return ((elapsedSeconds / overall) - elapsedSeconds).toLong().coerceAtLeast(0)
}

@Composable
private fun formatEta(seconds: Long): String = if (seconds < 60) {
    stringResource(R.string.oc_setup_eta_seconds, seconds)
} else {
    stringResource(R.string.oc_setup_eta_minutes, seconds / 60, seconds % 60)
}

/** Extrai "X / Y MB" do detalhe do download e retorna a velocidade formatada (número por locale). */
private fun downloadSpeed(progress: InstallProgress?, elapsedSeconds: Long): String? {
    if (elapsedSeconds < 2 || progress == null) return null
    if (progress.phase != SetupPhase.ROOTFS && progress.phase != SetupPhase.CODEX) return null
    val read = Regex("""^(\d+)\s*/\s*\d+\s*MB""").find(progress.detail)?.groupValues?.getOrNull(1)
        ?.toLongOrNull() ?: return null
    val perSecond = read.toFloat() / elapsedSeconds
    return if (perSecond >= 0.1f) String.format(Locale.getDefault(), "%.1f", perSecond) else null
}

// ---------------------------------------------------------------- Previews

private const val SETUP_PREVIEW_LIGHT_BG = 0xFFF7F6FA
private const val SETUP_PREVIEW_DARK_BG = 0xFF0A0910

@Preview(name = "Setup · Light (42%)", showBackground = true, backgroundColor = SETUP_PREVIEW_LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun SetupScreenLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        SetupScreen(
            progress = InstallProgress(phase = SetupPhase.ROOTFS, fraction = 0.42f, detail = "123 / 456 MB"),
            error = null,
            busy = true,
            onRetry = {},
            onImportCodex = {},
        )
    }
}

@Preview(name = "Setup · Dark (erro)", showBackground = true, backgroundColor = SETUP_PREVIEW_DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SetupScreenDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        SetupScreen(
            progress = InstallProgress(phase = SetupPhase.EXTRACT, fraction = 0.1f),
            error = "Falha ao extrair o rootfs (sha-256 divergente)",
            busy = false,
            onRetry = {},
            onImportCodex = {},
        )
    }
}
