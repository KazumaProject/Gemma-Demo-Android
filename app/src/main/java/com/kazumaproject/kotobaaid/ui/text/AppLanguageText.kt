package com.kazumaproject.kotobaaid.ui.text

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kazumaproject.kotobaaid.R
import com.kazumaproject.kotobaaid.domain.model.AppLanguage

@Composable
fun AppLanguage.label(): String {
    return when (this) {
        AppLanguage.JAPANESE -> stringResource(R.string.language_japanese)
        AppLanguage.ENGLISH -> stringResource(R.string.language_english)
    }
}
