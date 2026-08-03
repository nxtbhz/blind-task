package com.blindtask.ui

import androidx.compose.ui.window.ComposeUIViewController
import com.blindtask.data.db.IosDriverFactory
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController = ComposeUIViewController {
    val driver = IosDriverFactory().createDriver()
    App(sqlDriver = driver)
}
