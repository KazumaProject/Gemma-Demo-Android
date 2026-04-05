package com.kazumaproject.kotobaaid.data.inference

import android.content.Context
import com.kazumaproject.kotobaaid.domain.model.ModelType

class Gemma3nRunner(
    context: Context,
    modelFileResolver: ModelFileResolver,
) : BaseLiteRtLmRunner(
    context = context,
    modelType = ModelType.GEMMA_3N,
    modelFileResolver = modelFileResolver,
)
