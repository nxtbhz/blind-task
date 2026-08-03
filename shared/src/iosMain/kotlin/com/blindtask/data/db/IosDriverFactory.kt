package com.blindtask.data.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.blindtask.db.BlindTaskDatabase

class IosDriverFactory {
    fun createDriver(): SqlDriver = NativeSqliteDriver(
        schema = BlindTaskDatabase.Schema,
        name = "blind_task.db",
    )
}
