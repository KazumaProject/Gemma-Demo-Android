package com.kazumaproject.kotobaaid.ui.screen

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kazumaproject.kotobaaid.R
import com.kazumaproject.kotobaaid.domain.model.AppLanguage
import com.kazumaproject.kotobaaid.domain.model.ModelType
import com.kazumaproject.kotobaaid.domain.model.ProcessingMode
import com.kazumaproject.kotobaaid.domain.model.supports
import com.kazumaproject.kotobaaid.overlay.ScreenOverlayService
import com.kazumaproject.kotobaaid.ui.state.MainUiState
import com.kazumaproject.kotobaaid.ui.state.UiStatus
import com.kazumaproject.kotobaaid.ui.text.description
import com.kazumaproject.kotobaaid.ui.text.label
import com.kazumaproject.kotobaaid.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun KotobaAidRoute(
    viewModel: MainViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val clipboardManager = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copiedText = stringResource(R.string.snackbar_output_copied)
    val overlayPermissionRequiredText = stringResource(R.string.snackbar_overlay_permission_required)
    val screenCaptureCanceledText = stringResource(R.string.snackbar_screen_capture_canceled)
    val screenOverlayStartedText = stringResource(R.string.snackbar_screen_overlay_started)

    val mediaProjectionManager = remember(context) {
        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val startIntent = ScreenOverlayService.createStartIntent(
                context = context,
                resultCode = result.resultCode,
                resultData = data,
                initialPrompt = uiState.inputText,
            )
            ContextCompat.startForegroundService(context, startIntent)
            scope.launch {
                snackbarHostState.showSnackbar(screenOverlayStartedText)
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(screenCaptureCanceledText)
            }
        }
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        if (Settings.canDrawOverlays(context)) {
            projectionLauncher.launch(mediaProjectionManager.createScreenCaptureIntent())
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(overlayPermissionRequiredText)
            }
        }
    }
    var isFirstLanguageSync by remember { mutableStateOf(true) }

    LaunchedEffect(uiState.selectedLanguage) {
        if (isFirstLanguageSync) {
            isFirstLanguageSync = false
            return@LaunchedEffect
        }
        activity?.recreate()
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
                // Some providers do not support persistable permissions.
            }
        }
        viewModel.onImageSelected(uri)
    }

    val modelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        viewModel.importModelFromUri(uri)
    }

    KotobaAidScreen(
        uiState = uiState,
        onInputChanged = viewModel::onInputChanged,
        onModeSelected = viewModel::onModeSelected,
        onModelSelected = viewModel::onModelSelected,
        onPickModelFile = {
            modelPickerLauncher.launch(arrayOf("*/*"))
        },
        onDownloadUrlChanged = viewModel::onDownloadUrlChanged,
        onDownloadModel = viewModel::downloadModelFromUrl,
        onLanguageSelected = viewModel::onLanguageSelected,
        onOpenCamera = viewModel::openCamera,
        onOpenScreenOverlay = {
            if (!Settings.canDrawOverlays(context)) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                )
                overlayPermissionLauncher.launch(settingsIntent)
            } else {
                projectionLauncher.launch(mediaProjectionManager.createScreenCaptureIntent())
            }
        },
        onCloseCamera = viewModel::closeCamera,
        onCameraCaptured = viewModel::onCameraCapturedAndRun,
        onPickImage = {
            imagePickerLauncher.launch(arrayOf("image/jpeg", "image/png"))
        },
        onClearImage = viewModel::clearImage,
        onRun = viewModel::runInference,
        onDismissError = viewModel::clearStatusError,
        onCopyOutput = {
            if (uiState.outputText.isNotBlank()) {
                clipboardManager.setText(AnnotatedString(uiState.outputText))
                scope.launch {
                    snackbarHostState.showSnackbar(copiedText)
                }
            }
        },
        snackbarHostState = snackbarHostState,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KotobaAidScreen(
    uiState: MainUiState,
    onInputChanged: (String) -> Unit,
    onModeSelected: (ProcessingMode) -> Unit,
    onModelSelected: (ModelType) -> Unit,
    onPickModelFile: () -> Unit,
    onDownloadUrlChanged: (String) -> Unit,
    onDownloadModel: () -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onOpenCamera: () -> Unit,
    onOpenScreenOverlay: () -> Unit,
    onCloseCamera: () -> Unit,
    onCameraCaptured: (Uri?) -> Unit,
    onPickImage: () -> Unit,
    onClearImage: () -> Unit,
    onRun: () -> Unit,
    onDismissError: () -> Unit,
    onCopyOutput: () -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold)
                            Text(
                                text = uiState.selectedModel.displayName,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    StatusPanel(
                        status = uiState.status,
                        statusMessage = uiState.statusMessage,
                        onDismissError = onDismissError,
                    )
                }

                item {
                    LanguageSelector(
                        selectedLanguage = uiState.selectedLanguage,
                        onLanguageSelected = onLanguageSelected,
                    )
                }

                item {
                    ModelSelector(
                        selectedModel = uiState.selectedModel,
                        selectedMode = uiState.selectedMode,
                        onModelSelected = onModelSelected,
                    )
                }

                item {
                    ModeSelector(
                        selectedModel = uiState.selectedModel,
                        selectedMode = uiState.selectedMode,
                        onModeSelected = onModeSelected,
                    )
                }

                item {
                    ModelProvisionPanel(
                        uiState = uiState,
                        onPickModelFile = onPickModelFile,
                        onDownloadUrlChanged = onDownloadUrlChanged,
                        onDownloadModel = onDownloadModel,
                    )
                }

                item {
                    InputPanel(
                        inputText = uiState.inputText,
                        inputLimit = uiState.inputLimit,
                        onInputChanged = onInputChanged,
                        enabled = !uiState.isBusy,
                    )
                }

                item {
                    ImagePanel(
                        uiState = uiState,
                        onPickImage = onPickImage,
                        onOpenCamera = onOpenCamera,
                        onOpenScreenOverlay = onOpenScreenOverlay,
                        onClearImage = onClearImage,
                    )
                }

                item {
                    Button(
                        onClick = onRun,
                        enabled = !uiState.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            when (uiState.status) {
                                UiStatus.Generating -> stringResource(R.string.button_generating)
                                UiStatus.Loading -> stringResource(R.string.button_initializing)
                                else -> stringResource(R.string.button_run)
                            },
                        )
                    }
                }

                item {
                    OutputPanel(
                        outputText = uiState.outputText,
                        onCopyOutput = onCopyOutput,
                    )
                }

                item {
                    Text(
                        text = uiState.activeModelPath?.let { path ->
                            stringResource(R.string.label_model_path, path)
                        } ?: stringResource(R.string.label_model_path_unset),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }

        if (uiState.isCameraOpen) {
            val defaultAction = stringResource(R.string.button_camera_capture_default)
            val actionLabel = uiState.inputText
                .replace("\n", " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { defaultAction }
            CameraCaptureOverlay(
                actionLabel = actionLabel,
                isProcessing = uiState.cameraIsProcessing,
                detectedText = uiState.cameraDetectedText,
                detectedErrorText = uiState.cameraErrorText,
                onDismiss = onCloseCamera,
                onCaptured = onCameraCaptured,
            )
        }
    }
}

