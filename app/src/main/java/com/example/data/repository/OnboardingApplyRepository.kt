package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.ai.BuiltInRoutineDrafts
import com.example.data.ai.DraftSource
import com.example.data.ai.RoutineDraft
import com.example.data.ai.RoutineDraftValidator
import com.example.data.ai.RoutineTimeUtils
import com.example.data.local.AppDatabase
import com.example.data.local.DatabaseSeeder
import com.example.data.local.PreferencesManager
import com.example.data.local.PrayerRecordEntity
import com.example.data.local.TaskDefinitionEntity
import com.example.data.local.TaskOccurrenceEntity
import com.example.data.local.UserRoutineData
import com.example.data.local.UserWorkoutData
import com.example.data.model.PrayerType
import com.example.domain.DateUtil

data class OnboardingApplyConfig(
    val userName: String = "",
    val dayEndMinutes: Int = 1410,
    val waterTargetMl: Int = 2500,
    val proteinTargetGrams: Int = 120,
    val defaultReminderLeadMinutes: Int = 10
)

class OnboardingApplyRepository(
    private val db: AppDatabase,
    private val prefs: PreferencesManager,
    private val disciplineRepository: DisciplineRepository
) {
    private val taskDao = db.taskDao()
    private val prayerDao = db.prayerDao()
    private val habitDao = db.habitAndFocusDao()
    private val workoutDao = db.workoutDao()

    /**
     * Applies either a verified AI/offline draft or the default 26-task / starter routine inside
     * a single Room transaction, marks onboardingCompleted = true in DataStore, and triggers a
     * single notification sync.
     */
    suspend fun applyRoutineDraft(
        draft: RoutineDraft,
        config: OnboardingApplyConfig,
        today: String = DateUtil.todayIso()
    ): Int {
        val validation = RoutineDraftValidator.validate(draft)
        require(validation.isValid) {
            validation.errors.firstOrNull() ?: "Routine draft has validation errors."
        }
        val selectedTasks = draft.enabledTasks
        val isDefault26 = draft.source == DraftSource.DEFAULT_26
        val prayerTimesByType = mutableMapOf<PrayerType, Int>()

        db.withTransaction {
            val existingDefinitions = taskDao.getAllDefinitionsOnce()
            val retainedTaskIds = mutableSetOf<Long>()

            if (isDefault26) {
                val baseById = UserRoutineData.tasks().associateBy { it.id }
                selectedTasks.forEachIndexed { index, draftTask ->
                    val originalId = draftTask.id.removePrefix("default_").toLongOrNull()
                    val base = originalId?.let { baseById[it] }
                    val startMin = RoutineTimeUtils.parseToMinutes(draftTask.startTime)
                    val deadlineMin = computeDeadline(startMin, draftTask.durationMinutes, base?.deadlineMinutes)
                    val entity = TaskDefinitionEntity(
                        id = base?.id ?: 0L,
                        title = draftTask.title.trim(),
                        description = draftTask.description.trim(),
                        category = RoutineDraftValidator.sanitizeCategory(draftTask.category),
                        section = draftTask.section.name,
                        iconName = draftTask.iconName.ifBlank { "check_circle" },
                        startTimeMinutes = startMin,
                        deadlineMinutes = deadlineMin,
                        durationMinutes = draftTask.durationMinutes.coerceAtLeast(0),
                        reminderLeadMinutes = draftTask.reminderLeadMinutes.coerceIn(0, 180),
                        priority = RoutineDraftValidator.sanitizePriority(draftTask.priority),
                        repeatType = RoutineDraftValidator.sanitizeRepeatType(draftTask.repeatType),
                        repeatDaysMask = base?.repeatDaysMask ?: 0b1111111,
                        isMandatory = draftTask.isMandatory,
                        sortOrder = index + 1,
                        isActive = true,
                        validFromDate = today,
                        validUntilDate = null,
                        linkedPrayerType = draftTask.linkedPrayerType,
                        isGymTask = draftTask.isGymTask,
                        isDefaultSeeded = base != null
                    )
                    val savedId = taskDao.insertDefinition(entity)
                    retainedTaskIds.add(savedId)
                    recordPrayerTime(prayerTimesByType, entity)
                }

                // Deactivate any leftover definitions (e.g., extra tasks 27-31) without deleting history
                existingDefinitions
                    .filter { it.isActive && it.id !in retainedTaskIds }
                    .forEach { old ->
                        taskDao.updateDefinition(old.copy(isActive = false, validUntilDate = today))
                    }
            } else {
                // Deactivate existing active definitions without deleting historical occurrence snapshots
                val activeToDeactivate = existingDefinitions.filter { it.isActive }
                activeToDeactivate.forEach { old ->
                    taskDao.updateDefinition(old.copy(isActive = false, validUntilDate = today))
                }
                if (activeToDeactivate.isNotEmpty()) {
                    taskDao.disablePendingOccurrences(activeToDeactivate.map { it.id }, today)
                }

                selectedTasks.forEachIndexed { index, draftTask ->
                    val startMin = RoutineTimeUtils.parseToMinutes(draftTask.startTime)
                    val deadlineMin = computeDeadline(startMin, draftTask.durationMinutes, null)
                    val entity = TaskDefinitionEntity(
                        title = draftTask.title.trim(),
                        description = draftTask.description.trim(),
                        category = RoutineDraftValidator.sanitizeCategory(draftTask.category),
                        section = draftTask.section.name,
                        iconName = draftTask.iconName.ifBlank { "check_circle" },
                        startTimeMinutes = startMin,
                        deadlineMinutes = deadlineMin,
                        durationMinutes = draftTask.durationMinutes.coerceAtLeast(0),
                        reminderLeadMinutes = draftTask.reminderLeadMinutes.coerceIn(0, 180),
                        priority = RoutineDraftValidator.sanitizePriority(draftTask.priority),
                        repeatType = RoutineDraftValidator.sanitizeRepeatType(draftTask.repeatType),
                        repeatDaysMask = 0b1111111,
                        isMandatory = draftTask.isMandatory,
                        sortOrder = index + 1,
                        isActive = true,
                        validFromDate = today,
                        validUntilDate = null,
                        linkedPrayerType = draftTask.linkedPrayerType,
                        isGymTask = draftTask.isGymTask,
                        isDefaultSeeded = false
                    )
                    val savedId = taskDao.insertDefinition(entity)
                    retainedTaskIds.add(savedId)
                    recordPrayerTime(prayerTimesByType, entity)
                }
            }

            // Ensure core habits and 7-day workout split exist without overriding user data
            if (habitDao.countHabits() == 0) {
                habitDao.insertHabitsIgnore(DatabaseSeeder.defaultHabits())
            }
            if (workoutDao.getAllDayPlansOnce().isEmpty()) {
                workoutDao.insertDayPlansIgnore(UserWorkoutData.dayPlans())
            }
            if (workoutDao.getAllExercisesOnce().isEmpty()) {
                UserWorkoutData.exercises().forEach { workoutDao.insertExercise(it) }
            }

            // Build today's occurrence snapshots for the newly activated definitions
            val activeNow = taskDao.getActiveDefinitionsOnce().filter { it.id in retainedTaskIds }
            val todayOccurrences = activeNow.filter { def ->
                DateUtil.isTaskScheduledForDate(
                    repeatType = def.repeatType,
                    repeatDaysMask = def.repeatDaysMask,
                    specificDate = def.specificDate,
                    validFromDate = def.validFromDate,
                    validUntilDate = def.validUntilDate,
                    isActive = def.isActive,
                    targetDate = today
                )
            }.map { def ->
                TaskOccurrenceEntity(
                    taskId = def.id,
                    scheduledDate = today,
                    scheduledTimeMinutes = def.startTimeMinutes,
                    deadlineMinutes = def.deadlineMinutes,
                    durationMinutes = def.durationMinutes,
                    titleSnapshot = def.title,
                    descriptionSnapshot = def.description,
                    categorySnapshot = def.category,
                    sectionSnapshot = def.section,
                    iconSnapshot = def.iconName,
                    prioritySnapshot = def.priority,
                    isMandatorySnapshot = def.isMandatory,
                    linkedPrayerTypeSnapshot = def.linkedPrayerType,
                    isGymTaskSnapshot = def.isGymTask,
                    sortOrderSnapshot = def.sortOrder
                )
            }
            if (todayOccurrences.isNotEmpty()) {
                taskDao.insertOccurrencesIgnore(todayOccurrences)
            }

            // Ensure prayer records exist for today so bidirectional Prayer sync is ready
            PrayerType.entries.forEach { prayer ->
                prayerDao.insertIgnore(
                    PrayerRecordEntity(
                        prayerType = prayer.name,
                        scheduledDate = today,
                        scheduledTimeMinutes = prayerTimesByType[prayer]
                    )
                )
            }
        }

        // Prevent DisciplineRepository.ensureDateInitialized from re-inserting extra seeded tasks
        prefs.markUserJsonSeedApplied(UserRoutineData.SEED_VERSION_KEY)
        prefs.markUserWorkoutSeedApplied(UserWorkoutData.SEED_VERSION_KEY)

        // Single DataStore write marking onboarding completed + profile & configured prayer times
        prefs.updateSettings { current ->
            current.copy(
                userName = config.userName.trim().ifEmpty { current.userName },
                onboardingCompleted = true,
                dayEndMinutes = config.dayEndMinutes.coerceIn(0, 1439),
                waterTargetMl = config.waterTargetMl.coerceIn(500, 10000),
                proteinTargetGrams = config.proteinTargetGrams.coerceIn(20, 400),
                defaultReminderLeadMinutes = config.defaultReminderLeadMinutes.coerceIn(0, 120),
                prayerTahajjudTime = prayerTimesByType[PrayerType.TAHAJJUD] ?: current.prayerTahajjudTime,
                prayerFajrTime = prayerTimesByType[PrayerType.FAJR] ?: current.prayerFajrTime,
                prayerZuhrTime = prayerTimesByType[PrayerType.ZUHR] ?: current.prayerZuhrTime,
                prayerAsrTime = prayerTimesByType[PrayerType.ASR] ?: current.prayerAsrTime,
                prayerMaghribTime = prayerTimesByType[PrayerType.MAGHRIB] ?: current.prayerMaghribTime,
                prayerIshaTime = prayerTimesByType[PrayerType.ISHA] ?: current.prayerIshaTime
            )
        }

        // Trigger strictly ONE notification sync & widget refresh
        disciplineRepository.rescheduleAllNotifications()
        disciplineRepository.refreshWidget()
        return selectedTasks.size
    }

    suspend fun applyDefault26Routine(
        config: OnboardingApplyConfig,
        editedDraft: RoutineDraft = BuiltInRoutineDrafts.default26(),
        today: String = DateUtil.todayIso()
    ): Int = applyRoutineDraft(
        draft = editedDraft.copy(source = DraftSource.DEFAULT_26),
        config = config,
        today = today
    )

    private fun recordPrayerTime(target: MutableMap<PrayerType, Int>, entity: TaskDefinitionEntity) {
        val prayerName = entity.linkedPrayerType ?: return
        val startMin = entity.startTimeMinutes ?: return
        val prayer = runCatching { PrayerType.valueOf(prayerName) }.getOrNull() ?: return
        target[prayer] = startMin
    }

    private fun computeDeadline(startMin: Int?, durationMinutes: Int, fallbackDeadline: Int?): Int? {
        if (startMin == null) return fallbackDeadline
        if (durationMinutes <= 0) return fallbackDeadline
        return (startMin + durationMinutes).coerceAtMost(1439)
    }
}
