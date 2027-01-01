package com.jaqscanner.app

import androidx.compose.ui.window.ComposeUIViewController

private val startOnce by lazy { startApp() }

@Suppress("FunctionName", "unused")
fun MainViewController() = ComposeUIViewController(configure = { startOnce }) { App() }