@Composable
private fun StatusPanel(
    status: UiStatus,
    statusMessage: String,
    onDismissError: () -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(statusMessage, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            when (status) {
                UiStatus.Loading -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                UiStatus.Generating -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.width(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.status_inference_running_desc))
                    }
                }

                UiStatus.Ready -> {
                    Text(stringResource(R.string.status_ready_desc))
                }

                is UiStatus.Error -> {
                    Text(
                        text = status.message,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = onDismissError) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageSelector(
    selectedLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
) {
    Column {
        Text(stringResource(R.string.section_language), style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppLanguage.entries.forEach { language ->
                FilterChip(
                    selected = language == selectedLanguage,
                    onClick = { onLanguageSelected(language) },
                    label = { Text(language.label()) },
                )
            }
        }
    }
}

@Composable
private fun ModelSelector(
    selectedModel: ModelType,
    selectedMode: ProcessingMode,
    onModelSelected: (ModelType) -> Unit,
) {
    Column {
        Text(stringResource(R.string.section_model_selector), style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ModelType.entries.forEach { modelType: ModelType ->
                FilterChip(
                    selected = selectedModel == modelType,
                    onClick = { onModelSelected(modelType) },
                    label = { Text(modelType.displayName) },
                )
            }
        }

        if (!selectedModel.supports(selectedMode)) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.error_mode_not_supported),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun ModeSelector(
    selectedModel: ModelType,
    selectedMode: ProcessingMode,
    onModeSelected: (ProcessingMode) -> Unit,
) {
    Column {
        Text(stringResource(R.string.section_mode_selector), style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ProcessingMode.entries.forEach { mode: ProcessingMode ->
                val enabled = selectedModel.supports(mode)
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = { onModeSelected(mode) },
                    enabled = enabled,
                    label = { Text(mode.label()) },
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = selectedMode.description(),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ModelProvisionPanel(
    uiState: MainUiState,
    onPickModelFile: () -> Unit,
    onDownloadUrlChanged: (String) -> Unit,
    onDownloadModel: () -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(stringResource(R.string.section_model_management), style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onPickModelFile,
                enabled = !uiState.isBusy,
            ) {
                Text(stringResource(R.string.button_pick_model_file))
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = uiState.downloadUrl,
                onValueChange = onDownloadUrlChanged,
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isBusy,
                label = { Text(stringResource(R.string.label_model_url)) },
                placeholder = { Text(stringResource(R.string.placeholder_model_url)) },
                singleLine = true,
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onDownloadModel,
                enabled = !uiState.isBusy,
            ) {
                Text(stringResource(R.string.button_download_model))
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.message_model_persist_note),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun InputPanel(
    inputText: String,
    inputLimit: Int,
    onInputChanged: (String) -> Unit,
    enabled: Boolean,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.section_input), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${inputText.length} / $inputLimit",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = inputText,
                onValueChange = onInputChanged,
                modifier = Modifier.fillMaxWidth(),
                minLines = 6,
                maxLines = 12,
                placeholder = { Text(stringResource(R.string.placeholder_input_text)) },
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun ImagePanel(
    uiState: MainUiState,
    onPickImage: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenScreenOverlay: () -> Unit,
    onClearImage: () -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(stringResource(R.string.section_image_optional), style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onPickImage,
                    enabled = uiState.supportsImageInput && !uiState.isBusy,
                ) {
                    Icon(Icons.Outlined.Image, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.button_select_image))
                }

                IconButton(
                    onClick = onOpenCamera,
                    enabled = uiState.supportsImageInput && !uiState.isBusy,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = stringResource(R.string.button_open_camera),
                    )
                }

                IconButton(
                    onClick = onOpenScreenOverlay,
                    enabled = !uiState.isBusy,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhoneAndroid,
                        contentDescription = stringResource(R.string.desc_open_screen_overlay),
                    )
                }

                if (uiState.imageState.uri != null) {
                    IconButton(onClick = onClearImage, enabled = !uiState.isBusy) {
                        Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.desc_clear_image))
                    }
                }
            }

            if (!uiState.supportsImageInput) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.message_image_unsupported),
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (uiState.imageState.isLoading) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (uiState.imageState.errorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = uiState.imageState.errorMessage,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (uiState.imageState.uri != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    AsyncImage(
                        model = uiState.imageState.uri,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.label_image_mime,
                        uiState.imageState.mimeType ?: "unknown",
                    ),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun OutputPanel(
    outputText: String,
    onCopyOutput: () -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.section_output), style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = onCopyOutput, enabled = outputText.isNotBlank()) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.button_copy))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            SelectionContainer {
                Text(
                    text = outputText.ifBlank { stringResource(R.string.placeholder_output_text) },
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}
