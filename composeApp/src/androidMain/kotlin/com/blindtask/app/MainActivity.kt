package com.blindtask.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.blindtask.data.db.AndroidDriverFactory
import com.blindtask.ui.App

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Instantiate platform sqlite driver and start the App
        val driver = AndroidDriverFactory(applicationContext).createDriver()
        setContent {
            App(sqlDriver = driver)
        }
    }
}
