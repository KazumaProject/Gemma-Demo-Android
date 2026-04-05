package com.kazumaproject.kotobaaid.core

import android.util.Log

object Logger {
    fun d(message: String) {
        Log.d(AppConfig.logTag, message)
    }

    fun i(message: String) {
        Log.i(AppConfig.logTag, message)
    }

    fun w(message: String, throwable: Throwable? = null) {
        Log.w(AppConfig.logTag, message, throwable)
    }

    fun e(message: String, throwable: Throwable? = null) {
        Log.e(AppConfig.logTag, message, throwable)
    }
}
