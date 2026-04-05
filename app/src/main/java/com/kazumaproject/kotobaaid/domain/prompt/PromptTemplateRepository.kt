package com.kazumaproject.kotobaaid.domain.prompt

import com.kazumaproject.kotobaaid.domain.model.ProcessingMode

data class PromptTemplate(
    val systemInstruction: String,
    val taskInstruction: String,
    val outputConstraint: String,
)

data class BuiltPrompt(
    val systemInstruction: String,
    val userPrompt: String,
)

interface PromptTemplateRepository {
    fun templateFor(mode: ProcessingMode, withImage: Boolean): PromptTemplate
}
