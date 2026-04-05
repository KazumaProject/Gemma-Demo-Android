package com.kazumaproject.kotobaaid.data.model

import android.content.Context
import android.net.Uri
import com.kazumaproject.kotobaaid.core.AppConfig
import com.kazumaproject.kotobaaid.data.error.AppError
import com.kazumaproject.kotobaaid.data.error.KotobaAidException
import com.kazumaproject.kotobaaid.domain.model.ModelType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class ModelProvisioningRepository(
    private val context: Context,
    private val modelSelectionStore: ModelSelectionStore,
) {
    suspend fun importModelFromUri(modelType: ModelType, uri: Uri): String = withContext(Dispatchers.IO) {
        val targetFile = targetModelFile(modelType)
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.${System.currentTimeMillis()}.tmp")

        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw KotobaAidException(AppError.ModelImportFailed("モデルファイルを開けませんでした。"))

        inputStream.use { input ->
            tempFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        finalizeFileSave(modelType, targetFile, tempFile)
    }

    suspend fun downloadModelFromUrl(modelType: ModelType, urlText: String): String = withContext(Dispatchers.IO) {
        val trimmed = urlText.trim()
        if (!(trimmed.startsWith("https://") || trimmed.startsWith("http://"))) {
            throw KotobaAidException(AppError.InvalidModelUrl("URL は http:// または https:// で始めてください。"))
        }

        val targetFile = targetModelFile(modelType)
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.${System.currentTimeMillis()}.tmp")

        val connection = (URL(trimmed).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 120_000
            requestMethod = "GET"
            instanceFollowRedirects = true
        }

        try {
            connection.connect()
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw KotobaAidException(
                    AppError.ModelDownloadFailed("ダウンロード失敗: HTTP $responseCode"),
                )
            }

            val body = connection.inputStream
                ?: throw KotobaAidException(AppError.ModelDownloadFailed("レスポンス本文を取得できませんでした。"))

            body.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        } finally {
            connection.disconnect()
        }

        finalizeFileSave(modelType, targetFile, tempFile)
    }

    private fun finalizeFileSave(modelType: ModelType, targetFile: File, tempFile: File): String {
        if (!tempFile.exists() || tempFile.length() <= 0L) {
            tempFile.delete()
            throw KotobaAidException(AppError.ModelImportFailed("モデルファイルの保存に失敗しました。"))
        }

        if (targetFile.exists()) {
            targetFile.delete()
        }

        val renamed = tempFile.renameTo(targetFile)
        if (!renamed) {
            tempFile.delete()
            throw KotobaAidException(AppError.ModelImportFailed("モデルファイルの置き換えに失敗しました。"))
        }

        modelSelectionStore.setModelPath(modelType, targetFile.absolutePath)
        return targetFile.absolutePath
    }

    private fun targetModelFile(modelType: ModelType): File {
        val fileName = "${modelType.name.lowercase(Locale.US)}.litertlm"
        return File(AppConfig.modelDirectory(context), fileName)
    }
}
