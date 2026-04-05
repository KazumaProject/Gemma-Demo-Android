package com.kazumaproject.kotobaaid.ui.state

import com.kazumaproject.kotobaaid.core.AppConfig
import com.kazumaproject.kotobaaid.domain.model.AppLanguage
import com.kazumaproject.kotobaaid.domain.model.ModelType
import com.kazumaproject.kotobaaid.domain.model.ProcessingMode

data class MainUiState(
    val selectedMode: ProcessingMode = ProcessingMode.PARAPHRASE,
    val selectedModel: ModelType = ModelType.GEMMA_3N,
    val selectedLanguage: AppLanguage = AppLanguage.JAPANESE,
    val inputText: String = "",
    val outputText: String = "",
    val downloadUrl: String = "",
    val isCameraOpen: Boolean = false,
    val cameraIsProcessing: Boolean = false,
    val cameraDetectedText: String = "",
    val cameraErrorText: String? = null,
    val imageState: ImageUiState = ImageUiState(),
    val status: UiStatus = UiStatus.Loading,
    val statusMessage: String = "",
    val activeModelPath: String? = null,
    val inputLimit: Int = AppConfig.maxInputChars,
) {
    val supportsImageInput: Boolean
        get() = selectedModel.capability.supportsImageInput

    val isBusy: Boolean
        get() = status == UiStatus.Loading || status == UiStatus.Generating
}
