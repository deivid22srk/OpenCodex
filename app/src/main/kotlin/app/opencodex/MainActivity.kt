package app.opencodex

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.opencodex.features.FeatureAction
import app.opencodex.features.FeatureNotificationController
import app.opencodex.features.FeatureViewModel
import app.opencodex.features.FeatureViewModelFactory
import app.opencodex.ui.AppViewModel
import app.opencodex.ui.AppViewModelFactory
import app.opencodex.customize.CustomizeViewModel
import app.opencodex.customize.CustomizeViewModelFactory
import app.opencodex.virtualenv.ui.VirtualEnvViewModel
import app.opencodex.customize.CustomizeViewModel
import app.opencodex.customize.CustomizeViewModelFactory
import app.opencodex.virtualenv.ui.VirtualEnvViewModelFactory
import app.opencodex.ui.Screen
import app.opencodex.ui.components.ApprovalSheet
import app.opencodex.ui.components.FeaturePanelSheet
import app.opencodex.ui.components.OfflineBanner
import app.opencodex.ui.components.OcSnackbarHost
import app.opencodex.ui.components.PanelTab
import app.opencodex.ui.components.PendingApprovalBanner
import app.opencodex.ui.components.rememberIsOnline
import app.opencodex.ui.screens.ChangesScreen
import app.opencodex.ui.screens.FeatureChatScreen
import app.opencodex.ui.screens.FeaturePanelTabContent
import app.opencodex.ui.screens.FilesScreen
import app.opencodex.ui.screens.HomeScreen
import app.opencodex.ui.screens.LoginScreen
import app.opencodex.ui.screens.ProviderScreen
import app.opencodex.ui.screens.SetupScreen
import app.opencodex.ui.screens.SettingsScreen
import app.opencodex.ui.screens.CustomizeScreen
import app.opencodex.ui.screens.GitHubScreen
import app.opencodex.ui.screens.IntegrationsScreen
import app.opencodex.ui.screens.VirtualEnvScreen
import app.opencodex.ui.screens.WelcomeScreen
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCMotion
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OpenCodexTheme
import app.opencodex.ui.theme.rememberReducedMotion

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 77)
        }
        setContent {
            OpenCodexTheme {
                val vm: AppViewModel = viewModel(factory = AppViewModelFactory(AppContainer.instance))
                OpenCodexApp(vm, this@MainActivity)
            }
        }
    }
}

