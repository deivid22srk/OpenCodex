package app.opencodex

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.opencodex.features.FeatureAction
import app.opencodex.features.FeatureNotificationController
import app.opencodex.features.FeatureViewModel
import app.opencodex.features.FeatureViewModelFactory
import app.opencodex.R
import app.opencodex.ui.AppViewModel
import app.opencodex.ui.AppViewModelFactory
import app.opencodex.ui.Screen
import app.opencodex.ui.components.ApprovalSheet
import app.opencodex.ui.screens.FeatureChatScreen
import app.opencodex.ui.screens.FeaturePanelScreen
import app.opencodex.ui.screens.ChangesScreen
import app.opencodex.ui.screens.FilesScreen
import app.opencodex.ui.screens.HomeScreen
import app.opencodex.ui.screens.LoginScreen
import app.opencodex.ui.screens.ProviderScreen
import app.opencodex.ui.screens.SetupScreen
import app.opencodex.ui.screens.SettingsScreen
import app.opencodex.ui.screens.WelcomeScreen
import app.opencodex.ui.theme.OC
import app.opencodex.ui.theme.OpenCodexTheme
import kotlinx.coroutines.delay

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
    val screen by vm.screen.collectAsState()
    val messages by vm.messages.collectAsState()
    val threads by vm.threads.collectAsState()
    val files by vm.files.collectAsState()
    val install by vm.install.collectAsState()
    val installError by vm.installError.collectAsState()
    val approval by vm.approval.collectAsState()
    val thinking by vm.thinking.collectAsState()
    val toast by vm.toast.collectAsState()
    val logs by vm.logs.collectAsState()
    val deviceLogin by vm.deviceLogin.collectAsState()
    val account by vm.account.collectAsState()
    val busy by vm.busy.collectAsState()
    val provider = vm.currentProvider()

    val featureVm: FeatureViewModel = viewModel(factory = FeatureViewModelFactory(AppContainer.instance))
    var featurePanel by remember { mutableStateOf(false) }
    val currentThreadId = (screen as? Screen.Agent)?.threadId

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

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(3_200)
            vm.clearToast()
        }
    }

    Box(Modifier.fillMaxSize().background(OC.Bg)) {
        when (val s = screen) {
            Screen.Welcome -> WelcomeScreen(onGetStarted = { vm.beginSetup() })
            Screen.Setup -> SetupScreen(
                progress = install,
                error = installError,
                busy = busy,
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
                onOpenSettings = { vm.navigate(Screen.Settings) },
                onOpenChanges = { vm.navigate(Screen.Changes) },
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
            )

            Screen.Changes -> ChangesScreen(diffs = vm.diffs(), onBack = { vm.navigate(Screen.Home) })
            Screen.Files -> FilesScreen(
                files = files,
                onRead = { vm.readFile(it) },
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

        if (screen == Screen.Home && !featurePanel) {
            IconButton(
                onClick = { featurePanel = true },
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp),
            ) {
                Icon(Icons.Default.Settings, stringResource(R.string.oc_panel_title), tint = OC.Purple)
            }
        }

        approval?.let { ApprovalSheet(it, onChoice = { choice -> vm.resolveApproval(choice) }) }

        if (toast != null) {
            Text(
                toast ?: "",
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 24.dp, end = 24.dp, bottom = 84.dp)
                    .background(OC.SurfaceHigh, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                style = app.opencodex.ui.theme.Typography.bodySmall,
                color = OC.Text,
            )
        }

        if (featurePanel) {
            FeaturePanelScreen(
                feature = featureVm,
                threadId = currentThreadId,
                onBack = { featurePanel = false },
                onOpenThread = { id ->
                    featurePanel = false
                    vm.openThread(id)
                },
            )
        }
    }
}
