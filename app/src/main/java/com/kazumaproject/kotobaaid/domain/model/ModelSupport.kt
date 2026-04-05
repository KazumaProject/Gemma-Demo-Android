package com.kazumaproject.kotobaaid.domain.model

fun ModelType.supports(mode: ProcessingMode): Boolean {
    return when (mode) {
        ProcessingMode.PARAPHRASE -> capability.supportsTextGeneration
        ProcessingMode.PROOFREAD -> capability.supportsTextGeneration
        ProcessingMode.TITLE -> capability.supportsTitleGeneration
        ProcessingMode.SUMMARY -> capability.supportsSummarization
        ProcessingMode.TRANSLATE_JA_TO_EN -> capability.supportsTextGeneration
        ProcessingMode.TRANSLATE_EN_TO_JA -> capability.supportsTextGeneration
    }
}
