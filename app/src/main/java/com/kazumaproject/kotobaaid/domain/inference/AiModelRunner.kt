package com.kazumaproject.kotobaaid.domain.inference

import com.kazumaproject.kotobaaid.domain.model.ModelType
import java.io.Closeable

interface AiModelRunner : Closeable {
    val modelType: ModelType

    suspend fun initialize()

    suspend fun generate(
        prompt: String,
        imageBytes: ByteArray? = null,
    ): String

    fun isInitialized(): Boolean

    fun activeModelPath(): String?
}
