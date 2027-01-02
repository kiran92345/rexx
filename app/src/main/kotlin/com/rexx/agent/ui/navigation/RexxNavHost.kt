package com.rexx.agent.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.rexx.agent.feature.commands.CameraCaptureScreen
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.i18n.R as I18nR
import com.rexx.agent.ui.RexxAppViewModel
import com.rexx.agent.ui.RexxUiState
import com.rexx.agent.ui.components.ConfirmDeleteDialog
import com.rexx.agent.ui.components.CreativeTabItem
import com.rexx.agent.ui.components.NoInternetBanner
import com.rexx.agent.ui.components.ProminentDisclosureDialog
import com.rexx.agent.ui.components.RexxCreativeBottomBar
import com.rexx.agent.ui.components.RexxNavTabKind
import com.rexx.agent.ui.components.RexxScreenBackground
import com.rexx.agent.ui.screens.CommandLibraryScreen
import com.rexx.agent.ui.screens.EmailVerificationScreen
import com.rexx.agent.ui.screens.ForgotPasswordScreen
import com.rexx.agent.ui.screens.HelpAboutScreen
import com.rexx.agent.ui.screens.HistoryScreen
import com.rexx.agent.ui.screens.HomeScreen
import com.rexx.agent.ui.screens.OnboardingScreen
import com.rexx.agent.ui.screens.PermissionsWizardScreen
import com.rexx.agent.ui.screens.PrivacyCentreScreen
import com.rexx.agent.ui.screens.RoutinesScreen
import com.rexx.agent.ui.screens.SettingsScreen
import com.rexx.agent.ui.screens.SignInScreen
import com.rexx.agent.ui.screens.SignUpScreen
import com.rexx.agent.ui.screens.SplashScreen

private data class TopLevelTab(
    val route: RexxRoute,
    val labelRes: Int,
    val kind: RexxNavTabKind
)

private val topLevelTabs = listOf(
    TopLevelTab(RexxRoute.Home, I18nR.string.nav_home, RexxNavTabKind.HOME),
    TopLevelTab(RexxRoute.CommandLibrary, I18nR.string.nav_library, RexxNavTabKind.COMMANDS),
    TopLevelTab(RexxRoute.Routines, I18nR.string.nav_routines, RexxNavTabKind.ROUTINES),
    TopLevelTab(RexxRoute.History, I18nR.string.nav_history, RexxNavTabKind.HISTORY),
    TopLevelTab(RexxRoute.Settings, I18nR.string.nav_settings, RexxNavTabKind.SETTINGS)
)

private val creativeTabItems = topLevelTabs.map { tab ->
    CreativeTabItem(
        id = tab.route::class.simpleName ?: tab.labelRes.toString(),
        labelRes = tab.labelRes,
        kind = tab.kind
    )
}

