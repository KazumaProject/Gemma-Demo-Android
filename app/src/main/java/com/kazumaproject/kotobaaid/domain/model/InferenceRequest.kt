package com.kazumaproject.kotobaaid.domain.model

data class InferenceRequest(
    val mode: ProcessingMode,
    val inputText: String,
    val imageBytes: ByteArray? = null,
)
