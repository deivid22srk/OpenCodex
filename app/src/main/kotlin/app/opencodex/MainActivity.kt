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
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.opencodex.features.FeatureAction
import app.opencodex.features.FeatureNotificationController
import app.opencodex.features.FeatureViewModel
import app.opencodex.features.FeatureViewModelFactory
import app.opencodex.ui.AppViewModel
import app.opencodex.ui.AppViewModelFactory
import app.opencodex.ui.Screen
import app.opencodex.ui.components.ApprovalSheet
import app.opencodex.ui.components.FeaturePanelSheet
import app.opencodex.ui.components.MainTab
import app.opencodex.ui.components.OcBottomBar
import app.opencodex.ui.components.OcSnackbarHost
import app.opencodex.ui.components.OfflineBanner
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
import app.opencodex.ui.screens.SettingsScreen
import app.opencodex.ui.screens.SetupScreen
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
            val vm: AppViewModel = viewModel(factory = AppViewModelFactory(AppContainer.instance))
            val themeMode by vm.themeMode.collectAsStateWithLifecycle()
            val dynamicColor by vm.dynamicColor.collectAsStateWithLifecycle()
            val dark = when (themeMode) {
                AppViewModel.THEME_LIGHT -> false
                AppViewModel.THEME_DARK -> true
                else -> isSystemInDarkTheme()
            }
            // Ícones das barras do sistema acompanham o tema escolhido NO APP,
            // não apenas o tema do sistema (evita branco sobre claro).
            val view = LocalView.current
            val activity = this@MainActivity
            SideEffect {
                val controller = WindowCompat.getInsetsController(activity.window, view)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
            OpenCodexTheme(darkTheme = dark, dynamicColor = dynamicColor) {
                OpenCodexApp(vm, activity)
            }
        }
    }
}

