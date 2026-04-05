package com.kazumaproject.kotobaaid.ui.state

sealed interface UiStatus {
    data object Loading : UiStatus
    data object Ready : UiStatus
    data object Generating : UiStatus
    data class Error(val message: String) : UiStatus
}
