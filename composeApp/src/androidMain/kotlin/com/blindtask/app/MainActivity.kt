package com.blindtask.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import com.blindtask.data.db.AndroidDriverFactory
import com.blindtask.ui.App

class MainActivity : ComponentActivity() {
    private lateinit var driver: app.cash.sqldelight.db.SqlDriver
    private val isForeground = mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Instantiate platform sqlite driver and start the App
        driver = AndroidDriverFactory(applicationContext).createDriver()
        setContent {
            App(sqlDriver = driver, isForeground = isForeground.value)
        }
    }

    override fun onStart() {
        super.onStart()
        isForeground.value = true
    }

    override fun onStop() {
        isForeground.value = false
        super.onStop()
    }

    override fun onDestroy() {
        driver.close()
        super.onDestroy()
    }
}
