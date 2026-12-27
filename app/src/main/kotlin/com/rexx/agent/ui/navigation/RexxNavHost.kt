package com.rexx.agent.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.core.content.ContextCompat
import com.rexx.agent.feature.commands.CameraCaptureScreen
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.rexx.agent.ui.components.ProminentDisclosureDialog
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
    val icon: ImageVector
)

private val topLevelTabs = listOf(
    TopLevelTab(RexxRoute.Home, I18nR.string.nav_home, Icons.Rounded.Home),
    TopLevelTab(RexxRoute.CommandLibrary, I18nR.string.nav_library, Icons.AutoMirrored.Rounded.MenuBook),
    TopLevelTab(RexxRoute.Routines, I18nR.string.nav_routines, Icons.Rounded.AutoAwesome),
    TopLevelTab(RexxRoute.History, I18nR.string.nav_history, Icons.Rounded.History),
    TopLevelTab(RexxRoute.Settings, I18nR.string.nav_settings, Icons.Rounded.Settings)
)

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

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshLivePermissionStatuses()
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
                    NavigationBar(
                        containerColor = RexxThemeDefaults.colors.neuSurface
                    ) {
                        topLevelTabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                NavHost(
                    navController = navController,
                    startDestination = RexxRoute.Splash
                ) {
                    composable<RexxRoute.Splash> {
                        SplashScreen(
                            onFinished = {
                                navController.navigate(RexxRoute.Onboarding) {
                                    popUpTo(RexxRoute.Splash) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable<RexxRoute.Onboarding> {
                        OnboardingScreen(
                            selectedLanguage = state.settings.primaryLanguage,
                            onSelectLanguage = viewModel::setLanguage,
                            onContinueToAuth = { navController.navigate(RexxRoute.SignIn) },
                            onSkipToHome = {
                                navController.navigate(RexxRoute.Home) {
                                    popUpTo(RexxRoute.Onboarding) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable<RexxRoute.SignIn> {
                        val activity = LocalContext.current as? android.app.Activity
                        SignInScreen(
                            backendStatus = state.cloudBackendStatus,
                            isBusy = state.authBusy,
                            authError = state.authError,
                            onClearError = viewModel::clearAuthError,
                            onSignInEmail = { email, password ->
                                viewModel.signInWithEmail(email, password) {
                                    navController.navigate(RexxRoute.PermissionsWizard) {
                                        popUpTo(RexxRoute.Onboarding) { inclusive = true }
                                    }
                                }
                            },
                            onSignInGoogle = {
                                if (activity != null) {
                                    viewModel.signInWithGoogle(activity) {
                                        navController.navigate(RexxRoute.PermissionsWizard) {
                                            popUpTo(RexxRoute.Onboarding) { inclusive = true }
                                        }
                                    }
                                }
                            },
                            onContinueOffline = {
                                navController.navigate(RexxRoute.PermissionsWizard) {
                                    popUpTo(RexxRoute.Onboarding) { inclusive = true }
                                }
                            },
                            onGoToSignUp = { navController.navigate(RexxRoute.SignUp) },
                            onGoToForgot = { navController.navigate(RexxRoute.ForgotPassword) },
                            onBack = { navController.popBackStack() }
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
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RexxRoute.ForgotPassword> {
                        ForgotPasswordScreen(
                            isBusy = state.authBusy,
                            authError = state.authError,
                            onSentReset = viewModel::sendPasswordReset,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RexxRoute.EmailVerification> {
                        EmailVerificationScreen(
                            email = state.userEmail,
                            isVerified = state.isEmailVerified,
                            onCheckVerified = {
                                viewModel.checkEmailVerification {
                                    navController.navigate(RexxRoute.PermissionsWizard) {
                                        popUpTo(RexxRoute.Onboarding) { inclusive = true }
                                    }
                                }
                            },
                            onResendEmail = viewModel::resendEmailVerification,
                            onContinue = {
                                navController.navigate(RexxRoute.PermissionsWizard) {
                                    popUpTo(RexxRoute.Onboarding) { inclusive = true }
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RexxRoute.PermissionsWizard> {
                        PermissionsWizardScreen(
                            permissions = state.permissions,
                            onTogglePermission = viewModel::requestSamplePermissionToggle,
                            onContinueToHome = {
                                navController.navigate(RexxRoute.Home) {
                                    popUpTo(RexxRoute.PermissionsWizard) { inclusive = true }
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
                            onSelectPreviewState = viewModel::setAssistantPreviewState,
                            onQuickPhrase = { phrase -> viewModel.executeSpokenCommand(phrase) },
                            onSelectContact = viewModel::selectDisambiguatedContact,
                            onRexStop = viewModel::rexStop,
                            onReportAiReply = viewModel::reportCurrentAiReply,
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
                                viewModel.runSampleVoiceCycle(phrase)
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
                            onDeleteRoutine = viewModel::deleteRoutine
                        )
                    }

                    composable<RexxRoute.History> {
                        HistoryScreen(
                            items = state.history,
                            onReportAiItem = viewModel::reportHistoryItem,
                            onClearAll = viewModel::clearHistory
                        )
                    }

                    composable<RexxRoute.Settings> {
                        SettingsScreen(
                            settings = state.settings,
                            languagePacks = state.languagePacks,
                            lowEndFallbackActive = state.lowEndFallbackActive,
                            onSelectActivation = viewModel::setActivationMode,
                            onSelectLanguage = viewModel::setLanguage,
                            onSpeechRateChange = viewModel::setSpeechRate,
                            onSpeechPitchChange = viewModel::setSpeechPitch,
                            onSelectTheme = viewModel::setThemeMode,
                            onReduceMotionChange = viewModel::setReduceMotion,
                            onSelectQuality = viewModel::setVisualQualityMode,
                            onManualCityChange = viewModel::setManualCity,
                            onDownloadLanguagePack = { lang ->
                                viewModel.simulateLanguagePackDownload(lang)
                                runCatching { context.startActivity(viewModel.getInstallVoicePackIntent()) }
                            },
                            onOpenBatteryGuide = {
                                val status = if (viewModel.isBatteryUnrestricted()) "Unrestricted" else "Optimized"
                                viewModel.showMessage("Battery mode: $status. Select REXX → Unrestricted for wake word reliability.")
                                runCatching { context.startActivity(viewModel.getBatteryOptimizationIntent()) }
                            },
                            onOpenPermissions = { navController.navigate(RexxRoute.PermissionsWizard) },
                            onOpenPrivacyCentre = { navController.navigate(RexxRoute.PrivacyCentre) },
                            onOpenHelpAbout = { navController.navigate(RexxRoute.HelpAbout) }
                        )
                    }

                    composable<RexxRoute.PrivacyCentre> {
                        PrivacyCentreScreen(
                            permissions = state.permissions,
                            userEmail = state.userEmail,
                            isSignedIn = state.isSignedIn,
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
                            onDismissReauth = viewModel::dismissReauthPrompt,
                            onSignOut = {
                                viewModel.signOut()
                                navController.navigate(RexxRoute.SignIn)
                            },
                            onOpenPermissions = { navController.navigate(RexxRoute.PermissionsWizard) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RexxRoute.HelpAbout> {
                        HelpAboutScreen(
                            onSubmitFeedback = {
                                viewModel.showMessage("Feedback queued locally (preview).")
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
            onAccept = {
                viewModel.acceptDisclosure(kind)
                viewModel.getSpecialAccessIntent(kind)?.let { intent ->
                    runCatching { context.startActivity(intent) }
                }
            },
            onDecline = viewModel::dismissDisclosure
        )
    }
}
