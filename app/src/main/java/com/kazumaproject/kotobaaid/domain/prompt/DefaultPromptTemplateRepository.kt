package com.kazumaproject.kotobaaid.domain.prompt

import android.content.Context
import com.kazumaproject.kotobaaid.data.model.ModelSelectionStore
import com.kazumaproject.kotobaaid.domain.model.AppLanguage
import com.kazumaproject.kotobaaid.domain.model.ProcessingMode

class DefaultPromptTemplateRepository(
    private val context: Context,
) : PromptTemplateRepository {
    private val selectionStore = ModelSelectionStore(context.applicationContext)

    override fun templateFor(mode: ProcessingMode, withImage: Boolean): PromptTemplate {
        val selectedLanguage = selectionStore.getSelectedLanguage(
            defaultValue = AppLanguage.fromLocaleTag(
                context.resources.configuration.locales[0]?.toLanguageTag(),
            ),
        )
        val isJapanese = selectedLanguage == AppLanguage.JAPANESE

        val outputLanguageConstraint = if (isJapanese) {
            "必ず日本語のみで回答してください。"
        } else {
            "Respond in English only."
        }

        val imageHint = if (isJapanese) {
            if (withImage) {
                "画像が添付されています。必要な場合のみ内容を参照し、本文の意味補助に利用してください。"
            } else {
                "画像は添付されていません。テキストのみを基に処理してください。"
            }
        } else {
            if (withImage) {
                "An image is attached. Refer to it only when needed and use it as context for the text."
            } else {
                "No image is attached. Use text-only inference."
            }
        }

        return when (mode) {
            ProcessingMode.PARAPHRASE -> if (isJapanese) {
                PromptTemplate(
                    systemInstruction = "あなたは日本語の文章支援アシスタントです。丁寧で自然な日本語を出力します。",
                    taskInstruction = "入力文を意味を大きく変えずに短く自然に言い換えてください。$imageHint",
                    outputConstraint = "出力は1案のみ。原文より極端に長くしないでください。補足説明は不要です。$outputLanguageConstraint",
                )
            } else {
                PromptTemplate(
                    systemInstruction = "You are a writing assistant. Produce natural and concise English output.",
                    taskInstruction = "Paraphrase the input while preserving meaning. Keep it short and natural. $imageHint",
                    outputConstraint = "Return one candidate only. Do not add extra explanations. $outputLanguageConstraint",
                )
            }

            ProcessingMode.PROOFREAD -> if (isJapanese) {
                PromptTemplate(
                    systemInstruction = "あなたは日本語の校正者です。意味の維持を最優先します。",
                    taskInstruction = "入力文の誤字脱字や不自然な表現を軽く修正してください。$imageHint",
                    outputConstraint = "修正文のみを返してください。大幅な意訳は避けてください。$outputLanguageConstraint",
                )
            } else {
                PromptTemplate(
                    systemInstruction = "You are a proofreader. Preserve the original meaning.",
                    taskInstruction = "Lightly fix typos and awkward wording in the input. $imageHint",
                    outputConstraint = "Return corrected text only. Avoid major rewriting. $outputLanguageConstraint",
                )
            }

            ProcessingMode.TITLE -> if (isJapanese) {
                PromptTemplate(
                    systemInstruction = "あなたは日本語タイトル作成アシスタントです。",
                    taskInstruction = "入力文の内容に合う短いタイトル候補を作成してください。$imageHint",
                    outputConstraint = "1〜3件を箇条書きで返してください。1件あたり25文字以内を目安にしてください。$outputLanguageConstraint",
                )
            } else {
                PromptTemplate(
                    systemInstruction = "You create concise titles.",
                    taskInstruction = "Generate short title candidates for the input text. $imageHint",
                    outputConstraint = "Return 1 to 3 bullet points. Keep each title concise. $outputLanguageConstraint",
                )
            }

            ProcessingMode.SUMMARY -> if (isJapanese) {
                PromptTemplate(
                    systemInstruction = "あなたは日本語の要約アシスタントです。",
                    taskInstruction = "入力文を短く要約してください。$imageHint",
                    outputConstraint = "2〜4文程度で要点を簡潔にまとめてください。不要な前置きは不要です。$outputLanguageConstraint",
                )
            } else {
                PromptTemplate(
                    systemInstruction = "You are a summarization assistant.",
                    taskInstruction = "Summarize the input text concisely. $imageHint",
                    outputConstraint = "Return a short summary in 2 to 4 sentences. $outputLanguageConstraint",
                )
            }

            ProcessingMode.TRANSLATE_JA_TO_EN -> PromptTemplate(
                systemInstruction = "You are a professional translator from Japanese to English.",
                taskInstruction = "Translate the input Japanese text into natural English. Preserve intent and tone. $imageHint",
                outputConstraint = "Return English translation only. No explanations.",
            )

            ProcessingMode.TRANSLATE_EN_TO_JA -> PromptTemplate(
                systemInstruction = "あなたは英語から日本語への翻訳者です。",
                taskInstruction = "入力された英語文を自然な日本語に翻訳してください。意味とトーンを維持してください。$imageHint",
                outputConstraint = "翻訳結果のみを返してください。補足説明は不要です。",
            )
        }
    }
}
