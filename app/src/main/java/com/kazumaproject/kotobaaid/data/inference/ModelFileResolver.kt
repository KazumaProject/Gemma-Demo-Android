package com.kazumaproject.kotobaaid.data.inference

import android.content.Context
import com.kazumaproject.kotobaaid.core.AppConfig
import com.kazumaproject.kotobaaid.data.error.AppError
import com.kazumaproject.kotobaaid.data.error.KotobaAidException
import com.kazumaproject.kotobaaid.data.model.ModelSelectionStore
import com.kazumaproject.kotobaaid.domain.model.ModelType
import java.io.File

class ModelFileResolver(
    private val context: Context,
    private val modelSelectionStore: ModelSelectionStore,
) {
    fun resolve(modelType: ModelType): File {
        val modelDir = AppConfig.modelDirectory(context)
        val persistedPath = modelSelectionStore.getModelPath(modelType)
        if (persistedPath != null) {
            val persistedFile = File(persistedPath)
            if (persistedFile.exists()) {
                return persistedFile
            }
            modelSelectionStore.clearModelPath(modelType)
        }

        val candidates = modelType.modelFileCandidates.map { candidateName ->
            File(modelDir, candidateName)
        }

        val found = candidates.firstOrNull { it.exists() }
        if (found != null) {
            modelSelectionStore.setModelPath(modelType, found.absolutePath)
            return found
        }

        val expected = buildList {
            if (!persistedPath.isNullOrBlank()) {
                add(persistedPath)
            }
            addAll(candidates.map { it.absolutePath })
        }

        throw KotobaAidException(
                AppError.ModelFileMissing(
                    modelName = modelType.displayName,
                    expectedPaths = expected,
                ),
            )
    }

    fun expectedPaths(modelType: ModelType): List<String> {
        val modelDir = AppConfig.modelDirectory(context)
        return modelType.modelFileCandidates.map { candidateName ->
            File(modelDir, candidateName).absolutePath
        }
    }
}
