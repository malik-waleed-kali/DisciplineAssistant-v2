package com.example

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.ai.GeminiProxyGenerator
import com.example.data.ai.GeminiWorkoutProxyGenerator
import com.example.data.ai.RoutineGeneratorService
import com.example.data.ai.WorkoutPlanGeneratorService
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesManager
import com.example.data.repository.DisciplineRepository
import com.example.data.repository.GymOnboardingRepository
import com.example.data.repository.HabitDesignerRepository
import com.example.data.repository.OnboardingApplyRepository
import com.example.notifications.NotificationHelper
import com.example.notifications.OverdueCheckWorker
import java.util.concurrent.TimeUnit

class DisciplineApplication : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var preferencesManager: PreferencesManager
        private set
    lateinit var repository: DisciplineRepository
        private set
    lateinit var habitDesignerRepository: HabitDesignerRepository
        private set
    lateinit var onboardingApplyRepository: OnboardingApplyRepository
        private set
    lateinit var routineGeneratorService: RoutineGeneratorService
        private set
    lateinit var gymOnboardingRepository: GymOnboardingRepository
        private set
    lateinit var workoutPlanGeneratorService: WorkoutPlanGeneratorService
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        preferencesManager = PreferencesManager(this)
        repository = DisciplineRepository(this, database, preferencesManager)
        habitDesignerRepository = HabitDesignerRepository(this, database, repository)
        onboardingApplyRepository = OnboardingApplyRepository(database, preferencesManager, repository)
        // Endpoint is intentionally null unless configured by the host/app build — zero hardcoded secrets.
        routineGeneratorService = GeminiProxyGenerator(endpointUrlProvider = { null })
        gymOnboardingRepository = GymOnboardingRepository(database, preferencesManager)
        workoutPlanGeneratorService = GeminiWorkoutProxyGenerator(endpointUrlProvider = { null })
        NotificationHelper.createChannels(this)

        runCatching {
            val sweepRequest = PeriodicWorkRequestBuilder<OverdueCheckWorker>(1, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "overdue_sweep_worker",
                ExistingPeriodicWorkPolicy.KEEP,
                sweepRequest
            )
        }
    }
}
