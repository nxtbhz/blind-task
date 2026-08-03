package com.blindtask.data.db

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.blindtask.db.BlindTaskDatabase

class AndroidDriverFactory(private val context: Context) {
    fun createDriver(): SqlDriver = AndroidSqliteDriver(
        schema = BlindTaskDatabase.Schema,
        context = context,
        name = "blind_task.db",
    )
}
