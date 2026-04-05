package com.kazumaproject.kotobaaid.domain.prompt

import com.kazumaproject.kotobaaid.domain.model.ModelType

interface ModelPromptFormatter {
    fun format(prompt: BuiltPrompt): String
}

class Gemma3nPromptFormatter : ModelPromptFormatter {
    override fun format(prompt: BuiltPrompt): String {
        return buildString {
            appendLine("[システム指示]")
            appendLine(prompt.systemInstruction)
            appendLine()
            appendLine("[ユーザー要求]")
            appendLine(prompt.userPrompt)
            appendLine()
            append("[回答]")
        }
    }
}

class Gemma4PromptFormatter : ModelPromptFormatter {
    override fun format(prompt: BuiltPrompt): String {
        return buildString {
            appendLine("<system>")
            appendLine(prompt.systemInstruction)
            appendLine("</system>")
            appendLine("<user>")
            appendLine(prompt.userPrompt)
            appendLine("</user>")
            append("<assistant>")
        }
    }
}

class ModelPromptFormatterRegistry(
    private val gemma3nFormatter: ModelPromptFormatter = Gemma3nPromptFormatter(),
    private val gemma4Formatter: ModelPromptFormatter = Gemma4PromptFormatter(),
) {
    fun formatterFor(modelType: ModelType): ModelPromptFormatter {
        return when (modelType) {
            ModelType.GEMMA_3N -> gemma3nFormatter
            ModelType.GEMMA_4 -> gemma4Formatter
        }
    }
}
