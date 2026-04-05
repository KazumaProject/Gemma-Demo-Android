package com.kazumaproject.kotobaaid.domain.prompt

import com.kazumaproject.kotobaaid.domain.model.ProcessingMode
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {

    private val builder = PromptBuilder(
        repository = object : PromptTemplateRepository {
            override fun templateFor(mode: ProcessingMode, withImage: Boolean): PromptTemplate {
                val imageHint = if (withImage) {
                    "画像が添付されています"
                } else {
                    "画像は添付されていません"
                }

                return when (mode) {
                    ProcessingMode.PARAPHRASE -> PromptTemplate(
                        systemInstruction = "sys-paraphrase",
                        taskInstruction = "入力を言い換える。$imageHint",
                        outputConstraint = "出力は1案のみ",
                    )

                    ProcessingMode.PROOFREAD -> PromptTemplate(
                        systemInstruction = "sys-proofread",
                        taskInstruction = "入力を校正する。$imageHint",
                        outputConstraint = "修正文のみ",
                    )

                    ProcessingMode.TITLE -> PromptTemplate(
                        systemInstruction = "sys-title",
                        taskInstruction = "タイトル候補を作る。$imageHint",
                        outputConstraint = "1〜3件",
                    )

                    ProcessingMode.SUMMARY -> PromptTemplate(
                        systemInstruction = "sys-summary",
                        taskInstruction = "要約する。$imageHint",
                        outputConstraint = "2〜4文",
                    )

                    ProcessingMode.TRANSLATE_JA_TO_EN -> PromptTemplate(
                        systemInstruction = "sys-ja-en",
                        taskInstruction = "日英翻訳する。$imageHint",
                        outputConstraint = "英語のみ",
                    )

                    ProcessingMode.TRANSLATE_EN_TO_JA -> PromptTemplate(
                        systemInstruction = "sys-en-ja",
                        taskInstruction = "英日翻訳する。$imageHint",
                        outputConstraint = "日本語のみ",
                    )
                }
            }
        },
    )

    @Test
    fun paraphrasePrompt_includesInputAndConstraint() {
        val prompt = builder.build(
            mode = ProcessingMode.PARAPHRASE,
            inputText = "これはテスト文です。",
            withImage = false,
        )

        assertTrue(prompt.userPrompt.contains("入力文:"))
        assertTrue(prompt.userPrompt.contains("これはテスト文です。"))
        assertTrue(prompt.userPrompt.contains("出力は1案のみ"))
    }

    @Test
    fun titlePrompt_mentionsOneToThreeCandidates() {
        val prompt = builder.build(
            mode = ProcessingMode.TITLE,
            inputText = "長文からタイトルを生成したい",
            withImage = true,
        )

        assertTrue(prompt.userPrompt.contains("1〜3件"))
        assertTrue(prompt.userPrompt.contains("画像が添付されています"))
    }
}
