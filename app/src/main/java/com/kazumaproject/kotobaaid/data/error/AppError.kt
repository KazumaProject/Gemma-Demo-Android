package com.kazumaproject.kotobaaid.data.error

sealed class AppError {
    data class Validation(val message: String) : AppError()
    data class ModelFileMissing(val modelName: String, val expectedPaths: List<String>) : AppError()
    data class ModelInitializationFailed(val modelName: String, val detail: String) : AppError()
    data class ModelNotReady(val modelName: String) : AppError()
    data class ModelImportFailed(val detail: String) : AppError()
    data class ModelDownloadFailed(val detail: String) : AppError()
    data class InvalidModelUrl(val detail: String) : AppError()
    data class ImageUnsupported(val modelName: String) : AppError()
    data class ImageReadFailed(val detail: String) : AppError()
    data class GenerationFailed(val detail: String) : AppError()
    data class Unknown(val detail: String) : AppError()
}
