package com.kazumaproject.kotobaaid.ui.text

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kazumaproject.kotobaaid.R
import com.kazumaproject.kotobaaid.domain.model.ProcessingMode

@Composable
fun ProcessingMode.label(): String {
    return when (this) {
        ProcessingMode.PARAPHRASE -> stringResource(R.string.mode_paraphrase)
        ProcessingMode.PROOFREAD -> stringResource(R.string.mode_proofread)
        ProcessingMode.TITLE -> stringResource(R.string.mode_title)
        ProcessingMode.SUMMARY -> stringResource(R.string.mode_summary)
        ProcessingMode.TRANSLATE_JA_TO_EN -> stringResource(R.string.mode_translate_ja_to_en)
        ProcessingMode.TRANSLATE_EN_TO_JA -> stringResource(R.string.mode_translate_en_to_ja)
    }
}

@Composable
fun ProcessingMode.description(): String {
    return when (this) {
        ProcessingMode.PARAPHRASE -> stringResource(R.string.mode_desc_paraphrase)
        ProcessingMode.PROOFREAD -> stringResource(R.string.mode_desc_proofread)
        ProcessingMode.TITLE -> stringResource(R.string.mode_desc_title)
        ProcessingMode.SUMMARY -> stringResource(R.string.mode_desc_summary)
        ProcessingMode.TRANSLATE_JA_TO_EN -> stringResource(R.string.mode_desc_translate_ja_to_en)
        ProcessingMode.TRANSLATE_EN_TO_JA -> stringResource(R.string.mode_desc_translate_en_to_ja)
    }
}
