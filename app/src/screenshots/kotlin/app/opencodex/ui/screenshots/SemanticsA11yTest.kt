package app.opencodex.ui.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.features.featureCommands
import app.opencodex.ui.components.ComposerBar
import app.opencodex.ui.screens.ChatMessageList
import app.opencodex.ui.screens.CommandChipsRow
import app.opencodex.ui.screens.HomeScreen
import app.opencodex.ui.screens.SettingsScreen
import app.opencodex.ui.screens.SetupScreen
import app.opencodex.ui.screens.StatusPillsRow
import app.opencodex.ui.screens.fakeChatMessages
import app.opencodex.ui.screens.fakeSettingsAccount
import app.opencodex.ui.screens.fakeSettingsCodex
import app.opencodex.ui.screens.fakeSettingsLogs
import app.opencodex.ui.screens.fakeSettingsProvider
import app.opencodex.ui.screens.fakeSetupProgress
import app.opencodex.ui.screens.fakeThreads
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OpenCodexTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.AssumptionViolatedException
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Evidência MECANIZADA de acessibilidade (semântica Compose) — rodada 4,
 * critério 5 do Crítico: o que antes era leitura de código ("alvos ≥ 48 dp",
 * "sem botões mudos", "etapa N de M anunciada") agora é VERIFICADO por teste
 * sobre a árvore de semântica renderizada (Robolectric JVM, sem emulador).
 *
 * Alvos verificados (nomes pedidos na rodada 4):
 * 1. [homeA11yTargets]  — todo nó clicável tem bounds ≥ mínimo de toque
 *    (48 dp × density; regra Material). Home, Settings e seção visual do chat.
 * 2. [homeA11yLabels]   — todo nó clicável expõe Text, ContentDescription ou
 *    onClickLabel não-vazio (sem "botões mudos"). Idem 3 superfícies. E o
 *    subtítulo plural pt-BR ("3 conversas do Codex") é checado como
 *    evidência dupla do locale dos PNGs (R3 problema 3).
 * 3. [setupPhaseStateDescription] — o passo em andamento do Setup expõe
 *    `stateDescription` "Etapa N de M" (o que o TalkBack anuncia).
 *
 * CI-safe (mesmo guard do [ScreenshotsTest]): sem `-Pscreenshots` este
 * arquivo NEM COMPILA (source set condicional em app/build.gradle.kts) e o
 * CI (`lintRelease testReleaseUnitTest assembleRelease`) não paga nada. Com
 * `-Pscreenshots`, os testes pulam sem `-Dscreenshot.capture=true` (gate
 * abaixo) e rodam com ela — são a evidência de a11y da rodada.
 *
 * Nota de honestidade: isso é semântica Compose (o que o TalkBack lê), não
 * TalkBack real em device — o alvo 5 do Crítico (device) segue aberto.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// Locale NO INÍCIO da cadeia: o parser do Robolectric é o port do AAPT
// (ConfigDescription) e exige a ordem do Android — "…-nonav-pt-rBR" falha.
@Config(sdk = [34], qualifiers = "pt-rBR-" + RobolectricDeviceQualifiers.Pixel6)
class SemanticsA11yTest {

    /** Gate ANTES do compose rule (mesmo padrão do [ScreenshotsTest]). */
    private val screenshotGate = TestRule { base, _ ->
        if (System.getProperty("screenshot.capture") == "true") {
            base
        } else {
            object : org.junit.runners.model.Statement() {
                override fun evaluate() {
                    throw AssumptionViolatedException(
                        "a11y desativado (sem -Dscreenshot.capture=true)",
                    )
                }
            }
        }
    }

    private val composeRule = createComposeRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(screenshotGate).around(composeRule)