@Composable
fun RexxNavHost(
    viewModel: RexxAppViewModel,
    state: RexxUiState
) {
    val navController = rememberNavController()
    val context = androidx.compose.ui.platform.LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.showMessage("Permission granted. Tap the orb or repeat your command.")
        } else {
            viewModel.showMessage("Permission declined. You can continue using REXX in limited mode.")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startLiveListening()
        } else {
            viewModel.showMessage("Microphone permission denied. Tap any command chip to run without voice.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            navController.navigate(RexxRoute.CameraCapture)
        } else {
            viewModel.showMessage("Camera permission denied. Use 'Open camera' to launch your default Camera app.")
        }
    }

    val assistantRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshAssistantRoleStatus()
    }

    LaunchedEffect(state.pendingPermissionRequest) {
        val perm = state.pendingPermissionRequest ?: return@LaunchedEffect
        viewModel.consumePendingPermissionRequest()
        permissionLauncher.launch(perm)
    }

    LaunchedEffect(state.openCameraEvent) {
        if (!state.openCameraEvent) return@LaunchedEffect
        viewModel.consumeCameraEvent()
        val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (hasCam) {
            navController.navigate(RexxRoute.CameraCapture)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(state.openHistoryEvent) {
        if (!state.openHistoryEvent) return@LaunchedEffect
        viewModel.consumeHistoryEvent()
        navController.navigate(RexxRoute.History) {
            popUpTo<RexxRoute.Home> {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshLivePermissionStatuses(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val requestMicAndListen: () -> Unit = {
        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            viewModel.startLiveListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val showBottomBar = topLevelTabs.any { tab ->
        currentDest?.hasRoute(tab.route::class) == true
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    RexxScreenBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    val selectedIndex = topLevelTabs.indexOfFirst { tab ->
                        currentDest?.hasRoute(tab.route::class) == true
                    }.coerceAtLeast(0)
                    RexxCreativeBottomBar(
                        items = creativeTabItems,
                        selectedIndex = selectedIndex,
                        onSelect = { index ->
                            val tab = topLevelTabs[index]
                            navController.navigate(tab.route) {
                                popUpTo<RexxRoute.Home> {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                if (!state.isOnline) {
                    NoInternetBanner()
                }
                NavHost(
                    navController = navController,
                    startDestination = RexxRoute.Splash,
                    enterTransition = {
                        fadeIn(animationSpec = tween(220)) +
                            slideInVertically(animationSpec = tween(240), initialOffsetY = { it / 28 })
                    },
                    exitTransition = { fadeOut(animationSpec = tween(160)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(200)) },
                    popExitTransition = { fadeOut(animationSpec = tween(160)) }
                ) {
                    composable<RexxRoute.Splash> {
                        SplashScreen(
                            isStartupReady = state.isStartupReady,
                            onFinished = {
                                val next = when (
                                    com.rexx.agent.ui.resolveStartupDestination(
                                        isSignedIn = state.isSignedIn,
                                        onboardingCompleted = state.onboardingCompleted
                                    )
                                ) {
                                    com.rexx.agent.ui.StartupDestination.HOME -> RexxRoute.Home
                                    com.rexx.agent.ui.StartupDestination.ONBOARDING -> RexxRoute.Onboarding
                                }
                                navController.navigate(next) {
                                    popUpTo(RexxRoute.Splash) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable<RexxRoute.Onboarding> {
                        OnboardingScreen(
                            onContinueToAuth = { navController.navigate(RexxRoute.SignIn) }
                        )
                    }

                    composable<RexxRoute.SignIn> {
                        val activity = LocalContext.current as? android.app.Activity
                        val hasGrantedMic = state.permissions.any {
                            it.kind == com.rexx.agent.core.model.PermissionKind.MICROPHONE && it.granted
                        }
                        val navigateAfterAuth = {
                            val target = if (hasGrantedMic) RexxRoute.Home else RexxRoute.PermissionsWizard
                            navController.navigate(target) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                        SignInScreen(
                            backendStatus = state.cloudBackendStatus,
                            isBusy = state.authBusy,
                            authError = state.authError,
                            onClearError = viewModel::clearAuthError,
                            onSignInEmail = { email, password ->
                                viewModel.signInWithEmail(email, password) {
                                    navigateAfterAuth()
                                }
                            },
                            onSignInGoogle = {
                                if (activity != null) {
                                    viewModel.signInWithGoogle(activity) {
                                        navigateAfterAuth()
                                    }
                                }
                            },
                            onContinueOffline = {
                                viewModel.completeOnboarding()
                                navigateAfterAuth()
                            },
                            onGoToSignUp = { navController.navigate(RexxRoute.SignUp) },
                            onGoToForgot = { navController.navigate(RexxRoute.ForgotPassword) },
                            onBack = {
                                if (!navController.popBackStack()) {
                                    navController.navigate(RexxRoute.Onboarding) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            }
                        )
                    }

                    composable<RexxRoute.SignUp> {
                        SignUpScreen(
                            isBusy = state.authBusy,
                            authError = state.authError,
                            onClearError = viewModel::clearAuthError,
                            onSignUp = { name, email, password ->
                                viewModel.signUpWithEmail(name, email, password) {
                                    navController.navigate(RexxRoute.EmailVerification)
                                }
                            },
                            onBack = {
                                viewModel.clearAuthError()
                                navController.popBackStack()
                            }
                        )
                    }

                    composable<RexxRoute.ForgotPassword> {
                        ForgotPasswordScreen(
                            isBusy = state.authBusy,
                            authError = state.authError,
                            onClearError = viewModel::clearAuthError,
                            onSentReset = viewModel::sendPasswordReset,
                            onBack = {
                                viewModel.clearAuthError()
                                navController.popBackStack()
                            }
                        )
                    }

                    composable<RexxRoute.EmailVerification> {
                        EmailVerificationScreen(
                            email = state.userEmail,
                            isVerified = state.isEmailVerified,
                            onCheckVerified = {
                                viewModel.checkEmailVerification {
                                    viewModel.completeOnboarding()
                                    navController.navigate(RexxRoute.PermissionsWizard) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            },
                            onResendEmail = viewModel::resendEmailVerification,
                            onContinue = {
                                viewModel.completeOnboarding()
                                navController.navigate(RexxRoute.PermissionsWizard) {
                                    popUpTo(0) { inclusive = true }
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RexxRoute.PermissionsWizard> {
                        PermissionsWizardScreen(
                            permissions = state.permissions,
                            onTogglePermission = { kind ->
                                if (viewModel.requestDisclosureIfNeeded(kind)) {
                                    return@PermissionsWizardScreen
                                }
                                val runtimePerm = viewModel.getRuntimePermissionName(kind)
                                when {
                                    runtimePerm != null -> {
                                        val alreadyGranted = ContextCompat.checkSelfPermission(context, runtimePerm) ==
                                            PackageManager.PERMISSION_GRANTED
                                        if (alreadyGranted) {
                                            runCatching { context.startActivity(viewModel.getAppDetailsIntent()) }
                                        } else {
                                            permissionLauncher.launch(runtimePerm)
                                        }
                                    }
                                    else -> {
                                        val specialIntent = viewModel.getSpecialAccessIntent(kind, context.packageName)
                                        if (specialIntent != null) {
                                            runCatching { context.startActivity(specialIntent) }
                                                .onFailure { viewModel.showMessage("Open Android Settings to manage ${kind.title}.") }
                                        } else {
                                            runCatching { context.startActivity(viewModel.getAppDetailsIntent()) }
                                        }
                                    }
                                }
                            },
                            onContinueToHome = {
                                viewModel.completeOnboarding()
                                navController.navigate(RexxRoute.Home) {
                                    popUpTo(RexxRoute.PermissionsWizard) { inclusive = true }
                                }
                            },
                            onOpenAppInfo = {
                                runCatching { context.startActivity(viewModel.getAppDetailsIntent()) }
                            },
                            onOpenAccessibilitySettings = {
                                viewModel.getSpecialAccessIntent(
                                    com.rexx.agent.core.model.PermissionKind.ACCESSIBILITY,
                                    context.packageName
                                )?.let { intent ->
                                    runCatching { context.startActivity(intent) }
                                }
                            },
                            onBack = if (navController.previousBackStackEntry != null) {
                                { navController.popBackStack() }
                            } else null
                        )
                    }

                    composable<RexxRoute.Home> {
                        HomeScreen(
                            state = state,
                            onTapOrb = requestMicAndListen,
                            onQuickPhrase = { phrase -> viewModel.executeSpokenCommand(phrase) },
                            onSelectContact = viewModel::selectDisambiguatedContact,
                            onRexStop = viewModel::rexStop,
                            onReportAiReply = viewModel::reportCurrentAiReply,
                            onSelectLanguage = viewModel::setLanguage,
                            onOpenEmailDraft = viewModel::openPendingEmailInMailApp,
                            onSendEmailDraft = viewModel::confirmSendPendingEmail,
                            onDismissEmailDraft = viewModel::dismissPendingEmailDraft,
                            onClearAgentLogs = viewModel::clearAgentStepLogs,
                            onOpenCommands = {
                                navController.navigate(RexxRoute.CommandLibrary) {
                                    popUpTo<RexxRoute.Home> { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenPermissions = { navController.navigate(RexxRoute.PermissionsWizard) }
                        )
                    }

                    composable<RexxRoute.CameraCapture> {
                        CameraCaptureScreen(
                            onPhotoSaved = { message ->
                                viewModel.onCameraPhotoResult(message)
                                navController.popBackStack()
                            },
                            onClose = { navController.popBackStack() }
                        )
                    }

                    composable<RexxRoute.CommandLibrary> {
                        CommandLibraryScreen(
                            language = state.settings.primaryLanguage,
                            onSelectLanguage = viewModel::setLanguage,
                            onTryCommand = { phrase ->
                                viewModel.executeOrListen(phrase)
                                navController.navigate(RexxRoute.Home) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable<RexxRoute.Routines> {
                        RoutinesScreen(
                            routines = state.routines,
                            defaultLanguage = state.settings.primaryLanguage,
                            onUpsertRoutine = viewModel::upsertRoutine,
                            onToggleRoutine = viewModel::toggleRoutineEnabled,
                            onDeleteRoutine = viewModel::deleteRoutine,
                            onRunRoutine = { phrase ->
                                viewModel.executeOrListen(phrase)
                                navController.navigate(RexxRoute.Home) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable<RexxRoute.History> {
                        HistoryScreen(
                            items = state.history,
                            onReportAiItem = viewModel::reportHistoryItem,
                            onRunAgain = { phrase ->
                                viewModel.executeOrListen(phrase)
                                navController.navigate(RexxRoute.Home) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                }
                            },
                            onDeleteItem = viewModel::deleteHistoryItem,
                            onClearAll = viewModel::clearHistory
                        )
                    }

                    composable<RexxRoute.Settings> {
                        var showBatteryGuide by remember { mutableStateOf(false) }
                        SettingsScreen(
                            settings = state.settings,
                            lowEndFallbackActive = state.lowEndFallbackActive,
                            backendHealthSummary = state.backendHealthSummary,
                            isDefaultAssistant = state.isDefaultAssistant,
                            isSignedIn = state.isSignedIn,
                            userEmail = state.userEmail,
                            onSelectActivation = viewModel::setActivationMode,
                            onSelectLanguage = viewModel::setLanguage,
                            onSpeechRateChange = viewModel::setSpeechRate,
                            onSpeechPitchChange = viewModel::setSpeechPitch,
                            onSelectTheme = viewModel::setThemeMode,
                            onReduceMotionChange = viewModel::setReduceMotion,
                            onSelectQuality = viewModel::setVisualQualityMode,
                            onManualCityChange = viewModel::setManualCity,
                            onRefreshBackendHealth = viewModel::refreshBackendHealth,
                            onOpenSignIn = {
                                viewModel.clearAuthError()
                                navController.navigate(RexxRoute.SignIn)
                            },
                            onOpenDefaultAssistant = {
                                runCatching { assistantRoleLauncher.launch(viewModel.getDefaultAssistantIntent()) }
                                    .onFailure { viewModel.showMessage("Open Android Settings → Apps → Default apps → Digital assistant app → REXX.") }
                            },
                            onOpenBatteryGuide = { showBatteryGuide = true },
                            onOpenPermissions = { navController.navigate(RexxRoute.PermissionsWizard) },
                            onOpenPrivacyCentre = { navController.navigate(RexxRoute.PrivacyCentre) },
                            onOpenHelpAbout = { navController.navigate(RexxRoute.HelpAbout) }
                        )
                        if (showBatteryGuide) {
                            val guide = remember { viewModel.getCurrentOemBatteryGuide() }
                            val status = if (viewModel.isBatteryUnrestricted()) "Unrestricted" else "Optimized"
                            AlertDialog(
                                onDismissRequest = { showBatteryGuide = false },
                                title = { Text(guide.title) },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            "${guide.oemName} • Current mode: $status",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        guide.steps.forEachIndexed { idx, step ->
                                            Text("${idx + 1}. $step", style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            guide.note,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = RexxThemeDefaults.colors.textSecondary
                                        )
                                    }
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            showBatteryGuide = false
                                            runCatching { context.startActivity(viewModel.getBestOemBatteryIntent()) }
                                                .onFailure {
                                                    runCatching { context.startActivity(viewModel.getBatteryOptimizationIntent()) }
                                                }
                                        }
                                    ) {
                                        Text("Open OEM Settings")
                                    }
                                },
                                dismissButton = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(
                                            onClick = {
                                                showBatteryGuide = false
                                                runCatching { context.startActivity(viewModel.getAppDetailsIntent()) }
                                            }
                                        ) { Text("App Info") }
                                        TextButton(onClick = { showBatteryGuide = false }) { Text("Close") }
                                    }
                                }
                            )
                        }
                    }

                    composable<RexxRoute.PrivacyCentre> {
                        val activity = LocalContext.current as? android.app.Activity
                        PrivacyCentreScreen(
                            permissions = state.permissions,
                            userEmail = state.userEmail,
                            isSignedIn = state.isSignedIn,
                            authProviderId = state.authProviderId,
                            requiresReauthForDeletion = state.requiresReauthForDeletion,
                            exportedJsonPreview = state.exportedJsonPreview,
                            onExportData = viewModel::exportUserDataJson,
                            onDismissExport = viewModel::dismissExportPreview,
                            onDeleteAccount = {
                                viewModel.deleteAccountAndData {
                                    navController.navigate(RexxRoute.Onboarding) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            },
                            onReauthAndDelete = { password ->
                                viewModel.reauthenticateAndDelete(password) {
                                    navController.navigate(RexxRoute.Onboarding) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            },
                            onReauthGoogleAndDelete = {
                                if (activity != null) {
                                    viewModel.reauthenticateWithGoogleAndDelete(activity) {
                                        navController.navigate(RexxRoute.Onboarding) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                }
                            },
                            onDismissReauth = viewModel::dismissReauthPrompt,
                            onSignOut = {
                                viewModel.signOut()
                                navController.navigate(RexxRoute.SignIn) {
                                    popUpTo(0) { inclusive = true }
                                }
                            },
                            onOpenPermissions = { navController.navigate(RexxRoute.PermissionsWizard) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RexxRoute.HelpAbout> {
                        HelpAboutScreen(
                            autonomousAgentEnabled = state.autonomousAgentEnabled,
                            onSubmitFeedback = { feedbackText ->
                                val report = "REXX Feedback (${state.flavorLabel}, Android ${android.os.Build.VERSION.RELEASE}):\n\n$feedbackText"
                                val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_SUBJECT, "REXX App Feedback")
                                    putExtra(android.content.Intent.EXTRA_TEXT, report)
                                }
                                val opened = runCatching {
                                    context.startActivity(android.content.Intent.createChooser(share, "Send REXX feedback"))
                                }.onFailure {
                                    viewModel.showMessage("No email or sharing app available to send feedback.")
                                }.isSuccess
                                opened
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    state.pendingDisclosure?.let { kind ->
        ProminentDisclosureDialog(
            kind = kind,
            autonomousAgentEnabled = state.autonomousAgentEnabled,
            onAccept = {
                viewModel.acceptDisclosure(kind)
                viewModel.getSpecialAccessIntent(kind, context.packageName)?.let { intent ->
                    runCatching { context.startActivity(intent) }
                }
            },
            onDecline = viewModel::dismissDisclosure
        )
    }

    if (state.pendingClearHistoryConfirm) {
        ConfirmDeleteDialog(
            title = "Clear all history?",
            message = "This permanently deletes all ${state.history.size} history entries from this device.",
            onConfirm = viewModel::confirmClearHistory,
            onDismiss = viewModel::dismissClearHistoryConfirm
        )
    }
}
