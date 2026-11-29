package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.opencodex.ui.components.BrandHeader
import app.opencodex.ui.components.DesertBackdrop
import app.opencodex.ui.components.Mascot
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCWindow
import app.opencodex.ui.theme.OCType

@Composable
fun WelcomeScreen(onGetStarted: () -> Unit) {
    val c = OCColors.current
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(c.bg),
    ) {
        val wide = maxWidth >= OCWindow.expandedMin
        val short = maxHeight < 520.dp
        if (wide) {
            Row(Modifier.fillMaxSize().padding(horizontal = OCSpace.xxxl, vertical = OCSpace.xl)) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    BrandHeader(
                        first = "Your agents,",
                        accent = "anywhere.",
                        accentColor = c.purple,
                        subtitle = "Every chat from your computer.",
                    )
                    Spacer(Modifier.height(OCSpace.xxxl))
                    PrimaryButton(
                        text = "Começar",
                        modifier = Modifier.width(260.dp),
                        color = c.purple,
                        onClick = onGetStarted,
                    )
                    Spacer(Modifier.height(OCSpace.md))
                    Text(
                        "Codex no seu bolso. Sem terminal.",
                        style = OCType.labelSmall,
                        color = c.textFaint,
                    )
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    DesertBackdrop(Modifier.align(Alignment.BottomCenter))
                    Mascot(
                        color = c.pink,
                        modifier = Modifier.align(Alignment.TopCenter).offset(y = (-8).dp),
                        size = 92.dp,
                    )
                    PhonePreview(Modifier.align(Alignment.Center).offset(y = 32.dp))
                }
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = OCSpace.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(if (short) OCSpace.xl else OCSpace.hero))
                BrandHeader(
                    first = "Your agents,",
                    accent = "anywhere.",
                    accentColor = c.purple,
                    subtitle = "Every chat from your computer.",
                )
                Spacer(Modifier.height(if (short) OCSpace.md else OCSpace.xl))

                Box(Modifier.fillMaxWidth().weight(1f)) {
                    DesertBackdrop(Modifier.align(Alignment.BottomCenter))
                    Mascot(
                        color = c.pink,
                        modifier = Modifier.align(Alignment.TopCenter).offset(y = (-8).dp),
                        size = if (short) 70.dp else 92.dp,
                    )
                    PhonePreview(Modifier.align(Alignment.Center).offset(y = 32.dp))
                }

                PrimaryButton(
                    text = "Começar",
                    modifier = Modifier.fillMaxWidth(),
                    color = c.purple,
                    onClick = onGetStarted,
                )
                Spacer(Modifier.height(OCSpace.lg))
                Text(
                    "Codex no seu bolso. Sem terminal.",
                    style = OCType.labelSmall,
                    color = c.textFaint,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(OCSpace.md))
            }
        }
    }
}

@Composable
private fun PhonePreview(modifier: Modifier = Modifier) {
    val c = OCColors.current
    Column(
        modifier
            .width(232.dp)
            .height(330.dp)
            .background(c.bgSoft, RoundedCornerShape(28.dp))
            .padding(OCSpace.lg),
    ) {
        Text("9:30", style = OCType.labelSmall, color = c.textMuted)
        Spacer(Modifier.height(OCSpace.md))
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .background(c.surfaceHigh, RoundedCornerShape(20.dp))
                .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm),
        ) {
            Text("launch-room", style = OCType.labelSmall, color = c.text)
        }
        Spacer(Modifier.height(OCSpace.xxl))
        Text(
            "We launch on Thursday. What is still open?",
            modifier = Modifier
                .align(Alignment.End)
                .background(c.indigo, RoundedCornerShape(OCRadius.lg))
                .padding(OCSpace.md),
            style = OCType.labelSmall.copy(color = if (c.isDark) c.bg else androidx.compose.ui.graphics.Color.White),
        )
        Spacer(Modifier.height(OCSpace.md))
        Text(
            "Two items: the pricing fix and the press note. Builder takes the fix, Research checks the numbers.",
            modifier = Modifier
                .background(c.surfaceHigh, RoundedCornerShape(OCRadius.lg))
                .padding(OCSpace.md),
            style = OCType.labelSmall.copy(color = c.text),
        )
        Spacer(Modifier.height(OCSpace.md))
        Text(
            "Research: fixing the note now.",
            modifier = Modifier
                .background(c.green.copy(alpha = 0.2f), RoundedCornerShape(OCRadius.lg))
                .padding(OCSpace.md),
            style = OCType.labelSmall.copy(color = c.text),
        )
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .fillMaxWidth()
                .height(30.dp)
                .background(c.surface, RoundedCornerShape(15.dp)),
        )
    }
}
