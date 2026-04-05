package com.kazumaproject.kotobaaid.data.image

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.kazumaproject.kotobaaid.core.AppConfig
import com.kazumaproject.kotobaaid.data.error.AppError
import com.kazumaproject.kotobaaid.data.error.KotobaAidException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class ImageAttachment(
    val uri: Uri,
    val mimeType: String,
    val bytes: ByteArray,
)

class ImageAttachmentRepository(
    private val context: Context,
) {
    private val allowedMimeTypes = setOf("image/jpeg", "image/png")

    suspend fun load(uri: Uri): ImageAttachment = withContext(Dispatchers.IO) {
        val mimeType = detectMimeType(uri)
            ?: throw KotobaAidException(AppError.ImageReadFailed("MIME type を判定できませんでした。"))

        if (mimeType !in allowedMimeTypes) {
            throw KotobaAidException(
                AppError.ImageReadFailed(
                    "対応形式は JPEG / PNG のみです。選択された形式: $mimeType",
                ),
            )
        }

        val bytes = context.contentResolver.openInputStream(uri)?.use { inputStream ->
            inputStream.readBytes()
        } ?: throw KotobaAidException(AppError.ImageReadFailed("画像ストリームの読み込みに失敗しました。"))

        if (bytes.isEmpty()) {
            throw KotobaAidException(AppError.ImageReadFailed("画像データが空です。"))
        }

        if (bytes.size > AppConfig.maxImageBytes) {
            throw KotobaAidException(
                AppError.ImageReadFailed(
                    "画像サイズが大きすぎます。上限は ${AppConfig.maxImageBytes / (1024 * 1024)}MB です。",
                ),
            )
        }

        ImageAttachment(
            uri = uri,
            mimeType = mimeType,
            bytes = bytes,
        )
    }

    private fun detectMimeType(uri: Uri): String? {
        context.contentResolver.getType(uri)
            ?.lowercase(Locale.US)
            ?.let { return it }

        val extensionFromUrl = MimeTypeMap.getFileExtensionFromUrl(uri.toString())
            ?.lowercase(Locale.US)
            .orEmpty()
        if (extensionFromUrl.isNotBlank()) {
            MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(extensionFromUrl)
                ?.lowercase(Locale.US)
                ?.let { return it }
        }

        val extensionFromPath = uri.lastPathSegment
            ?.substringAfterLast('.', "")
            ?.lowercase(Locale.US)
            .orEmpty()
        if (extensionFromPath.isNotBlank()) {
            MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(extensionFromPath)
                ?.lowercase(Locale.US)
                ?.let { return it }
        }

        return context.contentResolver.openInputStream(uri)?.use { inputStream ->
            val header = ByteArray(8)
            val read = inputStream.read(header)
            if (read >= 8 && isPngHeader(header)) {
                "image/png"
            } else if (read >= 3 && isJpegHeader(header)) {
                "image/jpeg"
            } else {
                null
            }
        }
    }

    private fun isJpegHeader(header: ByteArray): Boolean {
        return header[0] == 0xFF.toByte() &&
            header[1] == 0xD8.toByte() &&
            header[2] == 0xFF.toByte()
    }

    private fun isPngHeader(header: ByteArray): Boolean {
        val pngHeader = byteArrayOf(
            0x89.toByte(),
            0x50,
            0x4E,
            0x47,
            0x0D,
            0x0A,
            0x1A,
            0x0A,
        )
        return header.copyOfRange(0, 8).contentEquals(pngHeader)
    }
}
