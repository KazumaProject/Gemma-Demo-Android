package com.kazumaproject.kotobaaid.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kazumaproject.kotobaaid.R
import com.kazumaproject.kotobaaid.core.AppConfig
import com.kazumaproject.kotobaaid.core.Logger
import com.kazumaproject.kotobaaid.data.error.AppError
import com.kazumaproject.kotobaaid.data.error.ErrorMessageResolver
import com.kazumaproject.kotobaaid.data.error.KotobaAidException
import com.kazumaproject.kotobaaid.data.image.ImageAttachmentRepository
import com.kazumaproject.kotobaaid.data.model.ModelProvisioningRepository
import com.kazumaproject.kotobaaid.data.model.ModelSelectionStore
import com.kazumaproject.kotobaaid.domain.inference.AiModelRunner
import com.kazumaproject.kotobaaid.domain.inference.ModelRunnerFactory
import com.kazumaproject.kotobaaid.domain.model.AppLanguage
import com.kazumaproject.kotobaaid.domain.model.ModelType
import com.kazumaproject.kotobaaid.domain.model.ProcessingMode
import com.kazumaproject.kotobaaid.domain.model.supports
import com.kazumaproject.kotobaaid.domain.prompt.ModelPromptFormatterRegistry
import com.kazumaproject.kotobaaid.domain.prompt.PromptBuilder
import com.kazumaproject.kotobaaid.ui.state.ImageUiState
import com.kazumaproject.kotobaaid.ui.state.MainUiState
import com.kazumaproject.kotobaaid.ui.state.UiStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.Locale

