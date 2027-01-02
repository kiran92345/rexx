package com.rexx.agent.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rexx.agent.BuildConfig
import com.rexx.agent.agent.AgentRunner
import com.rexx.agent.agent.AgentStepLog
import com.rexx.agent.core.data.AccountDeletionCoordinator
import com.rexx.agent.core.data.AuthOutcome
import com.rexx.agent.core.data.AuthRepository
import com.rexx.agent.core.data.CloudBackendStatus
import com.rexx.agent.core.data.CloudSyncRepository
import com.rexx.agent.core.data.CrashReporter
import com.rexx.agent.core.data.DataExportSnapshot
import com.rexx.agent.core.data.FirebaseConfigDiagnostics
import com.rexx.agent.core.data.HistoryDao
import com.rexx.agent.core.data.NetworkMonitor
import com.rexx.agent.core.data.RoutineDao
import com.rexx.agent.core.data.UserSettingsStore
import com.rexx.agent.core.data.toEntity
import com.rexx.agent.core.data.toModel
import com.rexx.agent.core.model.ActivationMode
import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.AssistantState
import com.rexx.agent.core.model.CommandCatalog
import com.rexx.agent.core.model.CommandSource
import com.rexx.agent.core.model.HistoryItem
import com.rexx.agent.core.model.PermissionItemState
import com.rexx.agent.core.model.PermissionKind
import com.rexx.agent.core.model.Routine
import com.rexx.agent.core.model.RoutineStep
import com.rexx.agent.core.model.SampleDataValidators
import com.rexx.agent.core.model.ThemeMode
import com.rexx.agent.core.model.UserSettings
import com.rexx.agent.core.model.VisualQualityMode
import com.rexx.agent.core.rules.ContactCandidate
import com.rexx.agent.core.rules.RexxCommand
import com.rexx.agent.core.rules.RuleEngine
import com.rexx.agent.feature.activation.AssistantOverlayAction
import com.rexx.agent.feature.activation.AssistantRoleHelper
import com.rexx.agent.feature.activation.BatteryGuideHelper
import com.rexx.agent.feature.activation.FollowUpPolicy
import com.rexx.agent.feature.activation.LockScreenActionDecision
import com.rexx.agent.feature.activation.LockScreenActionPolicy
import com.rexx.agent.feature.activation.OemBatteryGuideInfo
import com.rexx.agent.feature.activation.RexxLiveAssistantBus
import com.rexx.agent.feature.activation.WakeWordEngine
import com.rexx.agent.feature.ai.AiProxyResult
import com.rexx.agent.feature.ai.EmailDraft
import com.rexx.agent.feature.ai.GeminiProxyClient
import com.rexx.agent.feature.ai.RoutineMatcher
import com.rexx.agent.feature.automation.AutomationBridge
import com.rexx.agent.feature.commands.ExecutionOutcome
import com.rexx.agent.feature.commands.PendingContactAction
import com.rexx.agent.feature.commands.SafeCommandExecutor
import com.rexx.agent.feature.voice.CloudRecordResult
import com.rexx.agent.feature.voice.CloudVoiceRecorder
import com.rexx.agent.feature.voice.SpeechEvent
import com.rexx.agent.feature.voice.SpeechRecognizerController
import com.rexx.agent.feature.voice.TtsSpeaker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject

enum class StartupDestination { HOME, ONBOARDING }

internal fun resolveStartupDestination(
    isSignedIn: Boolean,
    onboardingCompleted: Boolean
): StartupDestination = if (isSignedIn || onboardingCompleted) {
    StartupDestination.HOME
} else {
    StartupDestination.ONBOARDING
}

data class RexxUiState(
    val settings: UserSettings = CommandCatalog.defaultSettings,
    val permissions: List<PermissionItemState> = CommandCatalog.initialPermissions(),
    val routines: List<Routine> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    val assistantState: AssistantState = AssistantState.IDLE,
    val liveTranscript: String = "",
    val lastCommandPhrase: String = "",
    val voiceAmplitude: Float = 0f,
    val followUpActive: Boolean = false,
    val isLockedScreenMode: Boolean = false,
    val isDefaultAssistant: Boolean = false,
    val flavorLabel: String = if (BuildConfig.AUTONOMOUS_AGENT_ENABLED) "Personal Agent" else "Play Safe",
    val autonomousAgentEnabled: Boolean = BuildConfig.AUTONOMOUS_AGENT_ENABLED,
    val agentStepLogs: List<AgentStepLog> = emptyList(),
    val pendingEmailDraft: EmailDraft? = null,
    val pendingEmailRecipient: String? = null,
    val lastReply: String = CommandCatalog.defaultSettings.primaryLanguage.sampleGreeting,
    val lastReplyFromAi: Boolean = false,
    val lastReplyReported: Boolean = false,
    val lowEndFallbackActive: Boolean = false,
    val cloudBackendStatus: CloudBackendStatus = CloudBackendStatus.NOT_CONFIGURED,
    val userUid: String? = null,
    val userEmail: String = "Not signed in",
    val authProviderId: String = "password",
    val isOnline: Boolean = true,
    val backendHealthSummary: String = "Checking gateway…",
    val isSignedIn: Boolean = false,
    val isEmailVerified: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val isAuthResolved: Boolean = false,
    val isOnboardingLoaded: Boolean = false,
    val authBusy: Boolean = false,
    val authError: String? = null,
    val requiresReauthForDeletion: Boolean = false,
    val exportedJsonPreview: String? = null,
    val pendingDisclosure: PermissionKind? = null,
    val pendingPermissionRequest: String? = null,
    val disambiguationPrompt: String? = null,
    val disambiguationOptions: List<ContactCandidate> = emptyList(),
    val pendingContactAction: PendingContactAction? = null,
    val openCameraEvent: Boolean = false,
    val openHistoryEvent: Boolean = false,
    val pendingClearHistoryConfirm: Boolean = false,
    val snackbarMessage: String? = null
) {
    val isStartupReady: Boolean get() = isAuthResolved && isOnboardingLoaded
}

