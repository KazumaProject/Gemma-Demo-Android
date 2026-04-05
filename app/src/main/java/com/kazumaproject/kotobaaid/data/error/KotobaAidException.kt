package com.kazumaproject.kotobaaid.data.error

class KotobaAidException(
    val appError: AppError,
    cause: Throwable? = null,
) : Exception(appError.toDisplayMessage(), cause)

fun AppError.toDisplayMessage(): String {
    return when (this) {
        is AppError.Validation -> message
        is AppError.ModelFileMissing -> {
            val pathHint = expectedPaths.joinToString(separator = "\n")
            "${modelName} のモデルファイルが見つかりません。次の場所を確認してください。\n$pathHint"
        }

        is AppError.ModelInitializationFailed -> "${modelName} の初期化に失敗しました: $detail"
        is AppError.ModelNotReady -> "${modelName} はまだ初期化されていません。"
        is AppError.ModelImportFailed -> "モデル読み込みに失敗しました: $detail"
        is AppError.ModelDownloadFailed -> "モデルダウンロードに失敗しました: $detail"
        is AppError.InvalidModelUrl -> "モデルURLが不正です: $detail"
        is AppError.ImageUnsupported -> "${modelName} は画像入力に対応していません。"
        is AppError.ImageReadFailed -> "画像の読み込みに失敗しました: $detail"
        is AppError.GenerationFailed -> "生成に失敗しました: $detail"
        is AppError.Unknown -> "不明なエラーが発生しました: $detail"
    }
}
