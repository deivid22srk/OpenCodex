package app.opencodex.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCMotion
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.rememberReducedMotion

/** Destinos de primeiro nível (barra inferior). */
enum class MainTab(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    CHATS(R.string.oc_tab_chats, Icons.Default.ChatBubbleOutline),
    FILES(R.string.oc_tab_files, Icons.Default.FolderOpen),
    CHANGES(R.string.oc_tab_changes, Icons.Default.Difference),
    SETTINGS(R.string.oc_tab_settings, Icons.Default.Settings),
}

/**
 * Marca do app desenhada em vetor: squircle com gradiente violeta→índigo,
 * um prompt `>_` em branco e o ponto rosa do agente. Sem PNG no APK e com
 * a mesma geometria do ícone adaptativo (ver `res/drawable`).
 */
@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    val c = OCColors.current
    val gradient = Brush.linearGradient(
        colors = listOf(c.purple, c.indigo, c.pink),
        start = Offset.Zero,
        end = Offset.Infinite,
    )
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        drawRoundRect(
            brush = gradient,
            topLeft = Offset(0f, 0f),
            size = Size(s, s),
            cornerRadius = CornerRadius(s * 0.30f, s * 0.30f),
        )
        // Prompt ">" em branco.
        val stroke = s * 0.075f
        drawLine(
            color = Color.White,
            start = Offset(s * 0.28f, s * 0.36f),
            end = Offset(s * 0.44f, s * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.White,
            start = Offset(s * 0.44f, s * 0.50f),
            end = Offset(s * 0.28f, s * 0.64f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // Underscore.
        drawLine(
            color = Color.White.copy(alpha = 0.92f),
            start = Offset(s * 0.52f, s * 0.64f),
            end = Offset(s * 0.72f, s * 0.64f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // Ponto do agente.
        drawCircle(
            color = Color.White,
            radius = s * 0.045f,
            center = Offset(s * 0.76f, s * 0.28f),
        )
    }
}

/**
 * Barra superior única do app: `statusBarsPadding`, altura mínima de 64 dp,
 * título + subtítulo com hierarquia clara e um slot de ações de 48 dp.
 * `navigationIcon` é usado apenas em telas empilhadas (voltar).
 */
@Composable
fun OcTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = OCColors.current
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = 64.dp)
            .padding(start = if (navigationIcon != null) OCSpace.xs else OCSpace.lg, end = OCSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (navigationIcon != null) {
            navigationIcon()
            Spacer(Modifier.width(OCSpace.xs))
        } else if (leading != null) {
            leading()
            Spacer(Modifier.width(OCSpace.md))
        }
        Column(
            Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {
                    heading()
                },
        ) {
            Text(
                title,
                style = OCType.titleLarge,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = OCType.labelSmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OCSpace.xxs),
            content = actions,
        )
    }
}

/** Botão de voltar padrão (48 dp, descrição localizada). */
@Composable
fun OcBackButton(onClick: () -> Unit) {
    val c = OCColors.current
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(OCSize.iconButton),
    ) {
        Icon(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.oc_cd_back),
            tint = c.text,
        )
    }
}

/**
 * Barra inferior de navegação (4 destinos). Indicador em pílula com o acento
 * do tema; rótulos sempre visíveis para não depender só de ícone. O item ativo
 * também muda o peso do rótulo (não apenas a cor).
 */
@Composable
fun OcBottomBar(
    current: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OCColors.current
    NavigationBar(
        modifier = modifier.fillMaxWidth(),
        containerColor = c.surface,
        tonalElevation = 0.dp,
    ) {
        MainTab.entries.forEach { tab ->
            val selected = tab == current
            val label = stringResource(tab.labelRes)
            NavigationBarItem(
                selected = selected,
                onClick = { if (!selected) onSelect(tab) },
                icon = {
                    Icon(
                        tab.icon,
                        contentDescription = null,
                        modifier = Modifier.size(OCSize.icon),
                    )
                },
                label = {
                    Text(
                        label,
                        style = if (selected) OCType.labelMedium else OCType.labelSmall,
                        maxLines = 1,
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = c.purple,
                    selectedTextColor = c.purple,
                    indicatorColor = c.purple.copy(alpha = if (c.isDark) 0.18f else 0.14f),
                    unselectedIconColor = c.textFaint,
                    unselectedTextColor = c.textFaint,
                ),
            )
        }
    }
}

/**
 * Cartão de seção com cabeçalho opcional. Usa `surface` + borda de 1 dp
 * (`stroke`) em vez de sombra: profundidade por cor, consistente nos dois temas.
 */
@Composable
fun OcSectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = OCColors.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OCRadius.xl))
            .background(c.surface)
            .padding(OCSpace.lg),
    ) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = OCType.titleMedium, color = c.text)
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(OCSpace.xxs))
                        Text(subtitle, style = OCType.labelSmall, color = c.textMuted)
                    }
                }
                trailing?.invoke()
            }
            Spacer(Modifier.height(OCSpace.md))
        }
        content()
    }
}

