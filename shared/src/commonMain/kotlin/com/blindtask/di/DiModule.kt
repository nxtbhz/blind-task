package com.blindtask.di

import app.cash.sqldelight.db.SqlDriver
import com.blindtask.data.repository.BadgeRepositoryImpl
import com.blindtask.data.repository.ProgressRepositoryImpl
import com.blindtask.data.repository.SessionRepositoryImpl
import com.blindtask.data.repository.TaskRepositoryImpl
import com.blindtask.db.BlindTaskDatabase
import com.blindtask.domain.provider.ClockProvider
import com.blindtask.domain.provider.DefaultRandomProvider
import com.blindtask.domain.provider.RandomProvider
import com.blindtask.domain.provider.SystemClockProvider
import com.blindtask.domain.repository.BadgeRepository
import com.blindtask.domain.repository.ProgressRepository
import com.blindtask.domain.repository.SessionRepository
import com.blindtask.domain.repository.TaskRepository
import com.blindtask.domain.usecase.*
import com.blindtask.presentation.arena.ArenaViewModel
import com.blindtask.presentation.inbox.InboxViewModel
import kotlinx.coroutines.CoroutineScope
import org.koin.dsl.module

fun commonModule(sqlDriver: SqlDriver) = module {
    // ── Database ──────────────────────────────────────────────────────────────
    single { BlindTaskDatabase(sqlDriver) }

    // ── Providers ─────────────────────────────────────────────────────────────
    single<ClockProvider> { SystemClockProvider() }
    single<RandomProvider> { DefaultRandomProvider() }

    // ── Repositories ─────────────────────────────────────────────────────────
    single<TaskRepository> { TaskRepositoryImpl(get()) }
    single<SessionRepository> { SessionRepositoryImpl(get()) }
    single<ProgressRepository> { ProgressRepositoryImpl(get()) }
    single<BadgeRepository> { BadgeRepositoryImpl(get()) }

    // ── Core Use Cases ────────────────────────────────────────────────────────
    factory { AddTaskUseCase(get(), get()) }
    factory { DrawNextTaskUseCase(get(), get(), get(), get()) }
    factory { CompleteTaskUseCase(get(), get(), get(), get(), get(), get()) }
    factory { PostponeTaskUseCase(get(), get(), get(), get(), get()) }
    factory { GetCooldownStateUseCase(get(), get()) }
    factory { ObserveArenaStateUseCase(get(), get(), get()) }
    factory { ObserveInboxStatsUseCase(get()) }
    factory { GetActiveTaskUseCase(get(), get()) }

    // ── Progression Use Cases ─────────────────────────────────────────────────
    factory { GetUserProgressUseCase(get(), get()) }
    factory { GrantTaskCompletionRewardUseCase(get(), get(), get()) }
    factory { UpdateHabitSnapshotUseCase(get(), get()) }
    factory { EvaluateBadgesUseCase(get(), get(), get(), get()) }
    factory { BreakCooldownWithXpUseCase(get(), get(), get()) }
    factory { PurchasePaidRerollUseCase(get(), get(), get(), get()) }
    factory { AbandonActiveTaskWithPenaltyUseCase(get(), get(), get(), get()) }

    // ── ViewModels ────────────────────────────────────────────────────────────
    factory { (scope: CoroutineScope) ->
        ArenaViewModel(
            drawNextTask = get(),
            completeTask = get(),
            postponeTask = get(),
            observeArenaState = get(),
            getUserProgress = get(),
            updateHabitSnapshot = get(),
            breakCooldown = get(),
            purchasePaidReroll = get(),
            abandonTask = get(),
            evaluateBadges = get(),
            progressRepository = get(),
            badgeRepository = get(),
            clock = get(),
            scope = scope,
        )
    }

    factory { (scope: CoroutineScope) ->
        InboxViewModel(
            addTask = get(),
            observeStats = get(),
            progressRepository = get(),
            badgeRepository = get(),
            scope = scope,
        )
    }
}
