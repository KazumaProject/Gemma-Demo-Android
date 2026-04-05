package com.kazumaproject.kotobaaid.ui.state

import android.net.Uri

data class ImageUiState(
    val uri: Uri? = null,
    val mimeType: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)
