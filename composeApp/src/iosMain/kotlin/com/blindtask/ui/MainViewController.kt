package com.blindtask.ui

import androidx.compose.ui.window.ComposeUIViewController
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import com.blindtask.data.db.IosDriverFactory
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController = ComposeUIViewController {
    val driver = remember { IosDriverFactory().createDriver() }
    DisposableEffect(driver) {
        onDispose { driver.close() }
    }
    App(sqlDriver = driver)
}