class MainViewModel(
    application: Application,
    private val modelRunnerFactory: ModelRunnerFactory,
    private val promptBuilder: PromptBuilder,
    private val formatterRegistry: ModelPromptFormatterRegistry,
    private val imageAttachmentRepository: ImageAttachmentRepository,
    private val modelSelectionStore: ModelSelectionStore,
    private val modelProvisioningRepository: ModelProvisioningRepository,
) : AndroidViewModel(application) {

    private val initialLanguage = modelSelectionStore.getSelectedLanguage(
        defaultValue = AppLanguage.fromLocaleTag(
            application.resources.configuration.locales[0]?.toLanguageTag(),
        ),
    )

    private val initialModel = modelSelectionStore.getSelectedModelType(ModelType.GEMMA_3N)

    private val _uiState = MutableStateFlow(
        MainUiState(
            selectedModel = initialModel,
            selectedLanguage = initialLanguage,
            statusMessage = strForLanguage(
                R.string.status_initializing_model,
                initialLanguage,
                initialModel.displayName,
            ),
        ),
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val runnerCache = mutableMapOf<ModelType, AiModelRunner>()
    private var activeRunner: AiModelRunner? = null
    private var selectedImageBytes: ByteArray? = null

    private var initializeJob: Job? = null
    private var generationJob: Job? = null

    init {
        initializeModel(initialModel)
    }

    fun onInputChanged(newValue: String) {
        _uiState.update { current ->
            current.copy(inputText = newValue)
        }
    }

    fun onModeSelected(mode: ProcessingMode) {
        _uiState.update { current ->
            current.copy(selectedMode = mode)
        }
    }

    fun onDownloadUrlChanged(newUrl: String) {
        _uiState.update { current ->
            current.copy(downloadUrl = newUrl)
        }
    }

    fun onLanguageSelected(language: AppLanguage) {
        if (_uiState.value.selectedLanguage == language) {
            return
        }

        modelSelectionStore.setSelectedLanguage(language)

        _uiState.update { current ->
            val nextStatusMessage = when (current.status) {
                UiStatus.Loading -> {
                    strForLanguage(
                        R.string.status_initializing_model,
                        language,
                        current.selectedModel.displayName,
                    )
                }

                UiStatus.Generating -> strForLanguage(R.string.status_generating, language)
                UiStatus.Ready -> strForLanguage(R.string.status_ready, language)
                is UiStatus.Error -> strForLanguage(R.string.status_error, language)
            }

            current.copy(
                selectedLanguage = language,
                statusMessage = nextStatusMessage,
            )
        }
    }

    fun onModelSelected(modelType: ModelType) {
        if (_uiState.value.selectedModel == modelType) {
            return
        }

        modelSelectionStore.setSelectedModelType(modelType)

        val nextMode = if (modelType.supports(_uiState.value.selectedMode)) {
            _uiState.value.selectedMode
        } else {
            ProcessingMode.entries.first { mode -> modelType.supports(mode) }
        }

        _uiState.update { current ->
            current.copy(
                selectedModel = modelType,
                selectedMode = nextMode,
                status = UiStatus.Loading,
                statusMessage = str(R.string.status_initializing_model, modelType.displayName),
            )
        }

        initializeModel(modelType)
    }

    fun openCamera() {
        if (!_uiState.value.supportsImageInput || _uiState.value.isBusy) {
            return
        }

        _uiState.update { current ->
            current.copy(
                isCameraOpen = true,
                cameraIsProcessing = false,
                cameraDetectedText = "",
                cameraErrorText = null,
            )
        }
    }

    fun closeCamera() {
        _uiState.update { current ->
            current.copy(
                isCameraOpen = false,
                cameraIsProcessing = false,
                cameraDetectedText = "",
                cameraErrorText = null,
            )
        }
    }

    fun onCameraCapturedAndRun(uri: Uri?) {
        if (uri == null) {
            return
        }

        _uiState.update { current ->
            current.copy(
                cameraIsProcessing = true,
                cameraDetectedText = "",
                cameraErrorText = null,
                imageState = current.imageState.copy(
                    isLoading = true,
                    errorMessage = null,
                ),
            )
        }

        viewModelScope.launch {
            runCatching {
                imageAttachmentRepository.load(uri)
            }.onSuccess { attachment ->
                selectedImageBytes = attachment.bytes
                _uiState.update { current ->
                    current.copy(
                        imageState = ImageUiState(
                            uri = attachment.uri,
                            mimeType = attachment.mimeType,
                            isLoading = false,
                            errorMessage = null,
                        ),
                    )
                }
                runInferenceInCamera()
            }.onFailure { throwable ->
                _uiState.update { current ->
                    current.copy(
                        cameraIsProcessing = false,
                        cameraErrorText = resolveError(throwable),
                        imageState = current.imageState.copy(
                            isLoading = false,
                            errorMessage = resolveError(throwable),
                        ),
                    )
                }
            }
        }
    }

    private fun runInferenceInCamera() {
        val snapshot = _uiState.value
        val input = snapshot.inputText.trim()
        val model = snapshot.selectedModel

        val validationError: String? = when {
            input.isBlank() -> str(R.string.error_input_required)
            input.length > AppConfig.maxInputChars -> {
                str(R.string.error_input_too_long, AppConfig.maxInputChars)
            }

            !model.supports(snapshot.selectedMode) -> str(R.string.error_mode_not_supported)
            activeRunner == null || activeRunner?.isInitialized() != true -> {
                resolveError(KotobaAidException(AppError.ModelNotReady(model.displayName)))
            }

            else -> null
        }

        if (validationError != null) {
            _uiState.update { current ->
                current.copy(
                    cameraIsProcessing = false,
                    cameraErrorText = validationError,
                )
            }
            return
        }

        val runner = activeRunner ?: return
        val imageBytesToUse = if (model.capability.supportsImageInput) selectedImageBytes else null

        val builtPrompt = promptBuilder.build(
            mode = snapshot.selectedMode,
            inputText = input,
            withImage = imageBytesToUse != null,
        )
        val formatter = formatterRegistry.formatterFor(model)
        val formattedPrompt = formatter.format(builtPrompt)

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    status = UiStatus.Generating,
                    statusMessage = str(R.string.status_generating),
                    cameraIsProcessing = true,
                    cameraErrorText = null,
                )
            }

            runCatching {
                withTimeout(AppConfig.inferenceTimeoutMs) {
                    runner.generate(
                        prompt = formattedPrompt,
                        imageBytes = imageBytesToUse,
                    )
                }
            }.onSuccess { output ->
                _uiState.update { current ->
                    current.copy(
                        outputText = output,
                        status = UiStatus.Ready,
                        statusMessage = str(R.string.status_ready),
                        cameraIsProcessing = false,
                        cameraDetectedText = output,
                        cameraErrorText = null,
                    )
                }
            }.onFailure { throwable ->
                _uiState.update { current ->
                    current.copy(
                        status = UiStatus.Ready,
                        statusMessage = str(R.string.status_ready),
                        cameraIsProcessing = false,
                        cameraErrorText = resolveError(throwable),
                    )
                }
            }
        }
    }

    fun importModelFromUri(uri: Uri?) {
        if (uri == null) {
            return
        }

        val modelType = _uiState.value.selectedModel
        viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    status = UiStatus.Loading,
                    statusMessage = str(R.string.status_model_loading, modelType.displayName),
                )
            }

            runCatching {
                modelProvisioningRepository.importModelFromUri(modelType, uri)
            }.onSuccess { path ->
                _uiState.update { current ->
                    current.copy(activeModelPath = path)
                }
                invalidateRunner(modelType)
                initializeModel(modelType)
            }.onFailure { throwable ->
                setStatusError(throwable)
            }
        }
    }

    fun downloadModelFromUrl() {
        val modelType = _uiState.value.selectedModel
        val url = _uiState.value.downloadUrl.trim()
        if (url.isBlank()) {
            setError(AppError.Validation(str(R.string.error_download_url_required)))
            return
        }

        viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    status = UiStatus.Loading,
                    statusMessage = str(R.string.status_model_downloading, modelType.displayName),
                )
            }

            runCatching {
                modelProvisioningRepository.downloadModelFromUrl(modelType, url)
            }.onSuccess { path ->
                _uiState.update { current ->
                    current.copy(
                        activeModelPath = path,
                        downloadUrl = "",
                    )
                }
                invalidateRunner(modelType)
                initializeModel(modelType)
            }.onFailure { throwable ->
                setStatusError(throwable)
            }
        }
    }

    fun onImageSelected(uri: Uri?) {
        if (uri == null) {
            return
        }

        _uiState.update { current ->
            current.copy(
                imageState = current.imageState.copy(
                    isLoading = true,
                    errorMessage = null,
                ),
            )
        }

        viewModelScope.launch {
            runCatching {
                imageAttachmentRepository.load(uri)
            }.onSuccess { attachment ->
                selectedImageBytes = attachment.bytes
                _uiState.update { current ->
                    current.copy(
                        imageState = ImageUiState(
                            uri = attachment.uri,
                            mimeType = attachment.mimeType,
                            isLoading = false,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure { throwable ->
                selectedImageBytes = null
                _uiState.update { current ->
                    current.copy(
                        imageState = current.imageState.copy(
                            isLoading = false,
                            errorMessage = resolveError(throwable),
                        ),
                    )
                }
            }
        }
    }

    fun clearImage() {
        selectedImageBytes = null
        _uiState.update { current ->
            current.copy(imageState = ImageUiState())
        }
    }

    fun runInference() {
        val snapshot = _uiState.value
        val input = snapshot.inputText.trim()
        val model = snapshot.selectedModel

        when {
            input.isBlank() -> {
                setError(AppError.Validation(str(R.string.error_input_required)))
                return
            }

            input.length > AppConfig.maxInputChars -> {
                setError(
                    AppError.Validation(
                        str(R.string.error_input_too_long, AppConfig.maxInputChars),
                    ),
                )
                return
            }
        }

        val runner = activeRunner
        if (runner == null || !runner.isInitialized()) {
            setError(AppError.ModelNotReady(model.displayName))
            return
        }

        if (!model.supports(snapshot.selectedMode)) {
            setError(AppError.Validation(str(R.string.error_mode_not_supported)))
            return
        }

        val imageBytesToUse = if (model.capability.supportsImageInput) selectedImageBytes else null
        if (selectedImageBytes != null && !model.capability.supportsImageInput) {
            Logger.i("${model.displayName} は画像非対応のため、画像を無視してテキストのみで推論します。")
        }

        val builtPrompt = promptBuilder.build(
            mode = snapshot.selectedMode,
            inputText = input,
            withImage = imageBytesToUse != null,
        )

        val formatter = formatterRegistry.formatterFor(model)
        val formattedPrompt = formatter.format(builtPrompt)

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    status = UiStatus.Generating,
                    statusMessage = str(R.string.status_generating),
                )
            }

            runCatching {
                withTimeout(AppConfig.inferenceTimeoutMs) {
                    runner.generate(
                        prompt = formattedPrompt,
                        imageBytes = imageBytesToUse,
                    )
                }
            }.onSuccess { output ->
                _uiState.update { current ->
                    current.copy(
                        outputText = output,
                        status = UiStatus.Ready,
                        statusMessage = str(R.string.status_ready),
                    )
                }
            }.onFailure { throwable ->
                setStatusError(throwable)
            }
        }
    }

    fun clearStatusError() {
        val current = _uiState.value
        if (current.status is UiStatus.Error) {
            _uiState.update {
                it.copy(
                    status = UiStatus.Ready,
                    statusMessage = str(R.string.status_ready),
                )
            }
        }
    }

    private fun initializeModel(modelType: ModelType) {
        initializeJob?.cancel()
        initializeJob = viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    status = UiStatus.Loading,
                    statusMessage = str(R.string.status_initializing_model, modelType.displayName),
                )
            }

            runCatching {
                val runner = runnerCache.getOrPut(modelType) {
                    modelRunnerFactory.create(modelType)
                }
                runner.initialize()
                runner
            }.onSuccess { initializedRunner ->
                if (_uiState.value.selectedModel != modelType) {
                    return@onSuccess
                }

                activeRunner = initializedRunner
                _uiState.update { current ->
                    current.copy(
                        status = UiStatus.Ready,
                        statusMessage = str(R.string.status_ready),
                        activeModelPath = initializedRunner.activeModelPath(),
                    )
                }
            }.onFailure { throwable ->
                Logger.e("モデル初期化に失敗: ${modelType.displayName}", throwable)
                setStatusError(throwable)
            }
        }
    }

    private fun invalidateRunner(modelType: ModelType) {
        val removed = runnerCache.remove(modelType)
        removed?.close()
        if (activeRunner?.modelType == modelType) {
            activeRunner = null
        }
    }

    private fun setError(error: AppError) {
        _uiState.update { current ->
            current.copy(
                status = UiStatus.Error(resolveError(KotobaAidException(error))),
                statusMessage = str(R.string.status_error),
            )
        }
    }

    private fun setStatusError(throwable: Throwable) {
        _uiState.update { current ->
            current.copy(
                status = UiStatus.Error(resolveError(throwable)),
                statusMessage = str(R.string.status_error),
            )
        }
    }

    private fun str(@StringRes resId: Int, vararg args: Any): String {
        return strForLanguage(resId, _uiState.value.selectedLanguage, *args)
    }

    private fun strForLanguage(
        @StringRes resId: Int,
        language: AppLanguage,
        vararg args: Any,
    ): String {
        return localizedContext(language).resources.getString(resId, *args)
    }

    private fun resolveError(throwable: Throwable): String {
        return ErrorMessageResolver(localizedContext(_uiState.value.selectedLanguage)).resolve(throwable)
    }

    private fun localizedContext(language: AppLanguage): Context {
        val application = getApplication<Application>()
        val locale = Locale.forLanguageTag(language.languageTag)
        val configuration = Configuration(application.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        return application.createConfigurationContext(configuration)
    }

    override fun onCleared() {
        generationJob?.cancel()
        initializeJob?.cancel()
        runnerCache.values.forEach { runner ->
            runner.close()
        }
        runnerCache.clear()
        super.onCleared()
    }
}
