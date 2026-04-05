package com.kazumaproject.kotobaaid.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.kazumaproject.kotobaaid.R
import com.kazumaproject.kotobaaid.core.AppConfig
import com.kazumaproject.kotobaaid.data.inference.DefaultModelRunnerFactory
import com.kazumaproject.kotobaaid.data.model.ModelSelectionStore
import com.kazumaproject.kotobaaid.domain.inference.AiModelRunner
import com.kazumaproject.kotobaaid.domain.model.AppLanguage
import com.kazumaproject.kotobaaid.domain.model.ModelType
import com.kazumaproject.kotobaaid.domain.prompt.BuiltPrompt
import com.kazumaproject.kotobaaid.domain.prompt.ModelPromptFormatterRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class ScreenOverlayService : Service() {

    private data class OverlayViews(
        val root: View,
        val titleText: TextView,
        val promptInput: EditText,
        val runButton: Button,
        val progressBar: ProgressBar,
        val statusText: TextView,
        val detectedText: TextView,
        val resultText: TextView,
        val copyButton: Button,
        val speakButton: Button,
        val closeIconButton: ImageButton,
        val closeButton: Button,
    )

    companion object {
        const val ACTION_START = "com.kazumaproject.kotobaaid.overlay.action.START"
        const val ACTION_STOP = "com.kazumaproject.kotobaaid.overlay.action.STOP"

        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_RESULT_DATA = "extra_result_data"
        private const val EXTRA_INITIAL_PROMPT = "extra_initial_prompt"

        private const val NOTIFICATION_CHANNEL_ID = "screen_overlay_channel"
        private const val NOTIFICATION_ID = 20260405

        fun createStartIntent(
            context: Context,
            resultCode: Int,
            resultData: Intent,
            initialPrompt: String,
        ): Intent {
            return Intent(context, ScreenOverlayService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, resultData)
                putExtra(EXTRA_INITIAL_PROMPT, initialPrompt)
            }
        }

        fun createStopIntent(context: Context): Intent {
            return Intent(context, ScreenOverlayService::class.java).apply {
                action = ACTION_STOP
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val modelSelectionStore by lazy { ModelSelectionStore(applicationContext) }
    private val modelRunnerFactory by lazy { DefaultModelRunnerFactory(applicationContext, modelSelectionStore) }
    private val formatterRegistry by lazy { ModelPromptFormatterRegistry() }

    private val textRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val runnerCache = mutableMapOf<ModelType, AiModelRunner>()

    private lateinit var windowManager: WindowManager
    private lateinit var mediaProjectionManager: MediaProjectionManager

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private var overlayViews: OverlayViews? = null
    private var captureJob: Job? = null

    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady: Boolean = false

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        mediaProjectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        createNotificationChannel()
        initializeTts()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_STOP -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun handleStart(intent: Intent) {
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val resultData = getResultData(intent)
        val initialPrompt = intent.getStringExtra(EXTRA_INITIAL_PROMPT).orEmpty()

        if (resultCode == 0 || resultData == null) {
            Toast.makeText(this, getString(R.string.error_overlay_projection_failed), Toast.LENGTH_SHORT).show()
            stopSelf()
            return
        }

        startInForeground()

        if (!ensureProjection(resultCode, resultData)) {
            Toast.makeText(this, getString(R.string.error_overlay_projection_failed), Toast.LENGTH_SHORT).show()
            stopSelf()
            return
        }

        showOverlay(initialPrompt)
    }

    private fun ensureProjection(resultCode: Int, resultData: Intent): Boolean {
        if (mediaProjection != null) {
            return true
        }

        val projection = runCatching {
            mediaProjectionManager.getMediaProjection(resultCode, resultData)
        }.getOrNull() ?: return false

        projection.registerCallback(
            object : MediaProjection.Callback() {
                override fun onStop() {
                    stopSelf()
                }
            },
            Handler(Looper.getMainLooper()),
        )

        mediaProjection = projection
        return true
    }

    private fun showOverlay(initialPrompt: String) {
        val existing = overlayViews
        if (existing != null) {
            if (existing.promptInput.text.isNullOrBlank() && initialPrompt.isNotBlank()) {
                existing.promptInput.setText(initialPrompt)
            }
            return
        }

        val root = LayoutInflater.from(this).inflate(R.layout.view_screen_overlay, null)
        val views = OverlayViews(
            root = root,
            titleText = root.findViewById(R.id.textOverlayTitle),
            promptInput = root.findViewById(R.id.editOverlayPrompt),
            runButton = root.findViewById(R.id.buttonOverlayRun),
            progressBar = root.findViewById(R.id.progressOverlay),
            statusText = root.findViewById(R.id.textOverlayStatus),
            detectedText = root.findViewById(R.id.textOverlayDetected),
            resultText = root.findViewById(R.id.textOverlayResult),
            copyButton = root.findViewById(R.id.buttonOverlayCopy),
            speakButton = root.findViewById(R.id.buttonOverlaySpeak),
            closeIconButton = root.findViewById(R.id.buttonOverlayCloseIcon),
            closeButton = root.findViewById(R.id.buttonOverlayClose),
        )

        views.titleText.text = getString(R.string.overlay_title)
        views.promptInput.setText(initialPrompt)
        views.statusText.text = getString(R.string.message_overlay_idle)
        views.detectedText.text = ""
        views.resultText.text = ""

        views.runButton.setOnClickListener {
            val prompt = views.promptInput.text?.toString()?.trim().orEmpty()
            runSingleCaptureAndAnalyze(prompt, views)
        }

        val closeAction: (View) -> Unit = {
            stopSelf()
        }
        views.closeIconButton.setOnClickListener(closeAction)
        views.closeButton.setOnClickListener(closeAction)

        views.copyButton.setOnClickListener {
            val text = views.resultText.text?.toString().orEmpty()
            if (text.isNotBlank()) {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("overlay_result", text))
                Toast.makeText(this, getString(R.string.snackbar_output_copied), Toast.LENGTH_SHORT).show()
            }
        }

        views.speakButton.setOnClickListener {
            val text = views.resultText.text?.toString().orEmpty()
            if (text.isNotBlank()) {
                speakText(text)
            }
        }

        val layoutParams = buildOverlayLayoutParams()
        windowManager.addView(root, layoutParams)
        overlayViews = views
    }

    private fun runSingleCaptureAndAnalyze(
        promptText: String,
        views: OverlayViews,
    ) {
        captureJob?.cancel()
        captureJob = serviceScope.launch {
            setProcessingUi(views, isProcessing = true)
            views.statusText.text = getString(R.string.message_overlay_capturing)
            views.detectedText.text = ""
            views.resultText.text = ""

            val screenshot = runCatching { captureOneFrame() }.getOrElse {
                setProcessingUi(views, isProcessing = false)
                views.statusText.text = getString(R.string.error_overlay_capture_failed)
                return@launch
            }

            views.statusText.text = getString(R.string.message_overlay_ocr_running)
            val detectedText = runCatching { extractTextFromBitmap(screenshot) }.getOrElse { "" }
            views.detectedText.text = if (detectedText.isBlank()) {
                getString(R.string.message_overlay_no_text_detected)
            } else {
                detectedText
            }

            views.statusText.text = getString(R.string.message_overlay_inference_running)
            val result = runCatching {
                generateFromScreen(
                    userPrompt = promptText,
                    detectedText = detectedText,
                    screenshot = screenshot,
                )
            }.getOrElse { throwable ->
                setProcessingUi(views, isProcessing = false)
                views.statusText.text = getString(
                    R.string.error_overlay_inference_failed,
                    throwable.message ?: getString(R.string.error_unknown),
                )
                return@launch
            }

            views.resultText.text = result
            views.statusText.text = getString(R.string.message_overlay_done)
            setProcessingUi(views, isProcessing = false)
            speakText(result)
        }
    }

    private suspend fun generateFromScreen(
        userPrompt: String,
        detectedText: String,
        screenshot: Bitmap,
    ): String = withContext(Dispatchers.Default) {
        val selectedModel = modelSelectionStore.getSelectedModelType(ModelType.GEMMA_3N)
        val runner = runnerCache.getOrPut(selectedModel) {
            modelRunnerFactory.create(selectedModel)
        }

        if (!runner.isInitialized()) {
            runner.initialize()
        }

        val formattedPrompt = formatterRegistry.formatterFor(selectedModel).format(
            buildScreenPrompt(
                userPrompt = userPrompt,
                detectedText = detectedText,
            ),
        )

        val imageBytes = if (selectedModel.capability.supportsImageInput) {
            screenshot.toJpegBytes(90)
        } else {
            null
        }

        runner.generate(
            prompt = formattedPrompt,
            imageBytes = imageBytes,
        )
    }

    private fun buildScreenPrompt(
        userPrompt: String,
        detectedText: String,
    ): BuiltPrompt {
        val selectedLanguage = modelSelectionStore.getSelectedLanguage(
            defaultValue = AppLanguage.fromLocaleTag(
                resources.configuration.locales[0]?.toLanguageTag(),
            ),
        )
        val isJapanese = selectedLanguage == AppLanguage.JAPANESE
        val normalizedPrompt = userPrompt.ifBlank {
            if (isJapanese) "説明して" else "Explain this screen"
        }
        val wantsSummary = normalizedPrompt.contains("要約", ignoreCase = true) ||
            normalizedPrompt.contains("summary", ignoreCase = true)

        if (isJapanese) {
            val userRequest = buildString {
                appendLine("ユーザー依頼:")
                appendLine(normalizedPrompt)
                appendLine()
                if (detectedText.isNotBlank()) {
                    appendLine("画面から抽出したテキスト:")
                    appendLine(detectedText)
                    appendLine()
                }
                if (wantsSummary && detectedText.isNotBlank()) {
                    appendLine("抽出テキストを優先して要約してください。")
                } else {
                    appendLine("画面内容を依頼に沿ってわかりやすく説明してください。")
                }
                appendLine("回答は簡潔に、コピペしやすい形式で返してください。必ず日本語で回答してください。")
            }
            return BuiltPrompt(
                systemInstruction = "あなたはスマホ画面解析アシスタントです。ユーザーの依頼を正確に満たしてください。",
                userPrompt = userRequest,
            )
        }

        val userRequest = buildString {
            appendLine("User request:")
            appendLine(normalizedPrompt)
            appendLine()
            if (detectedText.isNotBlank()) {
                appendLine("Text extracted from the screen:")
                appendLine(detectedText)
                appendLine()
            }
            if (wantsSummary && detectedText.isNotBlank()) {
                appendLine("Prioritize summarizing the extracted text.")
            } else {
                appendLine("Explain the screen contents according to the request.")
            }
            appendLine("Keep the answer concise and easy to copy. Respond in English only.")
        }
        return BuiltPrompt(
            systemInstruction = "You are a mobile screen analysis assistant. Satisfy the user request accurately.",
            userPrompt = userRequest,
        )
    }

    private suspend fun extractTextFromBitmap(bitmap: Bitmap): String {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        return suspendCancellableCoroutine { continuation ->
            textRecognizer.process(inputImage)
                .addOnSuccessListener { result ->
                    if (continuation.isActive) {
                        continuation.resume(result.text)
                    }
                }
                .addOnFailureListener { throwable ->
                    if (continuation.isActive) {
                        continuation.resumeWithException(throwable)
                    }
                }
        }
    }

    private suspend fun captureOneFrame(): Bitmap {
        val projection = mediaProjection ?: throw IllegalStateException("MediaProjection is not ready")

        val bounds = windowManager.currentWindowMetrics.bounds
        val width = bounds.width().coerceAtLeast(1)
        val height = bounds.height().coerceAtLeast(1)
        val densityDpi = resources.displayMetrics.densityDpi

        return suspendCancellableCoroutine { continuation ->
            val localImageReader = ImageReader.newInstance(
                width,
                height,
                PixelFormat.RGBA_8888,
                2,
            )
            imageReader = localImageReader

            val localVirtualDisplay = projection.createVirtualDisplay(
                "kotobaaid_screen_capture",
                width,
                height,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                localImageReader.surface,
                null,
                null,
            )
            virtualDisplay = localVirtualDisplay

            val timeoutJob = serviceScope.launch {
                delay(1500)
                if (continuation.isActive) {
                    continuation.resumeWithException(IllegalStateException("Capture timeout"))
                }
                releaseCaptureResources()
            }

            localImageReader.setOnImageAvailableListener({ reader ->
                val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener

                try {
                    val bitmap = image.toBitmap()
                    if (continuation.isActive) {
                        continuation.resume(bitmap)
                    }
                } catch (throwable: Throwable) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(throwable)
                    }
                } finally {
                    image.close()
                    timeoutJob.cancel()
                    releaseCaptureResources()
                }
            }, Handler(Looper.getMainLooper()))

            continuation.invokeOnCancellation {
                timeoutJob.cancel()
                releaseCaptureResources()
            }
        }
    }

    private fun releaseCaptureResources() {
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
    }

    private fun setProcessingUi(
        views: OverlayViews,
        isProcessing: Boolean,
    ) {
        views.progressBar.visibility = if (isProcessing) View.VISIBLE else View.GONE
        views.runButton.isEnabled = !isProcessing
        views.promptInput.isEnabled = !isProcessing
    }

    private fun initializeTts() {
        textToSpeech = TextToSpeech(applicationContext) { status ->
            isTtsReady = status == TextToSpeech.SUCCESS
        }
    }

    private fun speakText(text: String) {
        if (!isTtsReady || text.isBlank()) {
            return
        }

        val locale = resources.configuration.locales[0] ?: Locale.getDefault()
        textToSpeech?.language = locale
        textToSpeech?.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "screen_overlay_result",
        )
    }

    private fun startInForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.notification_screen_overlay_title))
            .setContentText(getString(R.string.notification_screen_overlay_text))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return
        }

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            getString(R.string.notification_screen_overlay_title),
            NotificationManager.IMPORTANCE_LOW,
        )
        manager.createNotificationChannel(channel)
    }

    private fun buildOverlayLayoutParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 120
        }
    }

    private fun getResultData(intent: Intent): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
    }

    override fun onDestroy() {
        captureJob?.cancel()
        captureJob = null

        overlayViews?.let { views ->
            runCatching { windowManager.removeView(views.root) }
        }
        overlayViews = null

        releaseCaptureResources()
        mediaProjection?.stop()
        mediaProjection = null

        runCatching { textRecognizer.close() }
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        isTtsReady = false

        runnerCache.values.forEach { runner ->
            runCatching { runner.close() }
        }
        runnerCache.clear()

        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

private fun Image.toBitmap(): Bitmap {
    val plane = planes[0]
    val buffer = plane.buffer
    val width = width
    val height = height
    val pixelStride = plane.pixelStride
    val rowStride = plane.rowStride
    val rowPadding = rowStride - pixelStride * width

    buffer.rewind()
    val bitmap = Bitmap.createBitmap(
        width + rowPadding / pixelStride,
        height,
        Bitmap.Config.ARGB_8888,
    )
    bitmap.copyPixelsFromBuffer(buffer)

    return Bitmap.createBitmap(bitmap, 0, 0, width, height)
}

private fun Bitmap.toJpegBytes(quality: Int): ByteArray {
    val stream = ByteArrayOutputStream()
    compress(Bitmap.CompressFormat.JPEG, quality, stream)
    return stream.toByteArray()
}
