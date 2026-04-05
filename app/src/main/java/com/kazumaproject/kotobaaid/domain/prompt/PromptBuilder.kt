package com.kazumaproject.kotobaaid.domain.prompt

import com.kazumaproject.kotobaaid.domain.model.ProcessingMode

class PromptBuilder(
    private val repository: PromptTemplateRepository,
) {
    fun build(
        mode: ProcessingMode,
        inputText: String,
        withImage: Boolean,
    ): BuiltPrompt {
        val normalizedInput = inputText.trim()
        val template = repository.templateFor(mode, withImage)

        val userPrompt = buildString {
            appendLine(template.taskInstruction)
            appendLine(template.outputConstraint)
            appendLine()
            appendLine("入力文:")
            appendLine(normalizedInput)
        }.trim()

        return BuiltPrompt(
            systemInstruction = template.systemInstruction,
            userPrompt = userPrompt,
        )
    }
}