@HiltViewModel
class RexxAppViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val cloudSyncRepository: CloudSyncRepository,
    private val settingsStore: UserSettingsStore,
    private val historyDao: HistoryDao,
    private val routineDao: RoutineDao,
    private val accountDeletionCoordinator: AccountDeletionCoordinator,
    private val crashReporter: CrashReporter,
    private val speechController: SpeechRecognizerController,
    private val ttsSpeaker: TtsSpeaker,
    private val commandExecutor: SafeCommandExecutor,
    private val automationBridge: AutomationBridge,
    private val batteryGuideHelper: BatteryGuideHelper,
    private val assistantRoleHelper: AssistantRoleHelper,
    private val agentRunner: AgentRunner,
    private val wakeWordEngine: WakeWordEngine,
    private val geminiProxyClient: GeminiProxyClient,
    private val networkMonitor: NetworkMonitor,
    private val json: Json
) : ViewModel() {

    private val initialAuthUser = runCatching { authRepository.currentUser }.getOrNull()

    private val _uiState = MutableStateFlow(
        RexxUiState(
            cloudBackendStatus = authRepository.backendStatus,
            userUid = initialAuthUser?.uid,
            userEmail = initialAuthUser?.email ?: "Not signed in",
            authProviderId = initialAuthUser?.providerId ?: "password",
            isSignedIn = initialAuthUser != null,
            isEmailVerified = initialAuthUser?.isEmailVerified ?: false
        )
    )
    val uiState: StateFlow<RexxUiState> = _uiState.asStateFlow()

    private var simulationJob: Job? = null
    private var followUpTurnCount: Int = 0
    private val cloudVoiceRecorder = CloudVoiceRecorder()
    private val _unlockRequestEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val unlockRequestEvents: SharedFlow<Unit> = _unlockRequestEvents.asSharedFlow()

    init {
        observeLocalAndAuth()
        observeOverlayBusActions()
        refreshAssistantRoleStatus()
    }

    private fun observeLocalAndAuth() {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { saved ->
                _uiState.update { current ->
                    val isDefaultGreeting = current.lastReply.isBlank() ||
                        AppLanguage.entries.any { it.sampleGreeting == current.lastReply }
                    current.copy(
                        settings = saved,
                        lastReply = if (current.assistantState == AssistantState.IDLE && isDefaultGreeting) {
                            saved.primaryLanguage.sampleGreeting
                        } else {
                            current.lastReply
                        }
                    )
                }
                crashReporter.setDiagnosticKey("language_tag", saved.primaryLanguage.tag)
                crashReporter.setDiagnosticKey("activation_mode", saved.activationMode.name)
            }
        }
        viewModelScope.launch {
            routineDao.observeAll().collect { entities ->
                _uiState.update { it.copy(routines = entities.map { e -> e.toModel(json) }) }
            }
        }
        viewModelScope.launch {
            historyDao.observeAll().collect { entities ->
                _uiState.update { it.copy(history = entities.map { e -> e.toModel() }) }
            }
        }
        viewModelScope.launch {
            settingsStore.onboardingCompletedFlow.collect { done ->
                _uiState.update {
                    it.copy(
                        onboardingCompleted = done,
                        isOnboardingLoaded = true
                    )
                }
            }
        }
        viewModelScope.launch {
            authRepository.observeAuthState().collect { user ->
                _uiState.update {
                    it.copy(
                        cloudBackendStatus = authRepository.backendStatus,
                        userUid = user?.uid,
                        userEmail = user?.email ?: "Not signed in",
                        authProviderId = user?.providerId ?: "password",
                        isSignedIn = user != null,
                        isEmailVerified = user?.isEmailVerified ?: false,
                        isAuthResolved = true
                    )
                }
            }
        }
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
                crashReporter.setDiagnosticKey("online", online.toString())
                if (online) refreshBackendHealth()
            }
        }
        viewModelScope.launch {
            agentRunner.stepLogs.collect { logs ->
                _uiState.update { it.copy(agentStepLogs = logs) }
            }
        }
        viewModelScope.launch {
            cloudVoiceRecorder.amplitude.collect { amp ->
                _uiState.update { it.copy(voiceAmplitude = amp) }
                RexxLiveAssistantBus.updateAmplitude(amp)
            }
        }
        viewModelScope.launch {
            _uiState.collect { st ->
                RexxLiveAssistantBus.updateState(
                    assistantState = st.assistantState,
                    amplitude = st.voiceAmplitude,
                    statusLabel = st.lastReply.take(72),
                    followUpActive = st.followUpActive,
                    isLockedScreen = st.isLockedScreenMode
                )
            }
        }
        viewModelScope.launch {
            speechController.events.collect { event ->
                when (event) {
                    SpeechEvent.Listening -> _uiState.update {
                        it.copy(assistantState = AssistantState.LISTENING, lastReply = "Listening…")
                    }
                    is SpeechEvent.Partial -> _uiState.update {
                        it.copy(assistantState = AssistantState.LISTENING, liveTranscript = event.text)
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun persistSettings(updated: UserSettings) {
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch {
            settingsStore.saveSettings(updated)
            val uid = _uiState.value.userUid
            if (uid != null && authRepository.backendStatus == CloudBackendStatus.CONNECTED) {
                cloudSyncRepository.pushSettings(uid, updated)
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        val updated = _uiState.value.settings.copy(primaryLanguage = language)
        _uiState.update {
            it.copy(
                lastReply = if (it.assistantState == AssistantState.IDLE) {
                    language.sampleGreeting
                } else {
                    it.lastReply
                }
            )
        }
        persistSettings(updated)
    }

    fun setActivationMode(mode: ActivationMode) {
        persistSettings(_uiState.value.settings.copy(activationMode = mode))
        when (mode) {
            ActivationMode.FLOATING_BUTTON -> {
                if (batteryGuideHelper.canDrawOverlays()) {
                    batteryGuideHelper.startFloatingButton()
                } else {
                    _uiState.update {
                        it.copy(snackbarMessage = "Grant 'Display over other apps' in Permission Setup for the floating button.")
                    }
                }
            }
            ActivationMode.WAKE_WORD -> {
                batteryGuideHelper.stopFloatingButton()
                if (!wakeWordEngine.isModelAvailable) {
                    _uiState.update {
                        it.copy(snackbarMessage = "Wake word weights are gated pending commercial licensing. Use Push-to-Talk or Floating Button.")
                    }
                }
            }
            ActivationMode.BOTH -> {
                if (batteryGuideHelper.canDrawOverlays()) {
                    batteryGuideHelper.startFloatingButton()
                }
                if (!wakeWordEngine.isModelAvailable) {
                    _uiState.update {
                        it.copy(snackbarMessage = "Floating button active; wake word awaits commercially cleared weights.")
                    }
                }
            }
        }
    }

    private fun observeOverlayBusActions() {
        viewModelScope.launch {
            RexxLiveAssistantBus.actions.collect { action ->
                when (action) {
                    AssistantOverlayAction.ToggleListening -> {
                        if (_uiState.value.assistantState == AssistantState.LISTENING) {
                            rexStop()
                        } else {
                            startLiveListening()
                        }
                    }
                    AssistantOverlayAction.StopAll -> rexStop()
                    AssistantOverlayAction.RequestUnlock -> _unlockRequestEvents.tryEmit(Unit)
                    AssistantOverlayAction.DismissOverlay -> Unit
                }
            }
        }
    }

    fun getBatteryOptimizationIntent() = batteryGuideHelper.buildBatteryOptimizationSettingsIntent()
    fun getBestOemBatteryIntent() = batteryGuideHelper.buildBestOemBatteryIntent()
    fun getAppDetailsIntent() = batteryGuideHelper.buildAppDetailsSettingsIntent()
    fun getCurrentOemBatteryGuide(): OemBatteryGuideInfo = batteryGuideHelper.currentOemGuide()
    fun isBatteryUnrestricted(): Boolean = batteryGuideHelper.isIgnoringBatteryOptimizations()
    fun getDefaultAssistantIntent() = assistantRoleHelper.buildRequestAssistantRoleIntent()
    fun refreshAssistantRoleStatus() {
        _uiState.update { it.copy(isDefaultAssistant = assistantRoleHelper.isDefaultAssistant()) }
    }
    fun updateLockScreenState(isLocked: Boolean) {
        _uiState.update { it.copy(isLockedScreenMode = isLocked) }
    }

    fun setSpeechRate(rate: Float) =
        persistSettings(_uiState.value.settings.copy(speechRate = rate.coerceIn(0.6f, 1.8f)))

    fun setSpeechPitch(pitch: Float) =
        persistSettings(_uiState.value.settings.copy(speechPitch = pitch.coerceIn(0.7f, 1.5f)))

    fun setThemeMode(mode: ThemeMode) =
        persistSettings(_uiState.value.settings.copy(themeMode = mode))

    fun setReduceMotion(enabled: Boolean) =
        persistSettings(_uiState.value.settings.copy(reduceMotion = enabled))

    fun setVisualQualityMode(mode: VisualQualityMode) {
        _uiState.update { it.copy(lowEndFallbackActive = mode == VisualQualityMode.LITE) }
        persistSettings(_uiState.value.settings.copy(visualQualityMode = mode))
    }

    fun setManualCity(city: String) =
        persistSettings(_uiState.value.settings.copy(manualCity = city))

    fun activateLowEndFallback() {
        _uiState.update {
            if (it.lowEndFallbackActive) it
            else it.copy(
                lowEndFallbackActive = true,
                snackbarMessage = "Switched to smooth static texture to keep 60 fps."
            )
        }
    }

    fun requestDisclosureIfNeeded(kind: PermissionKind): Boolean {
        val current = _uiState.value.permissions.firstOrNull { it.kind == kind } ?: return false
        if (!current.granted && kind.requiresDisclosure && !current.disclosureAccepted) {
            _uiState.update { it.copy(pendingDisclosure = kind) }
            return true
        }
        return false
    }

    fun getRuntimePermissionName(kind: PermissionKind): String? = when (kind) {
        PermissionKind.MICROPHONE -> Manifest.permission.RECORD_AUDIO
        PermissionKind.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.POST_NOTIFICATIONS
        } else null
        PermissionKind.CONTACTS -> Manifest.permission.READ_CONTACTS
        PermissionKind.CAMERA -> Manifest.permission.CAMERA
        PermissionKind.LOCATION -> Manifest.permission.ACCESS_COARSE_LOCATION
        else -> null
    }

    fun refreshLivePermissionStatuses(context: Context? = null) {
        val a11y = automationBridge.isAccessibilityEnabled()
        val notifAccess = automationBridge.isNotificationListenerEnabled()
        val overlay = batteryGuideHelper.canDrawOverlays()
        _uiState.update { state ->
            state.copy(
                permissions = state.permissions.map { item ->
                    val liveGranted = when (item.kind) {
                        PermissionKind.ACCESSIBILITY -> a11y
                        PermissionKind.NOTIFICATION_ACCESS -> notifAccess
                        PermissionKind.OVERLAY -> overlay
                        PermissionKind.WRITE_SETTINGS -> context?.let { Settings.System.canWrite(it) } ?: item.granted
                        PermissionKind.MICROPHONE -> context?.let {
                            ContextCompat.checkSelfPermission(it, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        } ?: item.granted
                        PermissionKind.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            context?.let {
                                ContextCompat.checkSelfPermission(it, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                            } ?: item.granted
                        } else true
                        PermissionKind.CONTACTS -> context?.let {
                            ContextCompat.checkSelfPermission(it, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
                        } ?: item.granted
                        PermissionKind.CAMERA -> context?.let {
                            ContextCompat.checkSelfPermission(it, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        } ?: item.granted
                        PermissionKind.LOCATION -> context?.let {
                            ContextCompat.checkSelfPermission(it, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        } ?: item.granted
                    }
                    item.copy(granted = liveGranted)
                }
            )
        }
    }

    fun getSpecialAccessIntent(kind: PermissionKind, packageName: String? = null): Intent? = when (kind) {
        PermissionKind.ACCESSIBILITY -> automationBridge.buildAccessibilitySettingsIntent()
        PermissionKind.NOTIFICATION_ACCESS -> automationBridge.buildNotificationAccessSettingsIntent()
        PermissionKind.OVERLAY -> batteryGuideHelper.buildOverlaySettingsIntent()
        PermissionKind.WRITE_SETTINGS -> Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${packageName.orEmpty()}")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        else -> null
    }

    fun acceptDisclosure(kind: PermissionKind) {
        _uiState.update { state ->
            state.copy(
                pendingDisclosure = null,
                permissions = state.permissions.map { item ->
                    if (item.kind == kind) item.copy(disclosureAccepted = true) else item
                }
            )
        }
    }

    fun dismissDisclosure() {
        _uiState.update {
            it.copy(
                pendingDisclosure = null,
                snackbarMessage = "Declined. REXX continues in limited mode."
            )
        }
    }

    fun signInWithEmail(email: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            when (val res = authRepository.signInWithEmail(email, password)) {
                is AuthOutcome.Success -> {
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            userUid = res.value.uid,
                            userEmail = res.value.email,
                            authProviderId = res.value.providerId,
                            isSignedIn = true,
                            isEmailVerified = res.value.isEmailVerified,
                            onboardingCompleted = true,
                            isAuthResolved = true
                        )
                    }
                    settingsStore.setOnboardingCompleted(true)
                    onSuccess()
                }
                AuthOutcome.NotConfigured -> {
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            authError = "Cloud sign-in isn't available in this build. You can continue offline on this device."
                        )
                    }
                }
                is AuthOutcome.Error -> {
                    _uiState.update { it.copy(authBusy = false, authError = res.message) }
                }
            }
        }
    }

    fun signUpWithEmail(name: String, email: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            when (val res = authRepository.signUpWithEmail(name, email, password)) {
                is AuthOutcome.Success -> {
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            userUid = res.value.uid,
                            userEmail = res.value.email,
                            authProviderId = res.value.providerId,
                            isSignedIn = true,
                            isEmailVerified = res.value.isEmailVerified,
                            onboardingCompleted = true,
                            isAuthResolved = true,
                            snackbarMessage = "Verification email sent."
                        )
                    }
                    settingsStore.setOnboardingCompleted(true)
                    onSuccess()
                }
                AuthOutcome.NotConfigured -> {
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            authError = "Account creation isn't available in this build. Continue offline to use REXX on this device."
                        )
                    }
                }
                is AuthOutcome.Error -> {
                    _uiState.update { it.copy(authBusy = false, authError = res.message) }
                }
            }
        }
    }

    fun signInWithGoogle(activity: Activity, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            when (val res = authRepository.signInWithGoogle(activity, BuildConfig.GOOGLE_WEB_CLIENT_ID)) {
                is AuthOutcome.Success -> {
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            userUid = res.value.uid,
                            userEmail = res.value.email,
                            authProviderId = res.value.providerId,
                            isSignedIn = true,
                            isEmailVerified = res.value.isEmailVerified,
                            onboardingCompleted = true,
                            isAuthResolved = true
                        )
                    }
                    settingsStore.setOnboardingCompleted(true)
                    onSuccess()
                }
                AuthOutcome.NotConfigured -> {
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            authError = "Google sign-in isn't available in this build. You can continue offline on this device."
                        )
                    }
                }
                is AuthOutcome.Error -> {
                    _uiState.update { it.copy(authBusy = false, authError = res.message) }
                }
            }
        }
    }

    fun completeOnboarding() {
        _uiState.update { it.copy(onboardingCompleted = true, isOnboardingLoaded = true) }
        viewModelScope.launch {
            settingsStore.setOnboardingCompleted(true)
        }
    }

    fun sendPasswordReset(email: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            when (val res = authRepository.sendPasswordReset(email)) {
                is AuthOutcome.Success -> _uiState.update {
                    it.copy(authBusy = false, snackbarMessage = "Password reset email sent to $email.")
                }
                AuthOutcome.NotConfigured -> _uiState.update {
                    it.copy(
                        authBusy = false,
                        authError = "Password reset isn't available in this build."
                    )
                }
                is AuthOutcome.Error -> _uiState.update {
                    it.copy(authBusy = false, authError = res.message)
                }
            }
        }
    }

    fun checkEmailVerification(onVerified: () -> Unit) {
        viewModelScope.launch {
            when (val res = authRepository.reloadAndCheckVerified()) {
                is AuthOutcome.Success -> {
                    if (res.value) {
                        _uiState.update { it.copy(isEmailVerified = true, snackbarMessage = "Email verified!") }
                        onVerified()
                    } else {
                        _uiState.update { it.copy(snackbarMessage = "Not verified yet. Open the link in your inbox and retry.") }
                    }
                }
                AuthOutcome.NotConfigured -> {
                    _uiState.update { it.copy(snackbarMessage = "Firebase is not configured yet.") }
                }
                is AuthOutcome.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun resendEmailVerification() {
        viewModelScope.launch {
            when (val res = authRepository.sendEmailVerification()) {
                is AuthOutcome.Success -> _uiState.update { it.copy(snackbarMessage = "Verification email resent.") }
                AuthOutcome.NotConfigured -> _uiState.update { it.copy(snackbarMessage = "Firebase is not configured yet.") }
                is AuthOutcome.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
            settingsStore.setOnboardingCompleted(false)
            _uiState.update {
                it.copy(
                    isSignedIn = false,
                    userUid = null,
                    userEmail = "Not signed in",
                    isEmailVerified = false,
                    onboardingCompleted = false,
                    snackbarMessage = "Signed out."
                )
            }
        }
    }

    fun reauthenticateAndDelete(password: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            when (val reauth = authRepository.reauthenticateWithPassword(password)) {
                is AuthOutcome.Error -> {
                    _uiState.update { it.copy(snackbarMessage = reauth.message) }
                    return@launch
                }
                AuthOutcome.NotConfigured, is AuthOutcome.Success -> Unit
            }
            deleteAccountAndData(onDeleted)
        }
    }

    fun reauthenticateWithGoogleAndDelete(activity: Activity, onDeleted: () -> Unit) {
        viewModelScope.launch {
            when (val reauth = authRepository.reauthenticateWithGoogle(activity, BuildConfig.GOOGLE_WEB_CLIENT_ID)) {
                is AuthOutcome.Error -> {
                    _uiState.update { it.copy(snackbarMessage = reauth.message) }
                    return@launch
                }
                AuthOutcome.NotConfigured, is AuthOutcome.Success -> Unit
            }
            deleteAccountAndData(onDeleted)
        }
    }

    fun deleteAccountAndData(onDeleted: () -> Unit) {
        viewModelScope.launch {
            when (val res = accountDeletionCoordinator.deleteAccountAndData()) {
                is AuthOutcome.Success -> {
                    _uiState.update {
                        RexxUiState(
                            cloudBackendStatus = authRepository.backendStatus,
                            isAuthResolved = true,
                            isOnboardingLoaded = true,
                            onboardingCompleted = false,
                            snackbarMessage = "Account and local data deleted."
                        )
                    }
                    onDeleted()
                }
                is AuthOutcome.Error -> {
                    _uiState.update {
                        it.copy(
                            requiresReauthForDeletion = res.requiresReauth,
                            snackbarMessage = res.message
                        )
                    }
                }
                AuthOutcome.NotConfigured -> {
                    accountDeletionCoordinator.clearLocalOnly()
                    _uiState.update {
                        RexxUiState(
                            cloudBackendStatus = authRepository.backendStatus,
                            isAuthResolved = true,
                            isOnboardingLoaded = true,
                            onboardingCompleted = false,
                            snackbarMessage = "Local data cleared."
                        )
                    }
                    onDeleted()
                }
            }
        }
    }

    fun dismissReauthPrompt() {
        _uiState.update { it.copy(requiresReauthForDeletion = false) }
    }

    fun exportUserDataJson() {
        viewModelScope.launch {
            val snapshot = DataExportSnapshot(
                exportedAtEpochMs = System.currentTimeMillis(),
                settings = _uiState.value.settings,
                routines = _uiState.value.routines
            )
            val encoded = json.encodeToString(snapshot)
            _uiState.update {
                it.copy(
                    exportedJsonPreview = encoded,
                    snackbarMessage = "Export prepared (settings & routines only — zero audio or tokens)."
                )
            }
        }
    }

    fun dismissExportPreview() {
        _uiState.update { it.copy(exportedJsonPreview = null) }
    }

    fun startLiveListening(isFollowUp: Boolean = false) {
        ttsSpeaker.stop()
        simulationJob?.cancel()
        cloudVoiceRecorder.cancel()
        if (!isFollowUp) {
            followUpTurnCount = 0
        }
        val lang = _uiState.value.settings.primaryLanguage
        val workerUrl = BuildConfig.WORKER_BASE_URL.trim()
        _uiState.update {
            it.copy(
                assistantState = AssistantState.LISTENING,
                liveTranscript = "",
                followUpActive = isFollowUp,
                lastReply = if (isFollowUp) "Listening for follow-up…" else "Listening… speak in any supported language.",
                disambiguationOptions = emptyList(),
                disambiguationPrompt = null,
                pendingContactAction = null
            )
        }

        // Primary v2 path: RAM-only PCM capture + VAD + Cloud STT (Gemini -> Groq Whisper fallback)
        if (workerUrl.isNotEmpty() && _uiState.value.isOnline) {
            val initialSilenceMs = if (isFollowUp) FollowUpPolicy.FOLLOW_UP_SILENCE_TIMEOUT_MS else 5_500L
            simulationJob = viewModelScope.launch {
                when (val rec = cloudVoiceRecorder.recordUtterance(initialSilenceTimeoutMs = initialSilenceMs)) {
                    is CloudRecordResult.Captured -> {
                        _uiState.update {
                            it.copy(assistantState = AssistantState.THINKING, lastReply = "Transcribing & detecting language…")
                        }
                        val stt = geminiProxyClient.transcribeAudio(workerUrl, rec.wavBytes)
                        stt.fold(
                            onSuccess = { res ->
                                if (res.text.isBlank()) {
                                    followUpTurnCount = 0
                                    _uiState.update {
                                        it.copy(
                                            assistantState = AssistantState.IDLE,
                                            followUpActive = false,
                                            lastReply = "I didn't catch anything. Tap the circle to try again."
                                        )
                                    }
                                } else {
                                    setLanguage(res.language)
                                    executeSpokenCommand(res.text, detectedLanguage = res.language, fromVoiceTurn = true)
                                }
                            },
                            onFailure = { e ->
                                followUpTurnCount = 0
                                _uiState.update {
                                    it.copy(
                                        assistantState = AssistantState.ERROR,
                                        followUpActive = false,
                                        lastReply = e.message ?: "Cloud transcription unavailable."
                                    )
                                }
                            }
                        )
                    }
                    CloudRecordResult.NoSpeechDetected -> {
                        // Auto-close follow-up window quietly on silence.
                        followUpTurnCount = 0
                        _uiState.update {
                            it.copy(
                                assistantState = AssistantState.IDLE,
                                followUpActive = false,
                                lastReply = if (isFollowUp) "Follow-up closed. Tap the circle when you need me."
                                else "Didn't hear anything — tap the circle when ready."
                            )
                        }
                    }
                    CloudRecordResult.Cancelled -> Unit
                    is CloudRecordResult.Error -> {
                        followUpTurnCount = 0
                        _uiState.update {
                            it.copy(
                                assistantState = AssistantState.ERROR,
                                followUpActive = false,
                                lastReply = rec.message
                            )
                        }
                    }
                }
            }
            return
        }

        // Fallback when Worker URL is not yet deployed (zero offline-pack download prompts).
        speechController.startListening(
            language = lang,
            onResult = { transcript -> executeSpokenCommand(transcript, detectedLanguage = lang, fromVoiceTurn = true) },
            onError = { message ->
                followUpTurnCount = 0
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.ERROR,
                        followUpActive = false,
                        lastReply = message
                    )
                }
            }
        )
    }

    fun executeSpokenCommand(
        rawText: String,
        detectedLanguage: AppLanguage? = null,
        fromVoiceTurn: Boolean = false
    ) {
        if (FollowUpPolicy.isExitPhrase(rawText)) {
            rexStop()
            return
        }
        val stateSnap = _uiState.value
        val lang = detectedLanguage ?: stateSnap.settings.primaryLanguage
        // Enforce lock-screen privacy policy: never run private commands while locked.
        if (LockScreenActionPolicy.evaluate(stateSnap.isLockedScreenMode, rawText) == LockScreenActionDecision.REQUIRE_UNLOCK) {
            val unlockMsg = "Please unlock your phone first to run that private action."
            _uiState.update {
                it.copy(
                    assistantState = AssistantState.ERROR,
                    followUpActive = false,
                    liveTranscript = rawText,
                    lastCommandPhrase = rawText,
                    lastReply = unlockMsg
                )
            }
            ttsSpeaker.speak(unlockMsg, lang, stateSnap.settings.speechRate, stateSnap.settings.speechPitch)
            _unlockRequestEvents.tryEmit(Unit)
            return
        }
        simulationJob?.cancel()
        // Match user-defined fixed-step routine before single command parsing
        val matchedRoutine = RoutineMatcher.findMatchingRoutine(rawText, stateSnap.routines)
        if (matchedRoutine != null) {
            _uiState.update { it.copy(lastCommandPhrase = rawText) }
            runRoutineSteps(rawText, matchedRoutine, lang)
            return
        }

        val parsed = RuleEngine.parse(rawText, lang)

        simulationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    assistantState = AssistantState.THINKING,
                    liveTranscript = rawText,
                    lastCommandPhrase = rawText,
                    followUpActive = false,
                    lastReply = "Matching command in ${lang.englishName}…",
                    disambiguationOptions = emptyList(),
                    disambiguationPrompt = null,
                    pendingContactAction = null
                )
            }
            val outcome = executeParsedCommand(
                parsed = parsed,
                lang = lang,
                city = stateSnap.settings.manualCity
            ) ?: return@launch
            applyExecutionOutcome(rawText, lang, outcome, fromVoiceTurn = fromVoiceTurn)
        }
    }

    private suspend fun executeParsedCommand(
        parsed: RexxCommand,
        lang: AppLanguage,
        city: String
    ): ExecutionOutcome? = when (parsed) {
        is RexxCommand.SystemNav -> {
            val navResult = automationBridge.performNav(parsed.action)
            navResult.fold(
                onSuccess = { ExecutionOutcome.Spoken(it, true) },
                onFailure = { ExecutionOutcome.Spoken(it.message ?: "Enable Accessibility to run that.", false) }
            )
        }
        RexxCommand.ReadNotifications -> {
            val notifResult = automationBridge.readNotificationsAloud()
            notifResult.fold(
                onSuccess = { ExecutionOutcome.Spoken(it, true) },
                onFailure = { ExecutionOutcome.Spoken(it.message ?: "Notification Access is off.", false) }
            )
        }
        is RexxCommand.DraftEmail -> {
            handleDraftEmail(parsed.recipientQuery, parsed.concern, lang)
            null
        }
        RexxCommand.ConfirmSendDraft -> {
            confirmSendPendingEmail()
            null
        }
        RexxCommand.OpenHistory -> {
            val count = _uiState.value.history.size
            val msg = if (count == 0) {
                "Opening history. No commands saved yet."
            } else {
                "Opening history ($count entries)."
            }
            _uiState.update {
                it.copy(
                    assistantState = AssistantState.SUCCESS,
                    lastReply = msg,
                    lastReplyFromAi = false,
                    openHistoryEvent = true
                )
            }
            ttsSpeaker.speak(msg, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
            null
        }
        RexxCommand.ClearHistory -> {
            val count = _uiState.value.history.size
            if (count == 0) {
                val msg = "Your on-device history is already empty."
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.IDLE,
                        lastReply = msg,
                        lastReplyFromAi = false
                    )
                }
                ttsSpeaker.speak(msg, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
            } else {
                val msg = "Please confirm to clear $count history entries."
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.IDLE,
                        lastReply = msg,
                        lastReplyFromAi = false,
                        pendingClearHistoryConfirm = true
                    )
                }
                ttsSpeaker.speak(msg, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
            }
            null
        }
        RexxCommand.RepeatLastCommand -> {
            val lastItem = _uiState.value.history.firstOrNull { item ->
                val cmd = RuleEngine.parse(item.transcript, item.language)
                item.transcript.isNotBlank() &&
                    cmd !is RexxCommand.OpenHistory &&
                    cmd !is RexxCommand.ClearHistory &&
                    cmd !is RexxCommand.RepeatLastCommand
            }
            if (lastItem == null) {
                val msg = "No previous command in history yet."
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.IDLE,
                        lastReply = msg,
                        lastReplyFromAi = false
                    )
                }
                ttsSpeaker.speak(msg, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
            } else {
                _uiState.update { it.copy(liveTranscript = lastItem.transcript) }
                val repeatedCmd = RuleEngine.parse(lastItem.transcript, lastItem.language)
                val repeatedOutcome = executeParsedCommand(repeatedCmd, lastItem.language, city)
                if (repeatedOutcome != null) {
                    applyExecutionOutcome(
                        transcript = lastItem.transcript,
                        lang = lastItem.language,
                        outcome = repeatedOutcome,
                        fromVoiceTurn = false,
                        source = CommandSource.RULE_ENGINE
                    )
                }
            }
            null
        }
        else -> commandExecutor.execute(parsed, lang, city)
    }

    private suspend fun recordHistory(
        transcript: String,
        reply: String,
        language: AppLanguage,
        source: CommandSource,
        succeeded: Boolean
    ) {
        val now = System.currentTimeMillis()
        historyDao.upsert(
            HistoryItem(
                id = UUID.randomUUID().toString(),
                transcript = transcript,
                reply = reply,
                language = language,
                source = source,
                timestampLabel = "Just now",
                succeeded = succeeded,
                timestampEpochMs = now
            ).toEntity(now)
        )
    }

    private fun runRoutineSteps(rawTrigger: String, routine: Routine, lang: AppLanguage) {
        simulationJob?.cancel()
        simulationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    assistantState = AssistantState.THINKING,
                    liveTranscript = rawTrigger,
                    lastReply = "Running routine \"${routine.name}\" (${routine.steps.size} fixed steps)…",
                    lastReplyFromAi = false
                )
            }
            val city = _uiState.value.settings.manualCity
            var executed = 0
            for (step in routine.steps) {
                val cmd = RuleEngine.parse(step.label, routine.language)
                if (cmd is RexxCommand.RexStop) {
                    rexStop()
                    return@launch
                }
                val outcome = executeParsedCommand(cmd, routine.language, city)
                if (outcome is ExecutionOutcome.Spoken && !outcome.succeeded) {
                    applyExecutionOutcome(
                        transcript = rawTrigger,
                        lang = lang,
                        outcome = ExecutionOutcome.Spoken("Routine stopped at \"${step.label}\": ${outcome.message}", false),
                        source = CommandSource.ROUTINE
                    )
                    return@launch
                }
                executed++
                delay(250)
            }
            val msg = "Finished routine \"${routine.name}\" ($executed/${routine.steps.size} steps)."
            recordHistory(
                transcript = rawTrigger,
                reply = msg,
                language = lang,
                source = CommandSource.ROUTINE,
                succeeded = true
            )
            _uiState.update { it.copy(assistantState = AssistantState.SUCCESS, lastReply = msg) }
            ttsSpeaker.speak(msg, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
        }
    }

    fun selectDisambiguatedContact(candidate: ContactCandidate) {
        val action = _uiState.value.pendingContactAction ?: return
        val outcome = commandExecutor.executeContactChoice(candidate, action)
        _uiState.update {
            it.copy(
                disambiguationPrompt = null,
                disambiguationOptions = emptyList(),
                pendingContactAction = null
            )
        }
        viewModelScope.launch {
            applyExecutionOutcome(
                _uiState.value.liveTranscript,
                _uiState.value.settings.primaryLanguage,
                outcome
            )
        }
    }

    fun consumePendingPermissionRequest() {
        _uiState.update { it.copy(pendingPermissionRequest = null) }
    }

    fun consumeCameraEvent() {
        _uiState.update { it.copy(openCameraEvent = false) }
    }

    fun consumeHistoryEvent() {
        _uiState.update { it.copy(openHistoryEvent = false) }
    }

    fun onCameraPhotoResult(message: String) {
        val lang = _uiState.value.settings.primaryLanguage
        val ok = message.startsWith("Photo saved")
        viewModelScope.launch {
            recordHistory(
                transcript = _uiState.value.liveTranscript.ifBlank { "Take a photo" },
                reply = message,
                language = lang,
                source = CommandSource.RULE_ENGINE,
                succeeded = ok
            )
        }
        _uiState.update {
            it.copy(
                assistantState = if (ok) AssistantState.SUCCESS else AssistantState.ERROR,
                lastReply = message,
                snackbarMessage = message
            )
        }
        ttsSpeaker.speak(message, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
    }

    private suspend fun applyExecutionOutcome(
        transcript: String,
        lang: AppLanguage,
        outcome: ExecutionOutcome,
        fromVoiceTurn: Boolean = false,
        source: CommandSource = CommandSource.RULE_ENGINE,
        allowAiFallback: Boolean = true
    ) {
        when (outcome) {
            is ExecutionOutcome.Spoken -> {
                recordHistory(
                    transcript = transcript,
                    reply = outcome.message,
                    language = lang,
                    source = source,
                    succeeded = outcome.succeeded
                )
                val fromAi = source == CommandSource.GEMINI_PROXY
                _uiState.update {
                    it.copy(
                        assistantState = if (outcome.succeeded) AssistantState.SPEAKING else AssistantState.ERROR,
                        lastReply = outcome.message,
                        lastReplyFromAi = fromAi,
                        lastReplyReported = if (fromAi) false else it.lastReplyReported
                    )
                }
                ttsSpeaker.speak(
                    text = outcome.message,
                    language = lang,
                    rate = _uiState.value.settings.speechRate,
                    pitch = _uiState.value.settings.speechPitch,
                    onDone = {
                        val openFollowUp = fromVoiceTurn && FollowUpPolicy.shouldOpenFollowUp(
                            completedTurnCount = followUpTurnCount,
                            lastCommandSucceeded = outcome.succeeded,
                            hasMicPermission = true,
                            userCancelled = false,
                            isSpeakingPrompt = false
                        )
                        if (openFollowUp) {
                            followUpTurnCount += 1
                            startLiveListening(isFollowUp = true)
                        } else {
                            followUpTurnCount = 0
                            _uiState.update { cur ->
                                if (cur.assistantState == AssistantState.SPEAKING) {
                                    cur.copy(assistantState = AssistantState.SUCCESS, followUpActive = false)
                                } else cur
                            }
                        }
                    }
                )
            }
            is ExecutionOutcome.NeedsPermission -> {
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.IDLE,
                        lastReply = outcome.explanation,
                        lastReplyFromAi = source == CommandSource.GEMINI_PROXY,
                        lastReplyReported = if (source == CommandSource.GEMINI_PROXY) false else it.lastReplyReported,
                        pendingPermissionRequest = outcome.permission
                    )
                }
            }
            is ExecutionOutcome.NeedsDisambiguation -> {
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.SPEAKING,
                        lastReply = outcome.prompt,
                        lastReplyFromAi = source == CommandSource.GEMINI_PROXY,
                        lastReplyReported = if (source == CommandSource.GEMINI_PROXY) false else it.lastReplyReported,
                        disambiguationPrompt = outcome.prompt,
                        disambiguationOptions = outcome.options,
                        pendingContactAction = outcome.pendingAction
                    )
                }
                ttsSpeaker.speak(
                    text = outcome.prompt,
                    language = lang,
                    rate = _uiState.value.settings.speechRate,
                    pitch = _uiState.value.settings.speechPitch
                )
            }
            ExecutionOutcome.OpenCameraCaptureScreen -> {
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.SUCCESS,
                        lastReply = "Opening Camera preview…",
                        lastReplyFromAi = source == CommandSource.GEMINI_PROXY,
                        openCameraEvent = true
                    )
                }
            }
            is ExecutionOutcome.DeferredToPhase4 -> {
                recordHistory(
                    transcript = transcript,
                    reply = outcome.message,
                    language = lang,
                    source = source,
                    succeeded = false
                )
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.IDLE,
                        lastReply = outcome.message
                    )
                }
                ttsSpeaker.speak(outcome.message, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
            }
            is ExecutionOutcome.FallbackToAi -> {
                if (!allowAiFallback) {
                    val msg = "I couldn't match \"$transcript\" to a supported command."
                    recordHistory(transcript, msg, lang, CommandSource.GEMINI_PROXY, succeeded = false)
                    _uiState.update {
                        it.copy(
                            assistantState = AssistantState.ERROR,
                            lastReply = msg,
                            lastReplyFromAi = true,
                            lastReplyReported = false
                        )
                    }
                    ttsSpeaker.speak(msg, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
                    return
                }
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.THINKING,
                        lastReply = "Understanding your request…"
                    )
                }
                when (val aiRes = geminiProxyClient.classifyFallback(BuildConfig.WORKER_BASE_URL, transcript, lang)) {
                    is AiProxyResult.Matched -> {
                        if (aiRes.command is RexxCommand.Unknown) {
                            val msg = "I couldn't match \"$transcript\" to a supported command."
                            recordHistory(transcript, msg, lang, CommandSource.GEMINI_PROXY, succeeded = false)
                            _uiState.update {
                                it.copy(
                                    assistantState = AssistantState.ERROR,
                                    lastReply = msg,
                                    lastReplyFromAi = true,
                                    lastReplyReported = false
                                )
                            }
                            ttsSpeaker.speak(msg, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
                        } else {
                            val execOutcome = executeParsedCommand(
                                parsed = aiRes.command,
                                lang = lang,
                                city = _uiState.value.settings.manualCity
                            ) ?: return
                            applyExecutionOutcome(
                                transcript = transcript,
                                lang = lang,
                                outcome = execOutcome,
                                fromVoiceTurn = fromVoiceTurn,
                                source = CommandSource.GEMINI_PROXY,
                                allowAiFallback = false
                            )
                        }
                    }
                    is AiProxyResult.QuotaExhausted -> {
                        recordHistory(transcript, aiRes.message, lang, CommandSource.GEMINI_PROXY, succeeded = false)
                        _uiState.update {
                            it.copy(
                                assistantState = AssistantState.ERROR,
                                lastReply = aiRes.message,
                                lastReplyFromAi = false
                            )
                        }
                        ttsSpeaker.speak(aiRes.message, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
                    }
                    is AiProxyResult.Unavailable -> {
                        recordHistory(transcript, aiRes.message, lang, CommandSource.GEMINI_PROXY, succeeded = false)
                        _uiState.update {
                            it.copy(
                                assistantState = AssistantState.ERROR,
                                lastReply = aiRes.message,
                                lastReplyFromAi = false
                            )
                        }
                        ttsSpeaker.speak(aiRes.message, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
                    }
                }
            }
        }
    }

    fun executeOrListen(customPhrase: String? = null) {
        if (!customPhrase.isNullOrBlank()) {
            executeSpokenCommand(customPhrase)
        } else {
            startLiveListening()
        }
    }

    fun rexStop() {
        simulationJob?.cancel()
        agentRunner.cancel()
        followUpTurnCount = 0
        cloudVoiceRecorder.cancel()
        speechController.stop()
        ttsSpeaker.stop()
        _uiState.update {
            it.copy(
                assistantState = AssistantState.IDLE,
                followUpActive = false,
                liveTranscript = "",
                lastReply = "Stopped immediately.",
                lastReplyFromAi = false,
                disambiguationPrompt = null,
                disambiguationOptions = emptyList(),
                pendingContactAction = null,
                snackbarMessage = "Cancelled active command."
            )
        }
    }

    private suspend fun handleDraftEmail(
        recipientQuery: String?,
        concern: String,
        lang: AppLanguage
    ) {
        val workerUrl = BuildConfig.WORKER_BASE_URL.trim()
        _uiState.update {
            it.copy(assistantState = AssistantState.THINKING, lastReply = "Drafting a professional email…")
        }
        val draft: EmailDraft = if (workerUrl.isNotEmpty() && _uiState.value.isOnline) {
            geminiProxyClient.draftEmail(
                workerBaseUrl = workerUrl,
                concern = concern,
                targetLanguage = lang.englishName,
                recipientName = recipientQuery.orEmpty()
            ).getOrElse {
                buildLocalProfessionalEmailDraft(recipientQuery, concern, lang)
            }
        } else {
            buildLocalProfessionalEmailDraft(recipientQuery, concern, lang)
        }
        val openOutcome = commandExecutor.openEmailDraft(
            recipientEmail = recipientQuery?.takeIf { it.contains("@") },
            subject = draft.subject,
            formattedBody = draft.toFormattedBody()
        )
        val hint = if (agentRunner.isAutonomousEnabled) {
            "Say \"send\" to send it, or edit it in your mail app."
        } else {
            "Review and tap Send in your mail app."
        }
        val spoken = ((openOutcome as? ExecutionOutcome.Spoken)?.message ?: "Draft prepared.") + " " + hint
        val fromAi = draft.provider != "local-template"
        recordHistory(
            transcript = _uiState.value.liveTranscript.ifBlank { "Draft email: $concern" },
            reply = spoken,
            language = lang,
            source = if (fromAi) CommandSource.GEMINI_PROXY else CommandSource.RULE_ENGINE,
            succeeded = (openOutcome as? ExecutionOutcome.Spoken)?.succeeded ?: true
        )
        _uiState.update {
            it.copy(
                assistantState = AssistantState.SUCCESS,
                pendingEmailDraft = draft,
                pendingEmailRecipient = recipientQuery,
                lastReply = spoken,
                lastReplyFromAi = fromAi,
                lastReplyReported = if (fromAi) false else it.lastReplyReported
            )
        }
        ttsSpeaker.speak(spoken, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
    }

    private fun buildLocalProfessionalEmailDraft(
        recipient: String?,
        concern: String,
        lang: AppLanguage
    ): EmailDraft {
        val cleaned = concern.trim().replaceFirstChar { it.uppercase() }
        val lower = cleaned.lowercase()
        val isLeave = listOf("leave", "sick", "fever", "holiday", "vacation", "సెలవు", "छुट्टी").any { it in lower }
        val isApology = listOf("sorry", "apolog", "delay", "late", "క్షమ", "माफ़", "माफ").any { it in lower }
        val isMeeting = listOf("meeting", "call", "schedule", "discuss", "sync", "సమావేశం", "మీటింగ్", "मीटिंग").any { it in lower }
        val isThanks = listOf("thank", "appreciate", "grateful", "ధన్యవాద", "धन्यवाद").any { it in lower }
        val toName = recipient?.trim().orEmpty()
        val subject = when {
            isLeave && lang == AppLanguage.ENGLISH -> "Leave Request — ${cleaned.take(36).trimEnd('.', '!', '?')}"
            isApology && lang == AppLanguage.ENGLISH -> "Apologies & Update — ${cleaned.take(36).trimEnd('.', '!', '?')}"
            isMeeting && lang == AppLanguage.ENGLISH -> "Meeting Request — ${cleaned.take(36).trimEnd('.', '!', '?')}"
            isThanks && lang == AppLanguage.ENGLISH -> "Thank You — ${cleaned.take(36).trimEnd('.', '!', '?')}"
            else -> cleaned.take(64).trimEnd('.', '!', '?')
        }
        val greeting = when (lang) {
            AppLanguage.TELUGU -> if (toName.isNotEmpty()) "గౌరవనీయులైన $toName గారికి," else "నమస్కారం,"
            AppLanguage.HINDI -> if (toName.isNotEmpty()) "प्रिय $toName," else "महोदय/महोदया,"
            else -> if (toName.isNotEmpty()) "Dear $toName," else "Hi,"
        }
        return when (lang) {
            AppLanguage.TELUGU -> EmailDraft(
                subject = subject,
                greeting = greeting,
                body = when {
                    isLeave -> "$cleaned కారణంగా నాకు సెలవు మంజూరు చేయగలరని వినమ్రంగా కోరుతున్నాను. అవసరమైన పనులను త్వరగా పూర్తి చేసి, తిరిగి వచ్చిన వెంటనే అప్‌డేట్ ఇస్తాను."
                    isApology -> "$cleaned వల్ల కలిగిన అసౌకర్యానికి హృదయపూర్వకంగా క్షమాపణలు కోరుతున్నాను. దీనిని త్వరితగతిన సరిచేయడానికి ప్రయత్నిస్తున్నాను."
                    isMeeting -> "$cleaned విషయమై మీతో కొద్దిసేపు చర్చించాలనుకుంటున్నాను. మీకు అనుకూలమైన సమయాన్ని తెలియజేయగలరు."
                    else -> "$cleaned గురించి మీ దృష్టికి తీసుకురావడానికి ఈ ఇమెయిల్ రాస్తున్నాను. దయచేసి మీ సౌకర్యార్థం స్పందించగలరు."
                },
                signOff = "భవదీయులు,",
                provider = "local-template"
            )
            AppLanguage.HINDI -> EmailDraft(
                subject = subject,
                greeting = greeting,
                body = when {
                    isLeave -> "$cleaned के कारण मुझे अवकाश प्रदान करने का अनुरोध है। मैं आवश्यक कार्य पहले से पूरा करने का प्रयास करूँगा/करूँगी।"
                    isApology -> "$cleaned के कारण हुई असुविधा के लिए मुझे खेद है। मैं इसे जल्द से जल्द सुधारने का प्रयास कर रहा/रही हूँ।"
                    isMeeting -> "$cleaned के संबंध में आपसे चर्चा करने के लिए एक संक्षिप्त मीटिंग रखना चाहता/चाहती हूँ। कृपया अपना उपयुक्त समय बताएँ।"
                    else -> "मैं यह ईमेल $cleaned के संबंध में लिख रहा/रही हूँ। कृपया इस विषय पर उचित कार्रवाई कर अवगत कराएँ।"
                },
                signOff = "सादर,",
                provider = "local-template"
            )
            else -> EmailDraft(
                subject = subject,
                greeting = greeting,
                body = when {
                    isLeave -> "I hope you are doing well. I am writing to request leave regarding: $cleaned.\n\nI will ensure any urgent items are covered in advance and will catch up promptly once I am back. Thank you for your understanding."
                    isApology -> "I sincerely apologize for the inconvenience regarding: $cleaned.\n\nI am taking steps to resolve this right away and will keep you updated on progress. Thank you for your patience."
                    isMeeting -> "I hope you are having a great week. I would love to connect briefly regarding: $cleaned.\n\nPlease let me know a time that works well for you, and I will share a quick calendar invite."
                    isThanks -> "Thank you so much for your help with: $cleaned.\n\nI truly appreciate your time and support, and look forward to staying in touch."
                    else -> "I hope this note finds you well. I am reaching out regarding: $cleaned.\n\nPlease let me know your thoughts or any next steps that would be helpful."
                },
                signOff = "Best regards,",
                provider = "local-template"
            )
        }
    }

    fun openPendingEmailInMailApp() {
        val draft = _uiState.value.pendingEmailDraft ?: return
        val outcome = commandExecutor.openEmailDraft(
            recipientEmail = _uiState.value.pendingEmailRecipient?.takeIf { it.contains("@") },
            subject = draft.subject,
            formattedBody = draft.toFormattedBody()
        )
        if (outcome is ExecutionOutcome.Spoken) {
            showMessage(outcome.message)
        }
    }

    fun confirmSendPendingEmail() {
        val draft = _uiState.value.pendingEmailDraft
        if (draft == null) {
            showMessage("No email draft is open right now.")
            return
        }
        viewModelScope.launch {
            val lang = _uiState.value.settings.primaryLanguage
            val res = agentRunner.trySendPreparedEmail(draft.subject)
            recordHistory(
                transcript = "Send email: ${draft.subject}",
                reply = res.summary,
                language = lang,
                source = CommandSource.RULE_ENGINE,
                succeeded = res.succeeded
            )
            _uiState.update {
                it.copy(
                    assistantState = if (res.succeeded) AssistantState.SUCCESS else AssistantState.IDLE,
                    lastReply = res.summary,
                    pendingEmailDraft = if (res.succeeded) null else it.pendingEmailDraft,
                    snackbarMessage = res.summary
                )
            }
            ttsSpeaker.speak(res.summary, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
        }
    }

    fun dismissPendingEmailDraft() {
        _uiState.update { it.copy(pendingEmailDraft = null, pendingEmailRecipient = null) }
    }

    fun runAutonomousGoal(goal: String) {
        viewModelScope.launch {
            val lang = _uiState.value.settings.primaryLanguage
            _uiState.update {
                it.copy(assistantState = AssistantState.THINKING, lastReply = "Planning steps for \"$goal\"…")
            }
            val res = agentRunner.runGoal(goal)
            recordHistory(
                transcript = goal,
                reply = res.summary,
                language = lang,
                source = CommandSource.RULE_ENGINE,
                succeeded = res.succeeded
            )
            _uiState.update {
                it.copy(
                    assistantState = if (res.succeeded) AssistantState.SUCCESS else AssistantState.ERROR,
                    lastReply = res.summary
                )
            }
        }
    }

    fun clearAgentStepLogs() {
        agentRunner.clearStepLogs()
    }

    fun reportCurrentAiReply() {
        viewModelScope.launch {
            val sent = geminiProxyClient.reportAiReply(
                workerBaseUrl = BuildConfig.WORKER_BASE_URL,
                language = _uiState.value.settings.primaryLanguage
            )
            _uiState.update {
                it.copy(
                    lastReplyReported = true,
                    snackbarMessage = if (sent) "Thanks — feedback submitted." else "Feedback saved on this device."
                )
            }
        }
    }

    fun reportHistoryItem(itemId: String) {
        viewModelScope.launch {
            val item = _uiState.value.history.firstOrNull { it.id == itemId }
            val sent = geminiProxyClient.reportAiReply(
                workerBaseUrl = BuildConfig.WORKER_BASE_URL,
                language = item?.language ?: _uiState.value.settings.primaryLanguage
            )
            historyDao.markReported(itemId)
            _uiState.update {
                it.copy(
                    snackbarMessage = if (sent) {
                        "Thanks — feedback submitted."
                    } else {
                        "Feedback saved on this device."
                    }
                )
            }
        }
    }

    fun deleteHistoryItem(itemId: String) {
        viewModelScope.launch {
            historyDao.deleteById(itemId)
            _uiState.update { it.copy(snackbarMessage = "History item deleted.") }
        }
    }

    fun confirmClearHistory() {
        _uiState.update { it.copy(pendingClearHistoryConfirm = false) }
        clearHistory()
    }

    fun dismissClearHistoryConfirm() {
        _uiState.update { it.copy(pendingClearHistoryConfirm = false) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyDao.clearAll()
            _uiState.update {
                it.copy(
                    pendingClearHistoryConfirm = false,
                    snackbarMessage = "On-device history cleared."
                )
            }
        }
    }

    fun upsertRoutine(
        existingId: String?,
        name: String,
        triggerPhrase: String,
        language: AppLanguage,
        stepLabels: List<String>
    ): Boolean {
        val steps = stepLabels
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { idx, label ->
                RoutineStep(
                    id = UUID.randomUUID().toString(),
                    label = label,
                    commandPreview = "step.${idx + 1}"
                )
            }
        if (!SampleDataValidators.isValidRoutine(name, triggerPhrase, steps)) return false

        val routine = Routine(
            id = existingId ?: UUID.randomUUID().toString(),
            name = name.trim(),
            triggerPhrase = triggerPhrase.trim(),
            language = language,
            steps = steps
        )
        viewModelScope.launch {
            routineDao.upsert(routine.toEntity(json))
            val uid = _uiState.value.userUid
            if (uid != null && authRepository.backendStatus == CloudBackendStatus.CONNECTED) {
                cloudSyncRepository.pushRoutine(uid, routine)
            }
            _uiState.update {
                it.copy(snackbarMessage = if (existingId == null) "Routine saved." else "Routine updated.")
            }
        }
        return true
    }

    fun toggleRoutineEnabled(id: String) {
        val current = _uiState.value.routines.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            val toggled = current.copy(isEnabled = !current.isEnabled)
            routineDao.upsert(toggled.toEntity(json))
            val uid = _uiState.value.userUid
            if (uid != null && authRepository.backendStatus == CloudBackendStatus.CONNECTED) {
                cloudSyncRepository.pushRoutine(uid, toggled)
            }
        }
    }

    fun deleteRoutine(id: String) {
        viewModelScope.launch {
            routineDao.deleteById(id)
            val uid = _uiState.value.userUid
            if (uid != null && authRepository.backendStatus == CloudBackendStatus.CONNECTED) {
                cloudSyncRepository.deleteRoutine(uid, id)
            }
            _uiState.update { it.copy(snackbarMessage = "Routine deleted.") }
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun refreshBackendHealth() {
        viewModelScope.launch {
            val status = geminiProxyClient.checkHealth(BuildConfig.WORKER_BASE_URL)
            _uiState.update { it.copy(backendHealthSummary = status.summary) }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