/** Linha de ajuste: ícone, título, valor e chevron; alvo de toque ≥ 56 dp. */
@Composable
fun OcSettingRow(
    title: String,
    value: String? = null,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = OCColors.current
    val base = modifier
        .fillMaxWidth()
        .heightIn(min = OCSize.row + 4.dp)
        .clip(RoundedCornerShape(OCRadius.md))
        .then(
            if (onClick != null && enabled) {
                Modifier.clickable(role = Role.Button, onClick = onClick)
            } else {
                Modifier
            },
        )
        .padding(horizontal = OCSpace.sm, vertical = OCSpace.sm)
    Row(base, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(OCRadius.sm))
                    .background(c.surfaceHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (enabled) c.textMuted else c.textFaint,
                    modifier = Modifier.size(OCSize.iconInline),
                )
            }
            Spacer(Modifier.width(OCSpace.md))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = OCType.titleSmall,
                color = if (enabled) c.text else c.textFaint,
            )
            if (!value.isNullOrBlank()) {
                Spacer(Modifier.height(OCSpace.xxs))
                Text(
                    value,
                    style = OCType.labelSmall,
                    color = if (enabled) c.textMuted else c.textFaint,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(OCSpace.sm))
            trailing()
        }
    }
}

/** Divisor sutil entre linhas de um mesmo cartão. */
@Composable
fun OcRowDivider(modifier: Modifier = Modifier) {
    val c = OCColors.current
    HorizontalDivider(
        modifier = modifier.padding(start = 52.dp),
        thickness = OCSize.divider,
        color = c.stroke.copy(alpha = 0.7f),
    )
}

/** Opção de um controle segmentado. */
data class OcSegment(
    val label: String,
    val icon: ImageVector? = null,
)

/**
 * Controle segmentado acessível (radiogroup): cada opção tem 48 dp de altura,
 * estado selecionado por cor + preenchimento, e TalkBack anuncia a seleção.
 */
@Composable
fun OcSegmented(
    options: List<OcSegment>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
) {
    val c = OCColors.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceHigh)
            .padding(OCSpace.xxs),
        horizontalArrangement = Arrangement.spacedBy(OCSpace.xxs),
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            val container by animateColorAsState(
                targetValue = if (selected) c.purple.copy(alpha = if (c.isDark) 0.22f else 0.16f) else Color.Transparent,
                animationSpec = tween(OCMotion.short),
                label = "segment-bg",
            )
            val content by animateColorAsState(
                targetValue = if (selected) c.purple else c.textMuted,
                animationSpec = tween(OCMotion.short),
                label = "segment-fg",
            )
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = OCSize.touch)
                    .clip(RoundedCornerShape(OCRadius.sm))
                    .background(container)
                    .clickable(role = Role.RadioButton) { onSelect(index) }
                    .padding(horizontal = OCSpace.sm, vertical = OCSpace.sm)
                    .semantics {
                        if (selected) contentDescription = option.label
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (option.icon != null) {
                    Icon(
                        option.icon,
                        contentDescription = null,
                        tint = content,
                        modifier = Modifier.size(OCSize.iconInline),
                    )
                    Spacer(Modifier.width(OCSpace.xs))
                }
                Text(
                    option.label,
                    style = if (selected) OCType.labelMedium else OCType.labelSmall,
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Barra de progresso indeterminada fina, usada no topo de listas durante
 * atualizações em segundo plano (não bloqueia a interação). Respeita
 * "reduzir movimento" trocando a animação por um traço estático.
 */
@Composable
fun OcInlineProgress(modifier: Modifier = Modifier) {
    val c = OCColors.current
    val reduced = rememberReducedMotion()
    if (reduced) {
        Box(
            modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(c.purple.copy(alpha = 0.6f)),
        )
    } else {
        androidx.compose.material3.LinearProgressIndicator(
            modifier = modifier
                .fillMaxWidth()
                .height(2.dp),
            color = c.purple,
            trackColor = c.purple.copy(alpha = 0.12f),
        )
    }
}

/** Ponto de status (online/offline) com rótulo textual — nunca só cor. */
@Composable
fun OcStatusDot(
    color: Color,
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(OCSpace.xs))
        Text(label, style = OCType.labelSmall, color = OCColors.current.textMuted)
    }
}
