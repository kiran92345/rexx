package com.rexx.agent.ui

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rexx.agent.BuildConfig
import com.rexx.agent.core.data.AccountDeletionCoordinator
import com.rexx.agent.core.data.AuthOutcome
import com.rexx.agent.core.data.AuthRepository
import com.rexx.agent.core.data.CloudBackendStatus
import com.rexx.agent.core.data.CloudSyncRepository
import com.rexx.agent.core.data.CrashReporter
import com.rexx.agent.core.data.DataExportSnapshot
import com.rexx.agent.core.data.HistoryDao
import com.rexx.agent.core.data.RoutineDao
import com.rexx.agent.core.data.UserSettingsStore
import com.rexx.agent.core.data.toEntity
import com.rexx.agent.core.data.toModel
import com.rexx.agent.core.model.ActivationMode
import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.AssistantState
import com.rexx.agent.core.model.CommandSource
import com.rexx.agent.core.model.HistoryItem
import com.rexx.agent.core.model.LanguagePackStatus
import com.rexx.agent.core.model.PermissionItemState
import com.rexx.agent.core.model.PermissionKind
import com.rexx.agent.core.model.Routine
import com.rexx.agent.core.model.RoutineStep
import com.rexx.agent.core.model.SampleDataSource
import com.rexx.agent.core.model.SampleDataValidators
import com.rexx.agent.core.model.ThemeMode
import com.rexx.agent.core.model.UserSettings
import com.rexx.agent.core.model.VisualQualityMode
import com.rexx.agent.core.rules.ContactCandidate
import com.rexx.agent.core.rules.RuleEngine
import com.rexx.agent.feature.activation.BatteryGuideHelper
import com.rexx.agent.feature.activation.WakeWordEngine
import com.rexx.agent.feature.ai.AiProxyResult
import com.rexx.agent.feature.ai.GeminiProxyClient
import com.rexx.agent.feature.ai.RoutineMatcher
import com.rexx.agent.feature.automation.AutomationBridge
import com.rexx.agent.feature.commands.ExecutionOutcome
import com.rexx.agent.feature.commands.PendingContactAction
import com.rexx.agent.feature.commands.SafeCommandExecutor
import com.rexx.agent.feature.voice.SpeechEvent
import com.rexx.agent.feature.voice.SpeechRecognizerController
import com.rexx.agent.feature.voice.TtsSpeaker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject

