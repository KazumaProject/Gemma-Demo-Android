package com.kazumaproject.kotobaaid.data.error

import android.content.Context
import com.kazumaproject.kotobaaid.R

class ErrorMessageResolver(
    private val context: Context,
) {
    fun resolve(throwable: Throwable): String {
        return when (throwable) {
            is KotobaAidException -> resolveAppError(throwable.appError)
            else -> throwable.message ?: context.getString(R.string.error_unknown)
        }
    }

    private fun resolveAppError(appError: AppError): String {
        return when (appError) {
            is AppError.Validation -> appError.message
            is AppError.ModelFileMissing -> {
                val joined = appError.expectedPaths.joinToString(separator = "\n")
                context.getString(R.string.error_model_file_missing, appError.modelName, joined)
            }

            is AppError.ModelInitializationFailed -> {
                context.getString(R.string.error_model_init_failed, appError.modelName, appError.detail)
            }

            is AppError.ModelNotReady -> {
                context.getString(R.string.error_model_not_ready, appError.modelName)
            }

            is AppError.ModelImportFailed -> {
                context.getString(R.string.error_model_import_failed, appError.detail)
            }

            is AppError.ModelDownloadFailed -> {
                context.getString(R.string.error_model_download_failed, appError.detail)
            }

            is AppError.InvalidModelUrl -> {
                context.getString(R.string.error_model_url_invalid, appError.detail)
            }

            is AppError.ImageUnsupported -> {
                context.getString(R.string.error_image_unsupported, appError.modelName)
            }

            is AppError.ImageReadFailed -> {
                context.getString(R.string.error_image_read_failed, appError.detail)
            }

            is AppError.GenerationFailed -> {
                context.getString(R.string.error_generation_failed, appError.detail)
            }

            is AppError.Unknown -> {
                appError.detail.ifBlank { context.getString(R.string.error_unknown) }
            }
        }
    }
}
