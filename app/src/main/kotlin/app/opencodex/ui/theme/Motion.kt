package app.opencodex.ui.theme

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * true quando o usuário desativou as animações do sistema
 * (`Settings.Global.ANIMATOR_DURATION_SCALE == 0f`). Nesse caso as animações
 * infinitas (mascote, dots, cursor, pulse, skeleton) devem parar e as
 * transições devem virar trocas instantâneas.
 *
 * O valor é lido uma única vez por composição estável (sem `animatedValue`),
 * pois mudar a escala de animador em runtime não precisa invalidar a UI.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}
