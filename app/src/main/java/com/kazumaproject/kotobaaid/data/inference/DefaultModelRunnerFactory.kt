package com.kazumaproject.kotobaaid.data.inference

import android.content.Context
import com.kazumaproject.kotobaaid.data.model.ModelSelectionStore
import com.kazumaproject.kotobaaid.domain.inference.AiModelRunner
import com.kazumaproject.kotobaaid.domain.inference.ModelRunnerFactory
import com.kazumaproject.kotobaaid.domain.model.ModelType

class DefaultModelRunnerFactory(
    context: Context,
    modelSelectionStore: ModelSelectionStore,
) : ModelRunnerFactory {
    private val appContext = context.applicationContext
    private val resolver = ModelFileResolver(appContext, modelSelectionStore)

    override fun create(modelType: ModelType): AiModelRunner {
        return when (modelType) {
            ModelType.GEMMA_3N -> Gemma3nRunner(appContext, resolver)
            ModelType.GEMMA_4 -> Gemma4Runner(appContext, resolver)
        }
    }
}
