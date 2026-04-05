package com.kazumaproject.kotobaaid.data.inference

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.kazumaproject.kotobaaid.core.Logger
import com.kazumaproject.kotobaaid.data.error.AppError
import com.kazumaproject.kotobaaid.data.error.KotobaAidException
import com.kazumaproject.kotobaaid.domain.inference.AiModelRunner
import com.kazumaproject.kotobaaid.domain.model.ModelType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

abstract class BaseLiteRtLmRunner(
    private val context: Context,
    override val modelType: ModelType,
    private val modelFileResolver: ModelFileResolver,
) : AiModelRunner {
    private val initializeMutex = Mutex()

    private var engine: Engine? = null
    private var modelPath: String? = null
    private var initialized = false

    override fun isInitialized(): Boolean = initialized

    override fun activeModelPath(): String? = modelPath

    override suspend fun initialize() {
        initializeMutex.withLock {
            if (initialized && engine != null) {
                return
            }

            val resolvedModel = modelFileResolver.resolve(modelType)
            modelPath = resolvedModel.absolutePath

            val gpuConfig = buildEngineConfig(
                modelPath = resolvedModel.absolutePath,
                backend = Backend.GPU(),
            )

            val fallbackConfig = buildEngineConfig(
                modelPath = resolvedModel.absolutePath,
                backend = Backend.CPU(),
            )

            engine?.close()
            engine = null

            engine = try {
                Logger.i("${modelType.displayName}: GPU backend で初期化します。")
                initEngine(gpuConfig)
            } catch (gpuError: Throwable) {
                Logger.w("${modelType.displayName}: GPU初期化に失敗。CPUへフォールバックします。", gpuError)
                initEngine(fallbackConfig)
            }

            initialized = true
        }
    }

    private fun buildEngineConfig(modelPath: String, backend: Backend): EngineConfig {
        return EngineConfig(
            modelPath = modelPath,
            backend = backend,
            visionBackend = backend,
            cacheDir = context.cacheDir.absolutePath,
        )
    }

    private fun initEngine(config: EngineConfig): Engine {
        val candidate = Engine(config)
        candidate.initialize()
        return candidate
    }

    override suspend fun generate(prompt: String, imageBytes: ByteArray?): String {
        if (!initialized || engine == null) {
            throw KotobaAidException(AppError.ModelNotReady(modelType.displayName))
        }

        if (imageBytes != null && !modelType.capability.supportsImageInput) {
            throw KotobaAidException(AppError.ImageUnsupported(modelType.displayName))
        }

        return withContext(Dispatchers.Default) {
            val activeEngine = engine
                ?: throw KotobaAidException(AppError.ModelNotReady(modelType.displayName))

            activeEngine.createConversation().use { conversation ->
                val message = if (imageBytes != null) {
                    val content = Contents.of(
                        Content.ImageBytes(imageBytes),
                        Content.Text(prompt),
                    )
                    conversation.sendMessage(content)
                } else {
                    conversation.sendMessage(prompt)
                }

                extractText(message)
            }
        }
    }

    private fun extractText(message: Message): String {
        return message.contents.contents
            .filterIsInstance<Content.Text>()
            .joinToString(separator = "") { content -> content.text }
            .trim()
    }

    override fun close() {
        initialized = false
        modelPath = null
        engine?.close()
        engine = null
    }
}
