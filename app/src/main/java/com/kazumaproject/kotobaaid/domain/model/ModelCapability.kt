package com.kazumaproject.kotobaaid.domain.model

data class ModelCapability(
    val supportsTextGeneration: Boolean,
    val supportsImageInput: Boolean,
    val supportsTitleGeneration: Boolean,
    val supportsSummarization: Boolean,
)

enum class ModelImplementationStatus {
    FULLY_IMPLEMENTED,
    ADAPTER_FOCUSED,
}
