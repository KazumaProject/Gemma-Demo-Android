package com.kazumaproject.kotobaaid.domain.model

enum class ModelType(
    val displayName: String,
    val capability: ModelCapability,
    val modelFileCandidates: List<String>,
    val implementationStatus: ModelImplementationStatus,
) {
    GEMMA_3N(
        displayName = "Gemma 3n",
        capability = ModelCapability(
            supportsTextGeneration = true,
            supportsImageInput = true,
            supportsTitleGeneration = true,
            supportsSummarization = true,
        ),
        modelFileCandidates = listOf(
            "gemma-3n-E2B-it-litert-lm.litertlm",
            "gemma-3n-e2b-it-litert-lm.litertlm",
            "gemma-3n-E2B-it.litertlm",
            "gemma-3n-e2b-it.litertlm",
        ),
        implementationStatus = ModelImplementationStatus.FULLY_IMPLEMENTED,
    ),
    GEMMA_4(
        displayName = "Gemma 4",
        capability = ModelCapability(
            supportsTextGeneration = true,
            supportsImageInput = true,
            supportsTitleGeneration = true,
            supportsSummarization = true,
        ),
        modelFileCandidates = listOf(
            "gemma-4-E2B-it-litert-lm.litertlm",
            "gemma-4-e2b-it-litert-lm.litertlm",
            "gemma-4-E2B-it.litertlm",
            "gemma-4-e2b-it.litertlm",
        ),
        implementationStatus = ModelImplementationStatus.ADAPTER_FOCUSED,
    ),
}