data class RexxUiState(
    val settings: UserSettings = SampleDataSource.initialSettings,
    val permissions: List<PermissionItemState> = SampleDataSource.initialPermissions,
    val languagePacks: List<LanguagePackStatus> = SampleDataSource.languagePackStatuses,
    val routines: List<Routine> = SampleDataSource.initialRoutines,
    val history: List<HistoryItem> = SampleDataSource.initialHistory,
    val assistantState: AssistantState = AssistantState.IDLE,
    val liveTranscript: String = "",
    val lastReply: String = SampleDataSource.initialSettings.primaryLanguage.sampleGreeting,
    val lastReplyFromAi: Boolean = false,
    val lastReplyReported: Boolean = false,
    val lowEndFallbackActive: Boolean = false,
    val cloudBackendStatus: CloudBackendStatus = CloudBackendStatus.NOT_CONFIGURED,
    val userUid: String? = null,
    val userEmail: String = "Not signed in",
    val isSignedIn: Boolean = false,
    val isEmailVerified: Boolean = false,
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
    val snackbarMessage: String? = null
)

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
    private val wakeWordEngine: WakeWordEngine,
    private val geminiProxyClient: GeminiProxyClient,
    private val json: Json
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        RexxUiState(cloudBackendStatus = authRepository.backendStatus)
    )
    val uiState: StateFlow<RexxUiState> = _uiState.asStateFlow()

    private var simulationJob: Job? = null

    init {
        observeLocalAndAuth()
    }

    private fun observeLocalAndAuth() {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { saved ->
                _uiState.update { current ->
                    current.copy(
                        settings = saved,
                        lastReply = if (current.assistantState == AssistantState.IDLE) {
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
                if (entities.isEmpty()) {
                    _uiState.update { it.copy(routines = SampleDataSource.initialRoutines) }
                } else {
                    _uiState.update { it.copy(routines = entities.map { e -> e.toModel(json) }) }
                }
            }
        }
        viewModelScope.launch {
            historyDao.observeAll().collect { entities ->
                _uiState.update { it.copy(history = entities.map { e -> e.toModel() }) }
            }
        }
        viewModelScope.launch {
            authRepository.observeAuthState().collect { user ->
                _uiState.update {
                    it.copy(
                        cloudBackendStatus = authRepository.backendStatus,
                        userUid = user?.uid,
                        userEmail = user?.email ?: "Not signed in",
                        isSignedIn = user != null,
                        isEmailVerified = user?.isEmailVerified ?: false
                    )
                }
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

    fun getBatteryOptimizationIntent() = batteryGuideHelper.buildBatteryOptimizationSettingsIntent()
    fun isBatteryUnrestricted(): Boolean = batteryGuideHelper.isIgnoringBatteryOptimizations()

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

    fun requestSamplePermissionToggle(kind: PermissionKind) {
        val current = _uiState.value.permissions.firstOrNull { it.kind == kind } ?: return
        if (!current.granted && kind.requiresDisclosure && !current.disclosureAccepted) {
            _uiState.update { it.copy(pendingDisclosure = kind) }
            return
        }
        togglePermission(kind, disclosureAccepted = current.disclosureAccepted)
    }

    fun refreshLivePermissionStatuses() {
        val a11y = automationBridge.isAccessibilityEnabled()
        val notifAccess = automationBridge.isNotificationListenerEnabled()
        val overlay = batteryGuideHelper.canDrawOverlays()
        _uiState.update { state ->
            state.copy(
                permissions = state.permissions.map { item ->
                    when (item.kind) {
                        PermissionKind.ACCESSIBILITY -> item.copy(granted = a11y)
                        PermissionKind.NOTIFICATION_ACCESS -> item.copy(granted = notifAccess)
                        PermissionKind.OVERLAY -> item.copy(granted = overlay)
                        else -> item
                    }
                }
            )
        }
    }

    fun getSpecialAccessIntent(kind: PermissionKind) = when (kind) {
        PermissionKind.ACCESSIBILITY -> automationBridge.buildAccessibilitySettingsIntent()
        PermissionKind.NOTIFICATION_ACCESS -> automationBridge.buildNotificationAccessSettingsIntent()
        PermissionKind.OVERLAY -> batteryGuideHelper.buildOverlaySettingsIntent()
        else -> null
    }

    fun acceptDisclosure(kind: PermissionKind) {
        _uiState.update { it.copy(pendingDisclosure = null) }
        togglePermission(kind, disclosureAccepted = true)
    }

    fun dismissDisclosure() {
        _uiState.update {
            it.copy(
                pendingDisclosure = null,
                snackbarMessage = "Declined. REXX continues in limited mode."
            )
        }
    }

    private fun togglePermission(kind: PermissionKind, disclosureAccepted: Boolean) {
        _uiState.update { state ->
            val updated = state.permissions.map { item ->
                if (item.kind == kind) {
                    item.copy(granted = !item.granted, disclosureAccepted = disclosureAccepted)
                } else item
            }
            val nowGranted = updated.first { it.kind == kind }.granted
            state.copy(
                permissions = updated,
                snackbarMessage = if (nowGranted) {
                    "${kind.title} enabled (live system wiring in Phases 3–4)"
                } else {
                    "${kind.title} turned off"
                }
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
                            isSignedIn = true,
                            isEmailVerified = res.value.isEmailVerified
                        )
                    }
                    settingsStore.setOnboardingCompleted(true)
                    onSuccess()
                }
                AuthOutcome.NotConfigured -> {
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            authError = "Firebase is not configured yet. Add app/google-services.json (see README) or tap Continue offline."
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
                            isSignedIn = true,
                            isEmailVerified = res.value.isEmailVerified,
                            snackbarMessage = "Verification email sent."
                        )
                    }
                    onSuccess()
                }
                AuthOutcome.NotConfigured -> {
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            authError = "Firebase is not configured yet. Add app/google-services.json to enable accounts."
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
                            isSignedIn = true,
                            isEmailVerified = res.value.isEmailVerified
                        )
                    }
                    settingsStore.setOnboardingCompleted(true)
                    onSuccess()
                }
                AuthOutcome.NotConfigured -> {
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            authError = "Firebase is not configured yet. Add app/google-services.json and REXX_GOOGLE_WEB_CLIENT_ID."
                        )
                    }
                }
                is AuthOutcome.Error -> {
                    _uiState.update { it.copy(authBusy = false, authError = res.message) }
                }
            }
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
                        authError = "Firebase is not configured yet. Add app/google-services.json first."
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
            _uiState.update {
                it.copy(
                    isSignedIn = false,
                    userUid = null,
                    userEmail = "Not signed in",
                    isEmailVerified = false,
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

    fun deleteAccountAndData(onDeleted: () -> Unit) {
        viewModelScope.launch {
            when (val res = accountDeletionCoordinator.deleteAccountAndData()) {
                is AuthOutcome.Success -> {
                    _uiState.update {
                        RexxUiState(
                            cloudBackendStatus = authRepository.backendStatus,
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
                            snackbarMessage = "Local data cleared (cloud backend not configured)."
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

    fun setAssistantPreviewState(state: AssistantState) {
        simulationJob?.cancel()
        val lang = _uiState.value.settings.primaryLanguage
        val (transcript, reply, fromAi) = when (state) {
            AssistantState.IDLE -> Triple("", lang.sampleGreeting, false)
            AssistantState.LISTENING -> Triple(
                SampleDataSource.commandExamples.first().phrases[lang].orEmpty(),
                "Listening in ${lang.englishName}…",
                false
            )
            AssistantState.THINKING -> Triple(
                SampleDataSource.commandExamples.first().phrases[lang].orEmpty(),
                "Matching your command locally first…",
                false
            )
            AssistantState.SPEAKING -> Triple(
                SampleDataSource.commandExamples[5].phrases[lang].orEmpty(),
                "Opening Clock to set your 6:30 AM alarm.",
                false
            )
            AssistantState.SUCCESS -> Triple(
                "Can you wake me before lunch?",
                "I matched that to an alarm command. Pick a time to continue.",
                true
            )
            AssistantState.ERROR -> Triple(
                "Open PhonePe and pay 500",
                "Blocked: REXX never accesses banking, UPI, or payment apps.",
                false
            )
        }
        _uiState.update {
            it.copy(
                assistantState = state,
                liveTranscript = transcript,
                lastReply = reply,
                lastReplyFromAi = fromAi,
                lastReplyReported = false
            )
        }
    }

    fun startLiveListening() {
        ttsSpeaker.stop()
        simulationJob?.cancel()
        val lang = _uiState.value.settings.primaryLanguage
        _uiState.update {
            it.copy(
                assistantState = AssistantState.LISTENING,
                liveTranscript = "",
                lastReply = "Listening in ${lang.englishName}…",
                disambiguationOptions = emptyList(),
                disambiguationPrompt = null,
                pendingContactAction = null
            )
        }
        speechController.startListening(
            language = lang,
            onResult = { transcript -> executeSpokenCommand(transcript) },
            onError = { message, missingPack ->
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.ERROR,
                        lastReply = message,
                        snackbarMessage = if (missingPack) {
                            "Install the offline ${lang.englishName} speech pack in Settings."
                        } else null
                    )
                }
            }
        )
    }

    fun executeSpokenCommand(rawText: String) {
        simulationJob?.cancel()
        val stateSnap = _uiState.value
        val lang = stateSnap.settings.primaryLanguage
        // Match user-defined fixed-step routine before single command parsing
        val matchedRoutine = RoutineMatcher.findMatchingRoutine(rawText, stateSnap.routines)
        if (matchedRoutine != null) {
            runRoutineSteps(rawText, matchedRoutine, lang)
            return
        }

        val parsed = RuleEngine.parse(rawText, lang)

        simulationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    assistantState = AssistantState.THINKING,
                    liveTranscript = rawText,
                    lastReply = "Matching command in ${lang.englishName}…",
                    disambiguationOptions = emptyList(),
                    disambiguationPrompt = null,
                    pendingContactAction = null
                )
            }
            val outcome = when (parsed) {
                is com.rexx.agent.core.rules.RexxCommand.SystemNav -> {
                    val navResult = automationBridge.performNav(parsed.action)
                    navResult.fold(
                        onSuccess = { ExecutionOutcome.Spoken(it, true) },
                        onFailure = { ExecutionOutcome.Spoken(it.message ?: "Enable Accessibility to run that.", false) }
                    )
                }
                com.rexx.agent.core.rules.RexxCommand.ReadNotifications -> {
                    val notifResult = automationBridge.readNotificationsAloud()
                    notifResult.fold(
                        onSuccess = { ExecutionOutcome.Spoken(it, true) },
                        onFailure = { ExecutionOutcome.Spoken(it.message ?: "Notification Access is off.", false) }
                    )
                }
                else -> commandExecutor.execute(parsed, lang, stateSnap.settings.manualCity)
            }
            applyExecutionOutcome(rawText, lang, outcome)
        }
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
                if (cmd is com.rexx.agent.core.rules.RexxCommand.RexStop) {
                    rexStop()
                    return@launch
                }
                val outcome = commandExecutor.execute(cmd, routine.language, city)
                if (outcome is ExecutionOutcome.Spoken && !outcome.succeeded) {
                    applyExecutionOutcome(
                        rawTrigger,
                        lang,
                        ExecutionOutcome.Spoken("Routine stopped at \"${step.label}\": ${outcome.message}", false)
                    )
                    return@launch
                }
                executed++
                delay(250)
            }
            val msg = "Finished routine \"${routine.name}\" ($executed/${routine.steps.size} steps)."
            historyDao.upsert(
                HistoryItem(
                    id = UUID.randomUUID().toString(),
                    transcript = rawTrigger,
                    reply = msg,
                    language = lang,
                    source = CommandSource.ROUTINE,
                    timestampLabel = "Just now",
                    succeeded = true
                ).toEntity()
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

    fun onCameraPhotoResult(message: String) {
        val lang = _uiState.value.settings.primaryLanguage
        _uiState.update {
            it.copy(
                assistantState = if (message.startsWith("Photo saved")) AssistantState.SUCCESS else AssistantState.ERROR,
                lastReply = message,
                snackbarMessage = message
            )
        }
        ttsSpeaker.speak(message, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
    }

    private suspend fun applyExecutionOutcome(
        transcript: String,
        lang: AppLanguage,
        outcome: ExecutionOutcome
    ) {
        when (outcome) {
            is ExecutionOutcome.Spoken -> {
                val historyItem = HistoryItem(
                    id = UUID.randomUUID().toString(),
                    transcript = transcript,
                    reply = outcome.message,
                    language = lang,
                    source = CommandSource.RULE_ENGINE,
                    timestampLabel = "Just now",
                    succeeded = outcome.succeeded
                )
                historyDao.upsert(historyItem.toEntity())
                _uiState.update {
                    it.copy(
                        assistantState = if (outcome.succeeded) AssistantState.SPEAKING else AssistantState.ERROR,
                        lastReply = outcome.message,
                        lastReplyFromAi = false
                    )
                }
                ttsSpeaker.speak(
                    text = outcome.message,
                    language = lang,
                    rate = _uiState.value.settings.speechRate,
                    pitch = _uiState.value.settings.speechPitch,
                    onDone = {
                        _uiState.update { cur ->
                            if (cur.assistantState == AssistantState.SPEAKING) {
                                cur.copy(assistantState = AssistantState.SUCCESS)
                            } else cur
                        }
                    }
                )
            }
            is ExecutionOutcome.NeedsPermission -> {
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.IDLE,
                        lastReply = outcome.explanation,
                        pendingPermissionRequest = outcome.permission
                    )
                }
            }
            is ExecutionOutcome.NeedsDisambiguation -> {
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.SPEAKING,
                        lastReply = outcome.prompt,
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
                        openCameraEvent = true
                    )
                }
            }
            is ExecutionOutcome.DeferredToPhase4 -> {
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.IDLE,
                        lastReply = outcome.message
                    )
                }
                ttsSpeaker.speak(outcome.message, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
            }
            is ExecutionOutcome.FallbackToAi -> {
                _uiState.update {
                    it.copy(
                        assistantState = AssistantState.THINKING,
                        lastReply = "No local rule matched — asking Gemini proxy (PII redacted)…"
                    )
                }
                when (val aiRes = geminiProxyClient.classifyFallback(BuildConfig.WORKER_BASE_URL, transcript, lang)) {
                    is AiProxyResult.Matched -> {
                        if (aiRes.command is com.rexx.agent.core.rules.RexxCommand.Unknown) {
                            val msg = "I couldn't match \"$transcript\" to a supported command."
                            historyDao.upsert(
                                HistoryItem(
                                    id = UUID.randomUUID().toString(),
                                    transcript = transcript,
                                    reply = msg,
                                    language = lang,
                                    source = CommandSource.GEMINI_PROXY,
                                    timestampLabel = "Just now",
                                    succeeded = false
                                ).toEntity()
                            )
                            _uiState.update {
                                it.copy(assistantState = AssistantState.ERROR, lastReply = msg, lastReplyFromAi = true)
                            }
                            ttsSpeaker.speak(msg, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
                        } else {
                            val execOutcome = commandExecutor.execute(
                                aiRes.command, lang, _uiState.value.settings.manualCity
                            )
                            val ok = (execOutcome as? ExecutionOutcome.Spoken)?.succeeded ?: true
                            val reply = (execOutcome as? ExecutionOutcome.Spoken)?.message
                                ?: "Matched command via AI fallback."
                            historyDao.upsert(
                                HistoryItem(
                                    id = UUID.randomUUID().toString(),
                                    transcript = transcript,
                                    reply = reply,
                                    language = lang,
                                    source = CommandSource.GEMINI_PROXY,
                                    timestampLabel = "Just now",
                                    succeeded = ok
                                ).toEntity()
                            )
                            _uiState.update {
                                it.copy(
                                    assistantState = if (ok) AssistantState.SPEAKING else AssistantState.ERROR,
                                    lastReply = reply,
                                    lastReplyFromAi = true,
                                    lastReplyReported = false
                                )
                            }
                            ttsSpeaker.speak(reply, lang, _uiState.value.settings.speechRate, _uiState.value.settings.speechPitch)
                        }
                    }
                    is AiProxyResult.QuotaExhausted -> {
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

    fun runSampleVoiceCycle(customPhrase: String? = null) {
        if (!customPhrase.isNullOrBlank()) {
            executeSpokenCommand(customPhrase)
        } else {
            startLiveListening()
        }
    }

    fun rexStop() {
        simulationJob?.cancel()
        speechController.stop()
        ttsSpeaker.stop()
        _uiState.update {
            it.copy(
                assistantState = AssistantState.IDLE,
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

    fun reportCurrentAiReply() {
        viewModelScope.launch {
            val sent = geminiProxyClient.reportAiReply(
                workerBaseUrl = BuildConfig.WORKER_BASE_URL,
                language = _uiState.value.settings.primaryLanguage
            )
            _uiState.update {
                it.copy(
                    lastReplyReported = true,
                    snackbarMessage = if (sent) "AI reply reported to proxy." else "AI reply flagged locally (deploy Worker to submit remotely)."
                )
            }
        }
    }

    fun reportHistoryItem(itemId: String) {
        viewModelScope.launch {
            historyDao.markReported(itemId)
            _uiState.update { it.copy(snackbarMessage = "Reported AI reply.") }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyDao.clearAll()
            _uiState.update { it.copy(snackbarMessage = "On-device history cleared.") }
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

    fun simulateLanguagePackDownload(language: AppLanguage) {
        _uiState.update { state ->
            state.copy(
                languagePacks = ttsSpeaker.checkLanguagePackStatuses(),
                snackbarMessage = "Choose ${language.englishName} in the system voice data installer."
            )
        }
    }

    fun getInstallVoicePackIntent() = ttsSpeaker.buildInstallVoiceDataIntent()

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
