package com.kazumaproject.kotobaaid.domain.model

enum class AppLanguage(
    val languageTag: String,
) {
    JAPANESE("ja"),
    ENGLISH("en");

    companion object {
        fun fromStoredValue(raw: String?, defaultValue: AppLanguage): AppLanguage {
            return entries.firstOrNull { it.name == raw } ?: defaultValue
        }

        fun fromLocaleTag(languageTag: String?): AppLanguage {
            return if (languageTag?.startsWith("en", ignoreCase = true) == true) {
                ENGLISH
            } else {
                JAPANESE
            }
        }
    }
}
