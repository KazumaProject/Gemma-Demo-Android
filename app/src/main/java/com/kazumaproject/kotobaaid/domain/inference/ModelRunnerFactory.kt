package com.kazumaproject.kotobaaid.domain.inference

import com.kazumaproject.kotobaaid.domain.model.ModelType

interface ModelRunnerFactory {
    fun create(modelType: ModelType): AiModelRunner
}
