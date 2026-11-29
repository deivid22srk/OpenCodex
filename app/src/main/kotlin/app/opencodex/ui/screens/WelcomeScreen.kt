package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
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
import app.opencodex.ui.theme.OC

@Composable
fun WelcomeScreen(onGetStarted: () -> Unit) {
    Box(Modifier.fillMaxSize().background(OC.Bg)) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(72.dp))
            BrandHeader(
                first = "Your agents,",
                accent = "anywhere.",
                accentColor = OC.Purple,
                subtitle = "Every chat from your computer.",
            )
            Spacer(Modifier.height(18.dp))

            Box(Modifier.fillMaxWidth().weight(1f)) {
                DesertBackdrop(Modifier.align(Alignment.BottomCenter))
                Mascot(
                    color = OC.Pink,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-8).dp),
                    size = 92.dp,
                )
                PhonePreview(Modifier.align(Alignment.Center).offset(y = 42.dp))
            }

            PrimaryButton(
                text = "Get started",
                modifier = Modifier.fillMaxWidth(),
                color = OC.Purple,
                onClick = onGetStarted,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                "Codex no seu bolso. Sem terminal.",
                style = app.opencodex.ui.theme.Typography.labelSmall,
                color = OC.TextFaint,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PhonePreview(modifier: Modifier = Modifier) {
    Column(
        modifier
            .width(232.dp)
            .height(330.dp)
            .background(OC.BgSoft, RoundedCornerShape(28.dp))
            .padding(14.dp),
    ) {
        Text("9:30", style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.TextMuted)
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .background(OC.SurfaceHigh, RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text("launch-room", style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.Text)
        }
        Spacer(Modifier.height(22.dp))
        Text(
            "We launch on Thursday. What is still open?",
            modifier = Modifier
                .align(Alignment.End)
                .background(OC.Indigo, RoundedCornerShape(14.dp))
                .padding(10.dp),
            style = app.opencodex.ui.theme.Typography.labelSmall.copy(color = OC.Bg),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Two items: the pricing fix and the press note. Builder takes the fix, Research checks the numbers.",
            modifier = Modifier
                .background(OC.SurfaceHigh, RoundedCornerShape(14.dp))
                .padding(10.dp),
            style = app.opencodex.ui.theme.Typography.labelSmall.copy(color = OC.Text),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Research: fixing the note now.",
            modifier = Modifier
                .background(OC.Green.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                .padding(10.dp),
            style = app.opencodex.ui.theme.Typography.labelSmall.copy(color = OC.Text),
        )
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .fillMaxWidth()
                .height(30.dp)
                .background(OC.Surface, RoundedCornerShape(15.dp)),
        )
    }
}