@Composable
fun OpenCodexApp(vm: AppViewModel, context: Context) {
    val screen by vm.screen.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val threads by vm.threads.collectAsStateWithLifecycle()
    // P1-3: sinal de falha da carga de conversas para o ErrorState da Home.
    val threadsError by vm.threadsError.collectAsStateWithLifecycle()
    val files by vm.files.collectAsStateWithLifecycle()
    val install by vm.install.collectAsStateWithLifecycle()
    val installError by vm.installError.collectAsStateWithLifecycle()
    val approval by vm.approval.collectAsStateWithLifecycle()
    val thinking by vm.thinking.collectAsStateWithLifecycle()
    val activity by vm.activity.collectAsStateWithLifecycle()
    val githubAccount by vm.githubAccount.collectAsStateWithLifecycle()
    val githubBusy by vm.githubBusy.collectAsStateWithLifecycle()
    val githubFlow by vm.githubDeviceFlow.collectAsStateWithLifecycle()
    val toast by vm.toast.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val deviceLogin by vm.deviceLogin.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val installBusy by vm.installBusy.collectAsStateWithLifecycle()
    val provider by vm.provider.collectAsStateWithLifecycle()
    val diffs by vm.diffs.collectAsStateWithLifecycle()
    val draftRestore by vm.draftRestore.collectAsStateWithLifecycle()

    val featureVm: FeatureViewModel = viewModel(factory = FeatureViewModelFactory(AppContainer.instance))
    val featureMessage by featureVm.message.collectAsStateWithLifecycle()

    // Ambiente virtual (sandbox): VM criado no escopo da Activity; consumido pela tela.
    val virtualEnvVm: VirtualEnvViewModel = viewModel(factory = VirtualEnvViewModelFactory(AppContainer.instance))
    val customizeVm: CustomizeViewModel = viewModel(factory = CustomizeViewModelFactory(AppContainer.instance))

    var featurePanel by rememberSaveable { mutableStateOf(false) }
    var panelTab by rememberSaveable { mutableStateOf(PanelTab.MODELS) }
    var approvalDismissed by rememberSaveable { mutableStateOf(false) }
    val currentThreadId = (screen as? Screen.Agent)?.threadId
    val isOnline = rememberIsOnline()
    val reducedMotion = rememberReducedMotion()

    val featureNotifier = remember {
        FeatureNotificationController(context.applicationContext, AppContainer.instance.codex)
    }
    DisposableEffect(featureNotifier) {
        featureNotifier.start()
        onDispose { featureNotifier.stop() }
    }

    LaunchedEffect(Unit) {
        featureVm.actions.collect { action ->
            when (action) {
                is FeatureAction.OpenThread -> {
                    featurePanel = false
                    vm.openThread(action.id)
                }
            }
        }
    }

    LaunchedEffect(screen) {
        if (screen == Screen.Home || screen is Screen.Agent) featureVm.refreshAsync()
    }

    // BUG #8: snackbar tokenizado com liveRegion (não mais toast cru).
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toast) {
        toast?.let {
            snackbarHostState.showSnackbar(message = it, duration = SnackbarDuration.Short)
            vm.clearToast()
        }
    }

    // BUG #2: fechar a folha não nega — nova aprovação (ou limpeza) reseta o estado.
    LaunchedEffect(approval?.id) {
        approvalDismissed = false
    }

    // BackHandler do painel: registrado DEPOIS do AnimatedContent para ter
    // prioridade sobre os BackHandlers das telas (voltar com o painel aberto
    // fecha o PAINEL primeiro — design §5.2; as telas registram depois e
    // ganhariam se este handler ficasse antes).

    val c = OCColors.current
    Box(Modifier.fillMaxSize().background(c.bg)) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    (
                        fadeIn(tween(OCMotion.medium, easing = OCMotion.standard)) +
                            slideInVertically(tween(OCMotion.medium, easing = OCMotion.emphasized)) { it / 8 }
                        ) togetherWith (
                        fadeOut(tween(OCMotion.short)) +
                            slideOutVertically(tween(OCMotion.short)) { -it / 8 }
                        )
                }
            },
            label = "screen",
        ) { s ->
            when (s) {
                Screen.Welcome -> WelcomeScreen(onGetStarted = { vm.beginSetup() })
                Screen.Setup -> SetupScreen(
                    progress = install,
                    error = installError,
                    busy = installBusy,
                    onRetry = { vm.retrySetup() },
                    onImportCodex = { vm.importCodex(it) },
                )
                Screen.Login -> LoginScreen(
                    context = context,
                    deviceLogin = deviceLogin,
                    busy = busy,
                    onChatgpt = { vm.loginWithChatgpt() },
                    onApiKey = { vm.loginWithApiKey(it) },
                    onCancel = { vm.cancelDeviceLogin() },
                )

                Screen.Home -> HomeScreen(
                    threads = threads,
                    threadsError = threadsError,
                    onRetryThreads = { vm.refreshThreads() },
                    onOpenThread = { vm.openThread(it) },
                    onNewThread = { vm.newThread() },
                    onOpenSettings = { vm.navigate(Screen.Settings) },
                    onOpenChanges = { vm.navigate(Screen.Changes) },
                    onOpenIntegrations = { vm.navigate(Screen.Integrations) },
                    onOpenPanel = { featurePanel = true },
                )

                is Screen.Agent -> FeatureChatScreen(
                    threadId = s.threadId,
                    title = vm.threadTitle(s.threadId),
                    messages = messages,
                    thinking = thinking,
                    activity = activity,
                    feature = featureVm,
                    onBack = { vm.navigate(Screen.Home) },
                    onSend = { vm.send(it) },
                    onStop = { vm.stopTurn() },
                    onOpenPanel = { featurePanel = true },
                    draftRestore = draftRestore,
                    onDraftRestored = { vm.clearDraftRestore() },
                )

                Screen.GitHub -> GitHubScreen(
                    account = githubAccount,
                    busy = githubBusy,
                    flow = githubFlow,
                    onLoginToken = { vm.githubLogin(it) },
                    onLoginDevice = { vm.githubLoginWithDeviceFlow() },
                    onCancelDevice = { vm.cancelGitHubDeviceFlow() },
                    onLogout = { vm.githubLogout() },
                    onBack = { vm.navigate(Screen.Home) },
                )
                Screen.Customize -> CustomizeScreen(
                    vm = customizeVm,
                    onBack = { vm.navigate(Screen.Home) },
                )
                Screen.Integrations -> IntegrationsScreen(
                    githubAccount = githubAccount,
                    onOpenGitHub = { vm.navigate(Screen.GitHub) },
                    onOpenCustomize = { vm.navigate(Screen.Customize) },
                    onOpenSandbox = { vm.navigate(Screen.VirtualEnv) },
                    onBack = { vm.navigate(Screen.Home) },
                )
                Screen.VirtualEnv -> VirtualEnvScreen(
                    vm = virtualEnvVm,
                    onBack = { vm.navigate(Screen.Home) },
                )
                Screen.Changes -> ChangesScreen(diffs = diffs, onBack = { vm.navigate(Screen.Home) })
                Screen.Files -> FilesScreen(
                    files = files,
                    onRead = { vm.readFileAsync(it) },
                    onBack = { vm.navigate(Screen.Home) },
                )
                Screen.Settings -> SettingsScreen(
                    account = account,
                    providerName = provider?.let { "${it.name} · ${it.model}" }.orEmpty(),
                    codexInfo = vm.codexInfo(),
                    busy = busy,
                    logs = logs,
                    onOpenProviders = { vm.navigate(Screen.Providers) },
                    onImportCodex = { vm.importCodex(it) },
                    onRepairEnvironment = { vm.repairEnvironment() },
                    onLogout = { vm.logout() },
                    onBack = { vm.navigate(Screen.Home) },
                    onOpenPanel = { featurePanel = true },
                )
                Screen.Providers -> ProviderScreen(
                    current = provider,
                    busy = busy,
                    onSave = { vm.saveProvider(it) },
                    onClear = { vm.clearProvider() },
                    onBack = { vm.navigate(Screen.Settings) },
                )
            }
        }

        // Banners discretos no topo (abaixo das barras de status).
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs),
        ) {
            if (approval != null && approvalDismissed) {
                PendingApprovalBanner(onReview = { approvalDismissed = false })
            }
            OfflineBanner(visible = !isOnline)
        }

        // Z-ORDER (BUG #3): telas → FeaturePanelSheet → ApprovalSheet → Snackbar.
        if (featurePanel) {
            FeaturePanelSheet(
                selectedTab = panelTab,
                onTabSelected = { panelTab = it },
                onDismiss = { featurePanel = false },
                message = featureMessage.takeIf { it.isNotBlank() },
                onDismissMessage = { featureVm.clearMessage() },
                content = { tab ->
                    FeaturePanelTabContent(
                        tab = tab,
                        feature = featureVm,
                        threadId = currentThreadId,
                        onOpenThread = { id ->
                            featurePanel = false
                            vm.openThread(id)
                        },
                        onOpenFilesScreen = { vm.navigate(Screen.Files) },
                    )
                },
            )
        }

        approval?.let { request ->
            ApprovalSheet(
                request = request,
                onChoice = { choice ->
                    vm.resolveApproval(choice)
                    approvalDismissed = false
                },
                onDismiss = { approvalDismissed = true },
            )
        }

        OcSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
        )

        BackHandler(enabled = featurePanel) {
            featurePanel = false
        }
    }
}