@Composable
fun OpenCodexApp(vm: AppViewModel, context: Context) {
    val screen by vm.screen.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val threads by vm.threads.collectAsStateWithLifecycle()
    val threadsLoading by vm.threadsLoading.collectAsStateWithLifecycle()
    val threadsError by vm.threadsError.collectAsStateWithLifecycle()
    val chatLoading by vm.chatLoading.collectAsStateWithLifecycle()
    val chatError by vm.chatError.collectAsStateWithLifecycle()
    val files by vm.files.collectAsStateWithLifecycle()
    val install by vm.install.collectAsStateWithLifecycle()
    val installError by vm.installError.collectAsStateWithLifecycle()
    val approval by vm.approval.collectAsStateWithLifecycle()
    val thinking by vm.thinking.collectAsStateWithLifecycle()
    val toast by vm.toast.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val deviceLogin by vm.deviceLogin.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val installBusy by vm.installBusy.collectAsStateWithLifecycle()
    val provider by vm.provider.collectAsStateWithLifecycle()
    val diffs by vm.diffs.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val dynamicColor by vm.dynamicColor.collectAsStateWithLifecycle()

    val featureVm: FeatureViewModel = viewModel(factory = FeatureViewModelFactory(AppContainer.instance))
    val featureMessage by featureVm.message.collectAsStateWithLifecycle()

    var featurePanel by rememberSaveable { mutableStateOf(false) }
    var panelTab by rememberSaveable { mutableStateOf(PanelTab.MODELS) }
    var approvalDismissed by rememberSaveable { mutableStateOf(false) }
    val currentThreadId = (screen as? Screen.Agent)?.threadId
    val isOnline = rememberIsOnline()
    val reducedMotion = rememberReducedMotion()

    val currentTab = when (screen) {
        Screen.Home -> MainTab.CHATS
        Screen.Files -> MainTab.FILES
        Screen.Changes -> MainTab.CHANGES
        Screen.Settings -> MainTab.SETTINGS
        else -> null
    }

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

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toast) {
        toast?.let {
            snackbarHostState.showSnackbar(message = it, duration = SnackbarDuration.Short)
            vm.clearToast()
        }
    }

    LaunchedEffect(approval?.id) {
        approvalDismissed = false
    }

    BackHandler(enabled = featurePanel) {
        featurePanel = false
    }
    // Back em uma aba principal volta para Conversas; em telas empilhadas
    // (chat, provedor) o retorno é explícito para não fechar o app.
    BackHandler(enabled = currentTab != null && currentTab != MainTab.CHATS) {
        vm.navigate(Screen.Home)
    }
    BackHandler(enabled = screen is Screen.Agent) {
        vm.navigate(Screen.Home)
    }
    BackHandler(enabled = screen == Screen.Providers) {
        vm.navigate(Screen.Settings)
    }

    val c = OCColors.current
    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            (
                                fadeIn(tween(OCMotion.medium, easing = OCMotion.standard)) +
                                    scaleIn(
                                        tween(OCMotion.medium, easing = OCMotion.emphasized),
                                        initialScale = 0.98f,
                                    )
                                ) togetherWith (
                                fadeOut(tween(OCMotion.short)) +
                                    scaleOut(
                                        tween(OCMotion.short, easing = OCMotion.standard),
                                        targetScale = 1.02f,
                                    )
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
                            onOpenThread = { vm.openThread(it) },
                            onNewThread = { vm.newThread() },
                            onQuickStart = { prompt -> vm.newThread(prompt) },
                            onOpenPanel = { featurePanel = true },
                            loading = threadsLoading,
                            error = threadsError,
                            onRetry = { vm.retryThreads() },
                        )

                        is Screen.Agent -> FeatureChatScreen(
                            threadId = s.threadId,
                            title = vm.threadTitle(s.threadId),
                            messages = messages,
                            thinking = thinking,
                            feature = featureVm,
                            onBack = { vm.navigate(Screen.Home) },
                            onSend = { vm.send(it) },
                            onStop = { vm.stopTurn() },
                            onOpenPanel = { featurePanel = true },
                            onOpenChanges = { vm.navigate(Screen.Changes) },
                            onOpenFiles = { vm.navigate(Screen.Files) },
                            loading = chatLoading,
                            error = chatError,
                            onRetry = { vm.retryChat() },
                        )

                        Screen.Changes -> ChangesScreen(
                            diffs = diffs,
                            onBack = { vm.navigate(Screen.Home) },
                        )
                        Screen.Files -> FilesScreen(
                            files = files,
                            onRead = { vm.readFileAsync(it) },
                            onBack = { vm.navigate(Screen.Home) },
                            onRefresh = { vm.refreshFiles() },
                        )
                        Screen.Settings -> SettingsScreen(
                            account = account,
                            providerName = provider?.let { "${it.name} · ${it.model}" }.orEmpty(),
                            codexInfo = vm.codexInfo(),
                            busy = busy,
                            logs = logs,
                            themeMode = themeMode,
                            dynamicColor = dynamicColor,
                            onThemeMode = { vm.setThemeMode(it) },
                            onDynamicColor = { vm.setDynamicColor(it) },
                            onOpenProviders = { vm.navigate(Screen.Providers) },
                            onOpenPanel = { featurePanel = true },
                            onImportCodex = { vm.importCodex(it) },
                            onLogout = { vm.logout() },
                            onBack = { vm.navigate(Screen.Home) },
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
            }

            currentTab?.let { tab ->
                OcBottomBar(
                    current = tab,
                    onSelect = { selected ->
                        vm.navigate(
                            when (selected) {
                                MainTab.CHATS -> Screen.Home
                                MainTab.FILES -> Screen.Files
                                MainTab.CHANGES -> Screen.Changes
                                MainTab.SETTINGS -> Screen.Settings
                            },
                        )
                    },
                )
            }
        }

        // Banners persistentes ficam no rodapé, acima da barra de navegação,
        // para nunca cobrir o título da tela. O snackbar compartilha a pilha.
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = if (currentTab != null) 72.dp else 0.dp)
                .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs),
        ) {
            if (approval != null && approvalDismissed) {
                PendingApprovalBanner(onReview = { approvalDismissed = false })
            }
            OfflineBanner(visible = !isOnline)
            OcSnackbarHost(hostState = snackbarHostState)
        }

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
    }
}
