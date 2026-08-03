package com.blindtask.domain.repository

import com.blindtask.domain.entity.BadgeUnlock
import com.blindtask.domain.entity.enums.BadgeCode
import kotlinx.coroutines.flow.Flow

interface BadgeRepository {
    suspend fun getAll(): List<BadgeUnlock>
    suspend fun getByCode(code: BadgeCode): BadgeUnlock?
    suspend fun upsert(badge: BadgeUnlock)
    fun observeAll(): Flow<List<BadgeUnlock>>
}
