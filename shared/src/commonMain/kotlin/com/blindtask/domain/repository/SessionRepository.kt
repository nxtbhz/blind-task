package com.blindtask.domain.repository

import com.blindtask.domain.entity.ActiveSession
import kotlinx.coroutines.flow.Flow

interface SessionRepository {
    /** Retorna a sessão ativa atual, ou null se não houver nenhuma. */
    suspend fun getActiveSession(): ActiveSession?

    /** Persiste ou substitui a sessão ativa (só existe uma). */
    suspend fun upsertSession(session: ActiveSession)

    /** Remove a sessão ativa (task concluída). */
    suspend fun clearSession()

    /** Flow observável do estado da arena. */
    fun observeSession(): Flow<ActiveSession?>
}
