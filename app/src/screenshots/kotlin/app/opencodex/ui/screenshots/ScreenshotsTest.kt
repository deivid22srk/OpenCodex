package app.opencodex.ui.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import app.opencodex.R
import app.opencodex.features.featureCommands
import app.opencodex.ui.components.ApprovalSheet
import app.opencodex.ui.components.ComposerBar
import app.opencodex.ui.components.ErrorStateCompact
import app.opencodex.ui.components.SectionHeader
import app.opencodex.ui.screens.ChatMessageList
import app.opencodex.ui.screens.ChangesScreen
import app.opencodex.ui.screens.CommandChipsRow
import app.opencodex.ui.screens.FilesScreen
import app.opencodex.ui.screens.HomeScreen
import app.opencodex.ui.screens.LoginScreen
import app.opencodex.ui.screens.ModelCard
import app.opencodex.ui.screens.ProviderScreen
import app.opencodex.ui.screens.SetupScreen
import app.opencodex.ui.screens.SettingsScreen
import app.opencodex.ui.screens.StatusContent
import app.opencodex.ui.screens.StatusPillsRow
import app.opencodex.ui.screens.WelcomeScreen
import app.opencodex.ui.screens.fakeApprovalRequest
import app.opencodex.ui.screens.fakeChatMessages
import app.opencodex.ui.screens.fakeDeviceLogin
import app.opencodex.ui.screens.fakeDiffs
import app.opencodex.ui.screens.fakeFileContent
import app.opencodex.ui.screens.fakeFiles
import app.opencodex.ui.screens.fakeModelOptions
import app.opencodex.ui.screens.fakePanelDiffs
import app.opencodex.ui.screens.fakePanelUsage
import app.opencodex.ui.screens.fakeProviderInvalidUrl
import app.opencodex.ui.screens.fakeSettingsAccount
import app.opencodex.ui.screens.fakeSettingsCodex
import app.opencodex.ui.screens.fakeSettingsLogs
import app.opencodex.ui.screens.fakeSettingsProvider
import app.opencodex.ui.screens.fakeSetupProgress
import app.opencodex.ui.screens.fakeThreads
import app.opencodex.ui.screens.fakeThreadsSyncError
import app.opencodex.ui.theme.LocalOCColors
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCLightColors
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OpenCodexTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import java.util.Locale
import org.junit.Assume.assumeTrue
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.AssumptionViolatedException
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots REAIS (pixels renderizados) das telas do app via Roborazzi +
 * Robolectric — renderização JVM (sem emulador). Saída:
 * `docs/design/screenshots` (PNG).
 *
 * Guard de CI: cada teste começa com [assumeTrue] sobre
 * `-Dscreenshot.capture=true`. Sem a propriedade, os testes pulam — o CI
 * (`testReleaseUnitTest`) não paga o bootstrap do Robolectric. Com a flag,
 * o task de teste também ativa `roborazzi.test.record=true` (Roborazzi só
 * grava com o taskType Record — ver app/build.gradle.kts).
 *
 * Device virtual: [RobolectricDeviceQualifiers.Pixel6] (411×914 dp, 420 dpi,
 * compacto) — a paleta light/dark é injetada explicitamente via
 * [OpenCodexTheme] (não segue o "sistema" do Robolectric).
 *
 * Locale dos PNGs (R3 problema 3): quem resolve RECURSOS é o qualifier do
 * device, não `Locale.setDefault` — por isso o `@Config` INCLUI `pt-rBR` na
 * cadeia de qualifiers. A posição é no INÍCIO ("pt-rBR-w411dp-h914dp-…") e
 * não no fim: o parser de qualifiers do Robolectric é o port do AAPT
 * (ConfigDescription) e exige a ORDEM do Android (locale vem antes de
 * largura/altura/densidade) — "…-nonav-pt-rBR" rejeita com
 * IllegalArgumentException. Com o locale no qualifier, os recursos DEFAULT
 * do app (values/, pt-BR) vencem `values-en` nos PNGs. O
 * [Locale.setDefault(pt-BR)] do setUp fica APENAS para formatação de
 * datas/números determinística (não afeta resolução de recursos).
 *
 * Animações infinitas são congeladas (mainClock com autoAdvance off + tempo
 * virtual) para tornar a regressão visual estável. R5 (regra de evidência da
 * R4 §6.1): NÃO existem PNGs de frames de motion neste diretório — evidência
 * de animação só entra commitada JUNTO com o teste que a gera.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "pt-rBR-" + RobolectricDeviceQualifiers.Pixel6)
class ScreenshotsTest {

