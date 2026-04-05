package com.kazumaproject.kotobaaid.data.model

import android.content.Context
import com.kazumaproject.kotobaaid.domain.model.AppLanguage
import com.kazumaproject.kotobaaid.domain.model.ModelType

class ModelSelectionStore(
    context: Context,
) {
    private val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getSelectedModelType(defaultValue: ModelType = ModelType.GEMMA_3N): ModelType {
        val raw = prefs.getString(KEY_SELECTED_MODEL, defaultValue.name)
        return runCatching { ModelType.valueOf(raw ?: defaultValue.name) }
            .getOrElse { defaultValue }
    }

    fun setSelectedModelType(modelType: ModelType) {
        prefs.edit().putString(KEY_SELECTED_MODEL, modelType.name).apply()
    }

    fun getSelectedLanguage(defaultValue: AppLanguage): AppLanguage {
        val raw = prefs.getString(KEY_SELECTED_LANGUAGE, defaultValue.name)
        return AppLanguage.fromStoredValue(raw, defaultValue)
    }

    fun setSelectedLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_SELECTED_LANGUAGE, language.name).apply()
    }

    fun getModelPath(modelType: ModelType): String? {
        return prefs.getString(modelPathKey(modelType), null)
    }

    fun setModelPath(modelType: ModelType, absolutePath: String) {
        prefs.edit().putString(modelPathKey(modelType), absolutePath).apply()
    }

    fun clearModelPath(modelType: ModelType) {
        prefs.edit().remove(modelPathKey(modelType)).apply()
    }

    private fun modelPathKey(modelType: ModelType): String {
        return "${KEY_MODEL_PATH_PREFIX}_${modelType.name}"
    }

    companion object {
        private const val PREF_NAME = "kotobaaid_model_prefs"
        private const val KEY_SELECTED_MODEL = "selected_model"
        private const val KEY_SELECTED_LANGUAGE = "selected_language"
        private const val KEY_MODEL_PATH_PREFIX = "model_path"
    }
}