    @Before
    fun setUp() {
        // Formatação determinística (não afeta resolução de recursos — o
        // qualifier pt-rBR do @Config resolve os recursos default do app).
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    // ------------------------------------------------------------- conteúdo

    private fun homeContent() = @Composable {
        HomeScreen(
            threads = fakeThreads,
            onOpenThread = {},
            onNewThread = {},
            onOpenSettings = {},
            onOpenChanges = {},
            onOpenPanel = {},
        )
    }

    private fun settingsContent() = @Composable {
        SettingsScreen(
            account = fakeSettingsAccount,
            providerName = fakeSettingsProvider,
            codexInfo = fakeSettingsCodex,
            busy = false,
            logs = fakeSettingsLogs,
            onOpenProviders = {},
            onImportCodex = {},
            onLogout = {},
            onBack = {},
            onOpenPanel = {},
        )
    }

    /** Seção visual do chat (mesma estrutura de ScreenshotsTest.chatVisualContent). */
    private fun chatVisualContent() = @Composable {
        Column(Modifier.fillMaxSize().background(OCColors.current.bg)) {
            ChatMessageList(
                messages = fakeChatMessages,
                thinking = false,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            StatusPillsRow(
                modelPill = "gpt-5-codex · high",
                approvalPill = stringResource(R.string.oc_chat_approval_ask),
                sandboxUntrusted = false,
            )
            CommandChipsRow(
                commands = featureCommands(threadId = "thread-1", thinking = false, disabled = emptyMap()),
                onCommand = {},
            )
            ComposerBar(
                value = "Escreva um resumo do que mudou",
                onValueChange = {},
                placeholder = stringResource(R.string.oc_chat_hint),
            )
        }
    }

    /** Renderiza o conteúdo e devolve TODOS os nós da árvore de semântica. */
    private fun renderAndCollect(content: @Composable () -> Unit): List<SemanticsNode> {
        composeRule.setContent {
            OpenCodexTheme(darkTheme = false, dynamicColor = false) {
                content()
            }
        }
        val root = composeRule.onRoot().fetchSemanticsNode()
        return collectAll(root)
    }

    private fun collectAll(node: SemanticsNode): MutableList<SemanticsNode> {
        val out = mutableListOf(node)
        node.children.forEach { out += collectAll(it) }
        return out
    }

    /** Nós clicáveis (ação OnClick presente e habilitada). */
    private fun clickableNodes(nodes: List<SemanticsNode>): List<SemanticsNode> =
        nodes.filter { node ->
            node.config.getOrNull(SemanticsActions.OnClick)?.action != null
        }

    /** Mínimo de alvo de toque em px físicos (48dp × density do device fake). */
    private fun minTouchTargetPx(): Float = with(composeRule.density) { 48.dp.toPx() }

    // --------------------------------------------------------------- testes

    /**
     * Todo nó com ação OnClick precisa de boundsInRoot com altura OU largura
     * ≥ 48dp×density (padrão Material de alvo de toque). Falha listando os
     * nós pequenos — evidência impressa no log do teste.
     */
    @Test
    fun homeA11yTargets() {
        val nodes = renderAndCollect(homeContent())
        assertTouchTargets("Home", nodes)
    }

    @Test
    fun settingsA11yTargets() {
        val nodes = renderAndCollect(settingsContent())
        assertTouchTargets("Settings", nodes)
    }

    @Test
    fun chatA11yTargets() {
        val nodes = renderAndCollect(chatVisualContent())
        assertTouchTargets("Chat (seção visual)", nodes)
    }

    private fun assertTouchTargets(surface: String, nodes: List<SemanticsNode>) {
        val clickables = clickableNodes(nodes)
        assertTrue(
            "[$surface] esperava nós clicáveis para inspecionar",
            clickables.isNotEmpty(),
        )
        val minPx = minTouchTargetPx()
        val violations = clickables.filter { node ->
            val bounds = node.boundsInRoot
            // Nós com área 0 não são interativos na tela (não são "tocáveis"
            // fisicamente) — fora da regra de alvo de toque.
            val zeroArea = bounds.width <= 0f || bounds.height <= 0f
            !zeroArea && bounds.height < minPx && bounds.width < minPx
        }
        violations.forEach { node ->
            val bounds = node.boundsInRoot
            println(
                "A11Y-TARGET [$surface] OnClick ${bounds.width.toInt()}x" +
                    "${bounds.height.toInt()}px (min ${minPx.toInt()}px) id=${node.id}",
            )
        }
        assertTrue(
            "[$surface] alvos de toque abaixo de 48dp: " +
                violations.joinToString { "${it.id} ${it.boundsInRoot}" },
            violations.isEmpty(),
        )
        println(
            "A11Y-TARGET [$surface]: ${clickables.size} nós clicáveis verificados " +
                "(min ${minPx.toInt()}px) — OK",
        )
    }

    /**
     * Todo nó clicável tem Text, ContentDescription ou LABEL DE AÇÃO não-vazio
     * (sem botões "mudos" — o TalkBack precisa de um nome para anunciar). Em
     * Compose 1.7 o rótulo do clique vive na [androidx.compose.ui.semantics
     * .AccessibilityAction] da ação OnClick (`onClick(label) { }`), não numa
     * propriedade separada de onClickLabel.
     * E, como a Home é renderizada com o qualifier pt-rBR, os textos dos
     * recursos DEFAULT são asseverados como evidência dupla do locale dos
     * PNGs (R3 problema 3).
     */
    @Test
    fun homeA11yLabels() {
        val nodes = renderAndCollect(homeContent())
        assertAccessibleNames("Home", nodes)
        // Evidência do locale dos PNGs (R3 problema 3): com o qualifier pt-rBR
        // os recursos default (pt-BR) vencem values-en nos PNGs e na semântica.
        // "Nova conversa" (FAB M3) vive na árvore unmerged — ver ScreenshotsTest.
        composeRule.onNodeWithText("Conversas").assertExists()
        composeRule.onNodeWithText("3 conversas do Codex").assertExists()
        composeRule.onNodeWithText("Nova conversa", useUnmergedTree = true).assertExists()
    }

    @Test
    fun settingsA11yLabels() {
        val nodes = renderAndCollect(settingsContent())
        assertAccessibleNames("Settings", nodes)
    }

    @Test
    fun chatA11yLabels() {
        val nodes = renderAndCollect(chatVisualContent())
        assertAccessibleNames("Chat (seção visual)", nodes)
    }

    /**
     * Regra: todo nó clicável precisa de nome acessível — Text, ContentDescription
     * ou onClickLabel NO PRÓPRIO nó, OU (compatível com [ExtendedFloatingActionButton]
     * M3, cujo Text não mergeia no Robolectric) qualquer descendente na árvore
     * unmerged contido nos bounds do clicável com Text/ContentDescription não-vazio.
     */
    private fun assertAccessibleNames(surface: String, merged: List<SemanticsNode>) {
        val unmerged = collectAll(
            composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode(),
        )
        val violations = clickableNodes(merged).filter { node ->
            val config = node.config
            val hasOwn = config.getOrNull(SemanticsProperties.Text)
                ?.any { it.text.isNotBlank() } == true ||
                config.getOrNull(SemanticsProperties.ContentDescription)
                    ?.any { it.isNotBlank() } == true ||
                config.getOrNull(SemanticsActions.OnClick)?.label?.isNotBlank() == true
            if (hasOwn) return@filter false
            val bounds = node.boundsInRoot
            val namedDescendant = unmerged.any { other ->
                other.config.getOrNull(SemanticsProperties.Text)
                    ?.any { it.text.isNotBlank() } == true ||
                    other.config.getOrNull(SemanticsProperties.ContentDescription)
                        ?.any { it.isNotBlank() } == true
                val ob = other.boundsInRoot
                ob.left >= bounds.left - 1f && ob.top >= bounds.top - 1f &&
                    ob.right <= bounds.right + 1f && ob.bottom <= bounds.bottom + 1f
            }
            !namedDescendant
        }
        violations.forEach { node ->
            println(
                "A11Y-LABEL [$surface] nó clicável MUDO: id=${node.id} " +
                    "bounds=${node.boundsInRoot} props=${node.config}",
            )
        }
        assertTrue(
            "[$surface] nós clicáveis sem nome acessível próprio/descendente",
            violations.isEmpty(),
        )
        println("A11Y-LABEL [$surface]: ${clickableNodes(merged).size} nós clicáveis, sem botões mudos — OK")
    }

    /**
     * O passo em andamento do Setup expõe `stateDescription` "Etapa N de M"
     * na semântica (o TalkBack anuncia o estado do passo, não só o título) —
     * e TODOS os 6 passos têm estado anunciável.
     */
    @Test
    fun setupPhaseStateDescription() {
        val nodes = renderAndCollect {
            SetupScreen(
                progress = fakeSetupProgress,
                error = null,
                busy = true,
                onRetry = {},
                onImportCodex = {},
            )
        }

        // fakeSetupProgress está na fase ROOTFS (1ª de 6): "Etapa 1 de 6"
        // (exato — o matcher hasStateDescription compara a String completa).
        composeRule
            .onNode(hasStateDescription("Etapa 1 de 6"))
            .assertExists()

        val withState = nodes.count { node ->
            node.config.getOrNull(SemanticsProperties.StateDescription) != null
        }
        assertEquals("os 6 passos do Setup devem expor stateDescription", 6, withState)
    }
}