    /** Gate ANTES do compose rule: sem a flag, o teste pula antes de lançar a activity. */
    private val screenshotGate = TestRule { base, _ ->
        if (System.getProperty("screenshot.capture") == "true") {
            base
        } else {
            object : org.junit.runners.model.Statement() {
                override fun evaluate() {
                    throw AssumptionViolatedException(
                        "screenshots desativados (sem -Dscreenshot.capture=true)",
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
        // Formatação (datas/números) determinística independente do locale da JVM/CI.
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    /** Tempo virtual renderizado antes da captura (ms). */
    private val virtualFrameMs: Long = 1_200L

    private fun screenshotsRoot(): File {
        val cwd = File(System.getProperty("user.dir", "."))
        // O JVM de teste roda com CWD no módulo (app/); sobe para a raiz do repo.
        val root = if (cwd.resolve("settings.gradle.kts").exists()) {
            cwd
        } else {
            val parent = cwd.parentFile ?: cwd
            check(parent.resolve("settings.gradle.kts").exists()) {
                "Raiz do repositório não encontrada a partir de $cwd"
            }
            parent
        }
        return File(root, "docs/design/screenshots")
    }

    private fun capture(
        name: String,
        dark: Boolean,
        fontScale: Float = 1.0f,
        content: @Composable () -> Unit,
    ) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = base.density, fontScale = fontScale),
            ) {
                OpenCodexTheme(darkTheme = dark, dynamicColor = false) {
                    content()
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(virtualFrameMs)
        val out = screenshotsRoot().resolve("$name.png")
        out.parentFile?.mkdirs()
        composeRule.onRoot().captureRoboImage(out.absolutePath)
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

    private fun loginInitialContent() = @Composable {
        LoginScreen(
            context = LocalContext.current,
            deviceLogin = null,
            busy = false,
            onChatgpt = {},
            onApiKey = {},
            onCancel = {},
        )
    }

    private fun loginDeviceCodeContent() = @Composable {
        LoginScreen(
            context = LocalContext.current,
            deviceLogin = fakeDeviceLogin,
            busy = false,
            onChatgpt = {},
            onApiKey = {},
            onCancel = {},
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

    private fun providerErrorContent() = @Composable {
        ProviderScreen(
            current = fakeProviderInvalidUrl,
            busy = false,
            onSave = {},
            onClear = {},
            onBack = {},
        )
    }

    /** Seção visual do chat (mesma estrutura do preview da tela, pt-BR). */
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

    /**
     * Abas Models/Status do painel: o FeatureViewModel exige o runtime real
     * (AppContainer/CodexClient), então as SEÇÕES VISUAIS são montadas com os
     * mesmos dados dos previews. Regra do design: o sheet é SEMPRE claro
     * (paleta [OCLightColors] injetada, igual ao preview do painel).
     */
    private fun panelTabsContent() = @Composable {
        CompositionLocalProvider(LocalOCColors provides OCLightColors) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(OCColors.current.surfaceSheet)
                    .padding(vertical = OCSpace.md),
            ) {
                ModelCard(
                    model = fakeModelOptions[0],
                    active = true,
                    effort = "medium",
                    onSelect = {},
                    onEffort = {},
                )
                ModelCard(
                    model = fakeModelOptions[1],
                    active = false,
                    effort = null,
                    onSelect = {},
                    onEffort = {},
                )
                StatusContent(
                    status = listOf(
                        stringResource(R.string.oc_status_model_line, "gpt-5-codex", "high"),
                        stringResource(R.string.oc_status_approval_line, "on-request", "danger-full-access"),
                        stringResource(R.string.oc_status_usage_window, 42, 300),
                    ).joinToString("\n"),
                    usage = fakePanelUsage,
                    diffs = fakePanelDiffs,
                    disabled = emptyMap(),
                    busy = false,
                    statusError = null,
                    onRefresh = {},
                    onReloadDiffs = {},
                )
            }
        }
    }

    // ------------------------------------------------------------- welcome

    @Test
    fun welcome_light() = capture("welcome_light", dark = false) {
        WelcomeScreen(onGetStarted = {})
    }

    @Test
    fun welcome_dark() = capture("welcome_dark", dark = true) {
        WelcomeScreen(onGetStarted = {})
    }

    // --------------------------------------------------------------- setup

    @Test
    fun setup_light() = capture("setup_light", dark = false) {
        SetupScreen(
            progress = fakeSetupProgress,
            error = null,
            busy = true,
            onRetry = {},
            onImportCodex = {},
        )
    }

    @Test
    fun setup_dark() = capture("setup_dark", dark = true) {
        SetupScreen(
            progress = fakeSetupProgress,
            error = null,
            busy = true,
            onRetry = {},
            onImportCodex = {},
        )
    }

    // --------------------------------------------------------------- login

    @Test
    fun login_light() = capture("login_light", dark = false, content = loginInitialContent())

    @Test
    fun login_dark() = capture("login_dark", dark = true, content = loginInitialContent())

    @Test
    fun login_light_device_code() = capture("login_light_device_code", dark = false, content = loginDeviceCodeContent())

    @Test
    fun login_dark_device_code() = capture("login_dark_device_code", dark = true, content = loginDeviceCodeContent())

    // ---------------------------------------------------------------- home

    @Test
    fun home_light() = capture("home_light", dark = false, content = homeContent())

    @Test
    fun home_dark() = capture("home_dark", dark = true, content = homeContent())

    @Test
    fun home_dark_erro_sync() = capture("home_dark_erro_sync", dark = true) {
        // P2-3: refresh falhou com a lista JÁ carregada — banner de sync discreto.
        HomeScreen(
            threads = fakeThreads,
            threadsError = fakeThreadsSyncError,
            onRetryThreads = {},
            onOpenThread = {},
            onNewThread = {},
            onOpenSettings = {},
            onOpenChanges = {},
            onOpenPanel = {},
        )
    }

    @Test
    fun home_dark_font13() = capture("home_dark_font13", dark = true, fontScale = 1.3f, content = homeContent())

    @Test
    // R3 problema 3: mesmo locale pt-rBR do qualificador de classe — os PNGs
    // do tablet também renderizam os recursos default (pt-BR). O locale fica
    // NO INÍCIO da cadeia: ordem AAPT (locale antes de w/h/dpi).
    @Config(sdk = [34], qualifiers = "pt-rBR-w840dp-h1200dp-420dpi")
    fun home_light_tablet() = capture("home_light_tablet", dark = false, content = homeContent())

    // ------------------------------------------------------------ settings

    @Test
    fun settings_light() = capture("settings_light", dark = false, content = settingsContent())

    @Test
    fun settings_dark() = capture("settings_dark", dark = true, content = settingsContent())

    @Test
    fun settings_dark_font13() = capture("settings_dark_font13", dark = true, fontScale = 1.3f, content = settingsContent())

    // ----------------------------------------------------------- providers

    @Test
    fun providers_light() = capture("providers_light", dark = false, content = providerErrorContent())

    @Test
    fun providers_dark() = capture("providers_dark", dark = true, content = providerErrorContent())

    // ------------------------------------------------------------- changes

    @Test
    fun changes_light() = capture("changes_light", dark = false) {
        ChangesScreen(diffs = fakeDiffs, onBack = {})
    }

    @Test
    fun changes_dark() = capture("changes_dark", dark = true) {
        ChangesScreen(diffs = fakeDiffs, onBack = {})
    }

    // --------------------------------------------------------------- files

    @Test
    fun files_light() = capture("files_light", dark = false) {
        FilesScreen(
            files = fakeFiles,
            onRead = { _ -> fakeFileContent },
            onBack = {},
        )
    }

    @Test
    fun files_dark() = capture("files_dark", dark = true) {
        FilesScreen(
            files = fakeFiles,
            onRead = { _ -> fakeFileContent },
            onBack = {},
            initialSelected = "src/main/kotlin/app/opencodex/MainActivity.kt",
        )
    }

    /**
     * Aba Modelos do painel em estado de ERRO (R4, pedido do Crítico — fecha a
     * ressalva do critério 6 "estados de erro das abas code-only"). O
     * FeatureViewModel exige o runtime real (AppContainer/CodexClient), então
     * a SEÇÃO VISUAL da aba é montada com o mesmo [ErrorStateCompact] wireado
     * pelo 3-a (`ModelsTab` → `modelsError != null && models.isEmpty()`) e os
     * mesmos recursos/cores do preview. Regra do design: sheet SEMPRE claro.
     */
    private fun panelModelsErrorContent() = @Composable {
        CompositionLocalProvider(LocalOCColors provides OCLightColors) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(OCColors.current.surfaceSheet)
                    .padding(vertical = OCSpace.md),
            ) {
                SectionHeader(
                    title = stringResource(R.string.oc_panel_models_header),
                    action = stringResource(R.string.oc_action_refresh),
                    onAction = {},
                )
                ErrorStateCompact(
                    title = stringResource(R.string.oc_state_error_models_title),
                    detail = stringResource(R.string.oc_state_error_detail_generic),
                    onRetry = {},
                )
            }
        }
    }

    // -------------------------------------------------- sheets/seções visuais

    @Test
    // R4 (pedido do Crítico): paridade light/dark do ApprovalSheet — a regra
    // do design (sheet sempre claro) é visível comparando com o dark.
    fun approval_sheet_light() = capture("approval_sheet_light", dark = false) {
        ApprovalSheet(request = fakeApprovalRequest, onChoice = {}, onDismiss = {})
    }

    @Test
    fun approval_sheet_dark() = capture("approval_sheet_dark", dark = true) {
        ApprovalSheet(request = fakeApprovalRequest, onChoice = {}, onDismiss = {})
    }

    @Test
    fun chat_visual_dark() = capture("chat_visual_dark", dark = true, content = chatVisualContent())

    @Test
    fun chat_visual_dark_font13() = capture("chat_visual_dark_font13", dark = true, fontScale = 1.3f, content = chatVisualContent())

    @Test
    fun panel_tabs_dark() = capture("panel_tabs_dark", dark = true, content = panelTabsContent())

    @Test
    fun panel_models_error_dark() = capture("panel_models_error_dark", dark = true, content = panelModelsErrorContent())
}
