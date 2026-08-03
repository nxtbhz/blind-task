package com.blindtask.domain.provider

import kotlinx.datetime.Instant

interface ClockProvider {
    fun now(): Instant
}

class SystemClockProvider : ClockProvider {
    override fun now(): Instant = kotlinx.datetime.Clock.System.now()
}
