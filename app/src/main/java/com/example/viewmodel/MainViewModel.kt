package com.example.viewmodel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FarsiSubApp
import com.example.data.ModelManager
import com.example.model.CaptureMode
import com.example.model.DeviceCapabilities
import com.example.model.ModelDownloadState
import com.example.model.OverlayCloseBehavior
import com.example.model.PermissionSnapshot
import com.example.model.ServiceRuntimeState
import com.example.model.SpeechConfig
import com.example.model.SpeechEngineType
import com.example.model.SpeechModelInfo
import com.example.model.SubtitleAppearance
import com.example.model.TranslationConfig
import com.example.model.TranslationMode
import com.example.service.ServiceStateBus
import com.example.service.SubtitleForegroundService
import com.example.translation.SmartPersianTranslator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface TranslationTestUiState {
    data object Idle : TranslationTestUiState
    data object Loading : TranslationTestUiState
    data class Success(val persian: String, val engineLabel: String, val latencyMs: Long) : TranslationTestUiState
    data class Error(val message: String) : TranslationTestUiState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FarsiSubApp
    private val settingsRepo = app.settingsRepository
    private val modelManager = app.modelManager
    private lateinit var translator: SmartPersianTranslator

    val captureMode: StateFlow<CaptureMode> = settingsRepo.captureModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CaptureMode.INTERNAL_AUDIO)

    val appearance: StateFlow<SubtitleAppearance> = settingsRepo.appearanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SubtitleAppearance())

    val speechConfig: StateFlow<SpeechConfig> = settingsRepo.speechConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SpeechConfig())

    val translationConfig: StateFlow<TranslationConfig> = settingsRepo.translationConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TranslationConfig())

    val serviceState: StateFlow<ServiceRuntimeState> = ServiceStateBus.state

    val speechModels: StateFlow<List<SpeechModelInfo>> = modelManager.speechModels
    val isMlKitPersianReady: StateFlow<Boolean> = modelManager.isMlKitPersianReady
    val downloadState: StateFlow<ModelDownloadState> = modelManager.downloadState

    private val _deviceCapabilities = MutableStateFlow(modelManager.getDeviceCapabilities())
    val deviceCapabilities: StateFlow<DeviceCapabilities> = _deviceCapabilities.asStateFlow()

    private val _permissions = MutableStateFlow(readPermissions())
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _testTranslationState = MutableStateFlow<TranslationTestUiState>(TranslationTestUiState.Idle)
    val testTranslationState: StateFlow<TranslationTestUiState> = _testTranslationState.asStateFlow()

    init {
        translator = SmartPersianTranslator(application.applicationContext)
        viewModelScope.launch {
            modelManager.refreshStatus()
            // Enforce Microphone default on Android < 10
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                settingsRepo.setCaptureMode(CaptureMode.MICROPHONE)
            }
        }
    }

    fun setGeminiApiKey(key: String) {
        translator.setGeminiApiKey(key)
    }

    fun refreshAllStatus() {
        _permissions.value = readPermissions()
        _deviceCapabilities.value = modelManager.getDeviceCapabilities()
        viewModelScope.launch {
            modelManager.refreshStatus()
        }
    }

    private fun readPermissions(): PermissionSnapshot {
        val ctx = getApplication<Application>()
        val hasOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(ctx)
        val hasAudio = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return PermissionSnapshot(
            hasOverlayPermission = hasOverlay,
            hasRecordAudioPermission = hasAudio,
            hasNotificationPermission = hasNotif,
            supportsInternalAudio = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        )
    }

    fun setCaptureMode(mode: CaptureMode) {
        if (mode == CaptureMode.INTERNAL_AUDIO && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return
        }
        viewModelScope.launch {
            settingsRepo.setCaptureMode(mode)
        }
    }

    fun updateAppearance(transform: (SubtitleAppearance) -> SubtitleAppearance) {
        viewModelScope.launch {
            settingsRepo.updateAppearance(transform)
        }
    }

    fun setCloseBehavior(behavior: OverlayCloseBehavior) {
        updateAppearance { it.copy(closeBehavior = behavior) }
    }

    fun resetOverlayGeometry() {
        viewModelScope.launch {
            settingsRepo.resetOverlayGeometry()
        }
    }

    fun setSpeechEngine(engine: SpeechEngineType) {
        viewModelScope.launch {
            settingsRepo.updateSpeechConfig { it.copy(engineType = engine) }
        }
    }

    fun selectVoskModel(modelId: String) {
        viewModelScope.launch {
            settingsRepo.updateSpeechConfig { it.copy(selectedVoskModelId = modelId) }
        }
    }

    fun setVadSensitivity(value: Float) {
        viewModelScope.launch {
            settingsRepo.updateSpeechConfig { it.copy(vadSensitivity = value) }
        }
    }

    fun setAntiRepeat(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateSpeechConfig { it.copy(antiRepeatEnabled = enabled) }
        }
    }

    fun setPartialResults(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateSpeechConfig { it.copy(partialResultsEnabled = enabled) }
        }
    }

    fun setTranslationMode(mode: TranslationMode) {
        viewModelScope.launch {
            settingsRepo.setTranslationMode(mode)
        }
    }

    fun downloadVoskModel(info: SpeechModelInfo) {
        viewModelScope.launch {
            val res = modelManager.downloadVoskModel(info)
            if (res.isSuccess) {
                settingsRepo.updateSpeechConfig { it.copy(selectedVoskModelId = info.id) }
            }
        }
    }

    fun deleteVoskModel(modelId: String) {
        viewModelScope.launch {
            modelManager.deleteVoskModel(modelId)
        }
    }

    fun downloadMlKitPersian() {
        viewModelScope.launch {
            modelManager.downloadMlKitPersianModel()
        }
    }

    fun deleteMlKitPersian() {
        viewModelScope.launch {
            modelManager.deleteMlKitPersianModel()
        }
    }

    fun isSpeechReadyForSelectedMode(): Boolean {
        val cfg = speechConfig.value
        val mode = captureMode.value
        val effective = if (mode == CaptureMode.INTERNAL_AUDIO && !cfg.engineType.supportsInternalAudio) {
            SpeechEngineType.VOSK_OFFLINE
        } else {
            cfg.engineType
        }
        return when (effective) {
            SpeechEngineType.VOSK_OFFLINE -> modelManager.getBestAvailableVoskModelDir(cfg.selectedVoskModelId) != null
            SpeechEngineType.ANDROID_SPEECH -> true
            SpeechEngineType.GEMINI_AUDIO_ONLINE -> true
        }
    }

    fun startMicrophoneCapture() {
        SubtitleForegroundService.startMicrophone(getApplication())
    }

    fun stopService() {
        SubtitleForegroundService.stop(getApplication())
    }

    fun toggleOverlayVisibility() {
        SubtitleForegroundService.toggleOverlay(getApplication())
    }

    fun clearSubtitleHistory() {
        ServiceStateBus.clearHistory()
    }

    fun testTranslate(englishText: String) {
        val trimmed = englishText.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            _testTranslationState.value = TranslationTestUiState.Loading
            val start = System.currentTimeMillis()
            try {
                val res = translator.translate(trimmed, translationConfig.value.mode)
                val elapsed = System.currentTimeMillis() - start
                _testTranslationState.value = TranslationTestUiState.Success(
                    persian = res.persianText,
                    engineLabel = res.usedEngineLabel,
                    latencyMs = elapsed
                )
                modelManager.checkMlKitPersianModel()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _testTranslationState.value = TranslationTestUiState.Error(
                    e.localizedMessage ?: "خطا در آزمایش ترجمه"
                )
            }
        }
    }

    override fun onCleared() {
        translator.close()
        super.onCleared()
    }
}
