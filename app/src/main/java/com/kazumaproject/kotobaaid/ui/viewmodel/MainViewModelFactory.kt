package com.kazumaproject.kotobaaid.ui.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.kazumaproject.kotobaaid.data.image.ImageAttachmentRepository
import com.kazumaproject.kotobaaid.data.inference.DefaultModelRunnerFactory
import com.kazumaproject.kotobaaid.data.model.ModelProvisioningRepository
import com.kazumaproject.kotobaaid.data.model.ModelSelectionStore
import com.kazumaproject.kotobaaid.domain.prompt.DefaultPromptTemplateRepository
import com.kazumaproject.kotobaaid.domain.prompt.ModelPromptFormatterRegistry
import com.kazumaproject.kotobaaid.domain.prompt.PromptBuilder

class MainViewModelFactory(
    private val application: Application,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            val modelSelectionStore = ModelSelectionStore(application)
            val runnerFactory = DefaultModelRunnerFactory(application, modelSelectionStore)
            val promptBuilder = PromptBuilder(DefaultPromptTemplateRepository(application))
            val formatterRegistry = ModelPromptFormatterRegistry()
            val imageRepository = ImageAttachmentRepository(application)
            val modelProvisioningRepository = ModelProvisioningRepository(application, modelSelectionStore)

            @Suppress("UNCHECKED_CAST")
            return MainViewModel(
                application = application,
                modelRunnerFactory = runnerFactory,
                promptBuilder = promptBuilder,
                formatterRegistry = formatterRegistry,
                imageAttachmentRepository = imageRepository,
                modelSelectionStore = modelSelectionStore,
                modelProvisioningRepository = modelProvisioningRepository,
            ) as T
        }

        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
