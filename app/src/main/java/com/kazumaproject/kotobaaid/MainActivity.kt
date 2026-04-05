package com.kazumaproject.kotobaaid

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kazumaproject.kotobaaid.data.model.ModelSelectionStore
import com.kazumaproject.kotobaaid.domain.model.AppLanguage
import com.kazumaproject.kotobaaid.ui.screen.KotobaAidRoute
import com.kazumaproject.kotobaaid.ui.theme.KotobaAidTheme
import com.kazumaproject.kotobaaid.ui.viewmodel.MainViewModel
import com.kazumaproject.kotobaaid.ui.viewmodel.MainViewModelFactory
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val languageStore = ModelSelectionStore(newBase)
        val selectedLanguage = languageStore.getSelectedLanguage(
            defaultValue = AppLanguage.fromLocaleTag(
                newBase.resources.configuration.locales[0]?.toLanguageTag(),
            ),
        )
        super.attachBaseContext(newBase.withAppLocale(selectedLanguage.languageTag))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            KotobaAidApp()
        }
    }
}

private fun Context.withAppLocale(languageTag: String): Context {
    val locale = Locale.forLanguageTag(languageTag)
    Locale.setDefault(locale)
    val configuration = Configuration(resources.configuration)
    configuration.setLocale(locale)
    configuration.setLayoutDirection(locale)
    return createConfigurationContext(configuration)
}

@Composable
private fun KotobaAidApp() {
    KotobaAidTheme {
        val application = LocalContext.current.applicationContext as Application
        val viewModel: MainViewModel = viewModel(
            factory = MainViewModelFactory(application = application),
        )
        KotobaAidRoute(viewModel = viewModel)
    }
}
