package com.kazumaproject.kotobaaid.data.inference

import android.content.Context
import com.kazumaproject.kotobaaid.domain.model.ModelType

class Gemma4Runner(
    context: Context,
    modelFileResolver: ModelFileResolver,
) : BaseLiteRtLmRunner(
    context = context,
    modelType = ModelType.GEMMA_4,
    modelFileResolver = modelFileResolver,
)
