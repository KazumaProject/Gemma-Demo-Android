package com.kazumaproject.kotobaaid.domain.model

import org.junit.Assert.assertTrue
import org.junit.Test

class ModelSupportTest {

    @Test
    fun gemma3n_supportsImageInput() {
        assertTrue(ModelType.GEMMA_3N.capability.supportsImageInput)
    }

    @Test
    fun gemma4_supportsImageInputWhenVisionModelLoaded() {
        assertTrue(ModelType.GEMMA_4.capability.supportsImageInput)
    }

    @Test
    fun everyModel_supportsTitleAndSummaryInThisDesign() {
        ModelType.entries.forEach { modelType ->
            assertTrue(modelType.supports(ProcessingMode.TITLE))
            assertTrue(modelType.supports(ProcessingMode.SUMMARY))
        }
    }
}
