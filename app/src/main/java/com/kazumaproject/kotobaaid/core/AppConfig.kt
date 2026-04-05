package com.kazumaproject.kotobaaid.core

import android.content.Context
import java.io.File

object AppConfig {
    const val appName = "KotobaAid"
    const val modelDirName = "models"
    const val maxInputChars = 1200
    const val maxImageBytes = 8 * 1024 * 1024
    const val inferenceTimeoutMs = 120_000L
    const val logTag = "KotobaAid"

    fun modelDirectory(context: Context): File {
        val externalBase = context.getExternalFilesDir(null)
        val baseDir = externalBase ?: context.filesDir
        val modelDir = File(baseDir, modelDirName)
        if (!modelDir.exists()) {
            modelDir.mkdirs()
        }
        return modelDir
    }
}
