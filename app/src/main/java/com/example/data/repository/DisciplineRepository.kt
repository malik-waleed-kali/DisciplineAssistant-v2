package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.BodyWeightLogEntity
import com.example.data.local.DailyModeOverrideEntity
import com.example.data.local.DailyReviewEntity
import com.example.data.local.DatabaseSeeder
import com.example.data.local.ExerciseDefinitionEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.HabitDefinitionEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitProgressEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.PrayerRecordEntity
import com.example.data.local.ProteinLogEntity
import com.example.data.local.TaskDefinitionEntity
import com.example.data.local.TaskOccurrenceEntity
import com.example.data.local.WaterLogEntity
import com.example.data.local.WeeklyReportEntity
import com.example.data.local.WorkoutDayPlanEntity
import com.example.data.local.WorkoutSessionEntity
import com.example.data.local.WorkoutSetLogEntity
import com.example.data.model.EditScope
import com.example.data.model.PrayerType
import com.example.data.model.RoutineMode
import com.example.data.model.TaskStatus
import com.example.data.model.UserSettings
import com.example.domain.BackupManager
import com.example.domain.BackupPayload
import com.example.domain.DateUtil
import com.example.domain.TaskStatusEngine
import com.example.notifications.NotificationHelper
import com.example.widget.DisciplineWidgetActions
import kotlinx.coroutines.flow.Flow

class DisciplineRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val prefs: PreferencesManager
) {
    private val taskDao = db.taskDao()
    private val prayerDao = db.prayerDao()
    private val reviewDao = db.reviewDao()
    private val workoutDao = db.workoutDao()
    private val nutritionDao = db.nutritionDao()
    private val habitFocusDao = db.habitAndFocusDao()

    val settingsFlow: Flow<UserSettings> = prefs.settingsFlow
    val allDefinitionsFlow: Flow<List<TaskDefinitionEntity>> = taskDao.observeAllDefinitions()
    val allDayPlansFlow: Flow<List<WorkoutDayPlanEntity>> = workoutDao.observeAllDayPlans()
    val allExercisesFlow: Flow<List<ExerciseDefinitionEntity>> = workoutDao.observeAllExercises()
    val allSessionsFlow: Flow<List<WorkoutSessionEntity>> = workoutDao.observeAllSessions()
    val allSetLogsFlow: Flow<List<WorkoutSetLogEntity>> = workoutDao.observeAllSetLogs()
    val allWeightsFlow: Flow<List<BodyWeightLogEntity>> = nutritionDao.observeAllWeights()
    val recentProteinFlow: Flow<List<ProteinLogEntity>> = nutritionDao.observeRecentProtein()
    val activeHabitsFlow: Flow<List<HabitDefinitionEntity>> = habitFocusDao.observeActiveHabits()
    val allHabitLogsFlow: Flow<List<HabitLogEntity>> = habitFocusDao.observeAllHabitLogs()
    val allFocusSessionsFlow: Flow<List<FocusSessionEntity>> = habitFocusDao.observeAllFocusSessions()
    val allReviewsFlow: Flow<List<DailyReviewEntity>> = reviewDao.observeAllReviews()
    val allWeeklyReportsFlow: Flow<List<WeeklyReportEntity>> = habitFocusDao.observeAllWeeklyReports()

    fun observeOccurrencesForDate(date: String): Flow<List<TaskOccurrenceEntity>> =
        taskDao.observeOccurrencesForDate(date)

    fun observeOccurrencesBetween(startDate: String, endDate: String): Flow<List<TaskOccurrenceEntity>> =
        taskDao.observeOccurrencesBetween(startDate, endDate)

    fun observePrayersForDate(date: String): Flow<List<PrayerRecordEntity>> =
        prayerDao.observePrayersForDate(date)

    fun observePrayersBetween(startDate: String, endDate: String): Flow<List<PrayerRecordEntity>> =
        prayerDao.observePrayersBetween(startDate, endDate)

    fun observeReview(date: String): Flow<DailyReviewEntity?> =
        reviewDao.observeReview(date)

    fun observeModeForDate(date: String): Flow<DailyModeOverrideEntity?> =
        reviewDao.observeModeForDate(date)

    fun observeWaterForDate(date: String): Flow<List<WaterLogEntity>> =
        nutritionDao.observeWaterForDate(date)

    fun observeWaterBetween(startDate: String, endDate: String): Flow<List<WaterLogEntity>> =
        nutritionDao.observeWaterBetween(startDate, endDate)

    fun observeProteinForDate(date: String): Flow<List<ProteinLogEntity>> =
        nutritionDao.observeProteinForDate(date)

    fun observeFocusForDate(date: String): Flow<List<FocusSessionEntity>> =
        habitFocusDao.observeFocusSessionsForDate(date)

    fun observeSessionsBetween(startDate: String, endDate: String): Flow<List<WorkoutSessionEntity>> =
        workoutDao.observeSessionsBetween(startDate, endDate)

    /** Ensures the user's exact JSON routine is applied once even on existing installs. */
    private suspend fun applyUserJsonSeedIfNeeded() {
        val applied = prefs.getAppliedUserJsonSeed()
        if (applied == com.example.data.local.UserRoutineData.SEED_VERSION_KEY) return

        val tasks = com.example.data.local.UserRoutineData.tasks()
        val taskMap = tasks.associateBy { it.id }
        val occurrences = com.example.data.local.UserRoutineData.buildOccurrences(taskMap)
        val prayers = com.example.data.local.UserRoutineData.buildPrayerRecords(taskMap)
        val today = DateUtil.todayIso()
        val tomorrow = DateUtil.addDays(today, 1)
        val seededTaskIds = tasks.map { it.id }.toSet()

        db.withTransaction {
            val existingDefinitions = taskDao.getAllDefinitionsOnce()
            existingDefinitions
                .filter { it.isDefaultSeeded }
                .forEach { taskDao.deleteDefinition(it) }

            existingDefinitions
                .filter { !it.isDefaultSeeded && it.id in seededTaskIds }
                .forEach { customDefinition ->
                    val newId = taskDao.insertDefinition(customDefinition.copy(id = 0))
                    taskDao.reassignOccurrences(customDefinition.id, newId)
                    taskDao.reassignFocusSessions(customDefinition.id, newId)
                    taskDao.deleteDefinitionById(customDefinition.id)
                }
            tasks.forEach { taskDao.insertDefinition(it) }

            // Replace only bundled pending occurrences; custom task history remains untouched.
            (taskDao.getAllOccurrencesForDateOnce(today) + taskDao.getAllOccurrencesForDateOnce(tomorrow))
                .filter { it.taskId in seededTaskIds && it.status == TaskStatus.PENDING.name }
                .forEach { taskDao.deleteOccurrenceById(it.occurrenceId) }

            // Import exact 62 historical records & synced prayer records
            occurrences.forEach { occ -> taskDao.insertOccurrenceIgnore(occ) }
            prayers.forEach { rec -> prayerDao.insertIgnore(rec) }
        }
        prefs.updateSettings { com.example.data.local.UserRoutineData.applyUserSettings(it) }
        prefs.markUserJsonSeedApplied(com.example.data.local.UserRoutineData.SEED_VERSION_KEY)
    }

    /** Ensures the user's exact PDF workout schedule is applied once even on existing installs. */
    private suspend fun applyUserWorkoutSeedIfNeeded() {
        val applied = prefs.getAppliedUserWorkoutSeed()
        if (applied == com.example.data.local.UserWorkoutData.SEED_VERSION_KEY) return

        db.withTransaction {
            com.example.data.local.UserWorkoutData.dayPlans().forEach { plan ->
                workoutDao.upsertDayPlan(plan)
            }
            val existing = workoutDao.getAllExercisesOnce()
            if (existing.isEmpty()) {
                com.example.data.local.UserWorkoutData.exercises().forEach { ex ->
                    workoutDao.insertExercise(ex)
                }
            } else {
                com.example.data.local.UserWorkoutData.exercises().forEach { seedEx ->
                    val alreadyPresent = existing.any {
                        it.cycleDay == seedEx.cycleDay && it.name.equals(seedEx.name, ignoreCase = true)
                    }
                    if (!alreadyPresent) {
                        workoutDao.insertExercise(seedEx)
                    }
                }
            }
        }
        prefs.markUserWorkoutSeedApplied(com.example.data.local.UserWorkoutData.SEED_VERSION_KEY)
    }

    /** Ensures seeded defaults, daily occurrences, and prayer rows exist for [date] with zero duplicates. */
    suspend fun ensureDateInitialized(date: String) {
        DatabaseSeeder.seedIfEmpty(db)
        applyUserJsonSeedIfNeeded()
        applyUserWorkoutSeedIfNeeded()
        val settings = prefs.getSettingsOnce()
        db.withTransaction {
            val definitions = taskDao.getActiveDefinitionsOnce()
            val toInsert = definitions.filter { definition ->
                val scheduled = DateUtil.isTaskScheduledForDate(
                    repeatType = definition.repeatType,
                    repeatDaysMask = definition.repeatDaysMask,
                    specificDate = definition.specificDate,
                    validFromDate = definition.validFromDate,
                    validUntilDate = definition.validUntilDate,
                    isActive = definition.isActive,
                    targetDate = date
                )
                if (!scheduled) return@filter false
                val habit = habitFocusDao.getHabitByLinkedTaskId(definition.id)
                if (habit?.frequencyType == "TIMES_PER_WEEK" && habit.weeklyTarget > 0) {
                    val weekStart = DateUtil.addDays(date, -DateUtil.dayOfWeekIndex(date))
                    val weekEnd = DateUtil.addDays(weekStart, 6)
                    habitFocusDao.countCompletedHabitLogs(habit.id, weekStart, weekEnd) < habit.weeklyTarget
                } else {
                    true
                }
            }.map { def ->
                val prayerTime = def.linkedPrayerType?.let { typeStr ->
                    runCatching { PrayerType.valueOf(typeStr) }.getOrNull()?.let { settings.manualPrayerTime(it) }
                }
                TaskOccurrenceEntity(
                    taskId = def.id,
                    scheduledDate = date,
                    scheduledTimeMinutes = def.startTimeMinutes ?: prayerTime,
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
            if (toInsert.isNotEmpty()) {
                taskDao.insertOccurrencesIgnore(toInsert)
            }

            PrayerType.entries.forEach { prayer ->
                prayerDao.insertIgnore(
                    PrayerRecordEntity(
                        prayerType = prayer.name,
                        scheduledDate = date,
                        scheduledTimeMinutes = settings.manualPrayerTime(prayer)
                    )
                )
            }
        }
    }

    /** Marks unresolved past/day-end pending occurrences as MISSED without ever changing Completed/Skipped. */
    suspend fun runOverdueSweep() {
        val today = DateUtil.todayIso()
        val nowMin = DateUtil.currentMinutesOfDay()
        val settings = prefs.getSettingsOnce()
        val nowMs = System.currentTimeMillis()
        db.withTransaction {
            val pastPending = taskDao.getUnresolvedPastOccurrences(today)
            pastPending.forEach { occ ->
                if (TaskStatusEngine.shouldAutoMarkMissed(occ, today, nowMin, settings.dayEndMinutes)) {
                    taskDao.updateOccurrence(occ.copy(status = TaskStatus.MISSED.name, statusChangedAt = nowMs))
                }
            }
            val todayOccs = taskDao.getAllOccurrencesForDateOnce(today)
            todayOccs.forEach { occ ->
                if (TaskStatusEngine.shouldAutoMarkMissed(occ, today, nowMin, settings.dayEndMinutes)) {
                    taskDao.updateOccurrence(occ.copy(status = TaskStatus.MISSED.name, statusChangedAt = nowMs))
                }
            }
        }
    }

    /** Atomically updates task occurrence status AND synchronizes linked Prayer + core Habits. */
    suspend fun setOccurrenceStatus(
        occurrenceId: Long,
        status: TaskStatus,
        missedReason: String? = null
    ) {
        val nowMs = System.currentTimeMillis()
        var updatedOcc: TaskOccurrenceEntity? = null
        db.withTransaction {
            val occ = taskDao.getOccurrenceById(occurrenceId) ?: return@withTransaction
            val next = occ.copy(
                status = status.name,
                completionTimestamp = if (status == TaskStatus.COMPLETED) nowMs else null,
                statusChangedAt = nowMs,
                missedReason = if (status == TaskStatus.MISSED) missedReason ?: occ.missedReason else null
            )
            taskDao.updateOccurrence(next)
            updatedOcc = next

            // Sync with Prayer Record if linked
            occ.linkedPrayerTypeSnapshot?.let { pType ->
                val prayer = prayerDao.getPrayerRecord(pType, occ.scheduledDate)
                if (prayer != null) {
                    prayerDao.update(
                        prayer.copy(
                            status = status.name,
                            completionTimestamp = if (status == TaskStatus.COMPLETED) nowMs else null
                        )
                    )
                }
            }

            // Auto-sync linked core habits for that date
            syncDerivedHabitsForDate(occ.scheduledDate)
        }
        updatedOcc?.let {
            if (it.status != TaskStatus.PENDING.name) {
                NotificationHelper.cancelOccurrenceNotification(context, it.occurrenceId)
            } else {
                val def = taskDao.getDefinitionById(it.taskId)
                val settings = prefs.getSettingsOnce()
                NotificationHelper.scheduleOccurrenceReminder(
                    context, it, def?.reminderLeadMinutes ?: settings.defaultReminderLeadMinutes, settings
                )
            }
        }
        refreshWidget()
    }

    /** Atomically updates Prayer status AND synchronizes its matching daily routine task occurrence. */
    suspend fun setPrayerStatus(date: String, prayerType: PrayerType, status: TaskStatus) {
        val nowMs = System.currentTimeMillis()
        val settings = prefs.getSettingsOnce()
        ensureDateInitialized(date)
        var linkedOccId: Long? = null
        db.withTransaction {
            val existing = prayerDao.getPrayerRecord(prayerType.name, date)
            if (existing != null) {
                prayerDao.update(
                    existing.copy(
                        status = status.name,
                        completionTimestamp = if (status == TaskStatus.COMPLETED) nowMs else null
                    )
                )
            } else {
                prayerDao.insertReplace(
                    PrayerRecordEntity(
                        prayerType = prayerType.name,
                        scheduledDate = date,
                        scheduledTimeMinutes = settings.manualPrayerTime(prayerType),
                        status = status.name,
                        completionTimestamp = if (status == TaskStatus.COMPLETED) nowMs else null
                    )
                )
            }

            val linked = taskDao.getPrayerOccurrence(prayerType.name, date)
            if (linked != null) {
                linkedOccId = linked.occurrenceId
                taskDao.updateOccurrence(
                    linked.copy(
                        status = status.name,
                        completionTimestamp = if (status == TaskStatus.COMPLETED) nowMs else null,
                        statusChangedAt = nowMs
                    )
                )
            }
            syncDerivedHabitsForDate(date)
        }
        linkedOccId?.let { id ->
            if (status != TaskStatus.PENDING) {
                NotificationHelper.cancelOccurrenceNotification(context, id)
            }
        }
        refreshWidget()
    }

    suspend fun updatePrayerTime(prayerType: PrayerType, minutes: Int?) {
        prefs.setPrayerTime(prayerType, minutes)
        val today = DateUtil.todayIso()
        db.withTransaction {
            val record = prayerDao.getPrayerRecord(prayerType.name, today)
            if (record != null) {
                prayerDao.update(record.copy(scheduledTimeMinutes = minutes))
            }
            val occ = taskDao.getPrayerOccurrence(prayerType.name, today)
            val def = occ?.let { taskDao.getDefinitionById(it.taskId) }
            if (occ != null && def?.startTimeMinutes == null) {
                taskDao.updateOccurrence(occ.copy(scheduledTimeMinutes = minutes))
            }
        }
        rescheduleAllNotifications()
        refreshWidget()
    }

    suspend fun applyCalculatedPrayerTimes(times: Map<PrayerType, Int>) {
        times.forEach { (prayer, min) -> updatePrayerTime(prayer, min) }
    }

    suspend fun rescheduleOccurrence(occurrenceId: Long, newStartMinutes: Int?, newDeadlineMinutes: Int?, newNotes: String? = null) {
        val settings = prefs.getSettingsOnce()
        var updated: TaskOccurrenceEntity? = null
        db.withTransaction {
            val occ = taskDao.getOccurrenceById(occurrenceId) ?: return@withTransaction
            val next = occ.copy(
                scheduledTimeMinutes = newStartMinutes,
                deadlineMinutes = newDeadlineMinutes,
                isAdjusted = true,
                notes = newNotes ?: occ.notes,
                statusChangedAt = System.currentTimeMillis()
            )
            taskDao.updateOccurrence(next)
            updated = next
        }
        updated?.let {
            val def = taskDao.getDefinitionById(it.taskId)
            NotificationHelper.scheduleOccurrenceReminder(
                context, it, def?.reminderLeadMinutes ?: settings.defaultReminderLeadMinutes, settings
            )
        }
        refreshWidget()
    }

    suspend fun updateOccurrenceDetails(
        occurrence: TaskOccurrenceEntity,
        scope: EditScope,
        reminderLeadMinutes: Int,
        repeatType: String,
        repeatDaysMask: Int,
        isActive: Boolean
    ) {
        val settings = prefs.getSettingsOnce()
        db.withTransaction {
            when (scope) {
                EditScope.TODAY_ONLY -> {
                    taskDao.updateOccurrence(occurrence.copy(isAdjusted = true))
                }
                EditScope.TODAY_AND_FUTURE -> {
                    val oldDef = taskDao.getDefinitionById(occurrence.taskId)
                    if (oldDef != null) {
                        val yesterday = DateUtil.addDays(occurrence.scheduledDate, -1)
                        taskDao.updateDefinition(oldDef.copy(validUntilDate = yesterday))
                        val newDef = oldDef.copy(
                            id = 0,
                            title = occurrence.titleSnapshot,
                            description = occurrence.descriptionSnapshot,
                            category = occurrence.categorySnapshot,
                            section = occurrence.sectionSnapshot,
                            iconName = occurrence.iconSnapshot,
                            startTimeMinutes = occurrence.scheduledTimeMinutes,
                            deadlineMinutes = occurrence.deadlineMinutes,
                            durationMinutes = occurrence.durationMinutes,
                            reminderLeadMinutes = reminderLeadMinutes,
                            priority = occurrence.prioritySnapshot,
                            repeatType = repeatType,
                            repeatDaysMask = repeatDaysMask,
                            isMandatory = occurrence.isMandatorySnapshot,
                            notes = occurrence.notes,
                            isActive = isActive,
                            validFromDate = occurrence.scheduledDate,
                            validUntilDate = null
                        )
                        val newId = taskDao.insertDefinition(newDef)
                        taskDao.updateOccurrence(occurrence.copy(taskId = newId, isAdjusted = false))
                        taskDao.deletePendingFutureOccurrences(oldDef.id, DateUtil.addDays(occurrence.scheduledDate, 1))
                    }
                }
                EditScope.WHOLE_DEFINITION -> {
                    val oldDef = taskDao.getDefinitionById(occurrence.taskId)
                    if (oldDef != null) {
                        taskDao.updateDefinition(
                            oldDef.copy(
                                title = occurrence.titleSnapshot,
                                description = occurrence.descriptionSnapshot,
                                category = occurrence.categorySnapshot,
                                section = occurrence.sectionSnapshot,
                                iconName = occurrence.iconSnapshot,
                                startTimeMinutes = occurrence.scheduledTimeMinutes,
                                deadlineMinutes = occurrence.deadlineMinutes,
                                durationMinutes = occurrence.durationMinutes,
                                reminderLeadMinutes = reminderLeadMinutes,
                                priority = occurrence.prioritySnapshot,
                                repeatType = repeatType,
                                repeatDaysMask = repeatDaysMask,
                                isMandatory = occurrence.isMandatorySnapshot,
                                notes = occurrence.notes,
                                isActive = isActive
                            )
                        )
                        taskDao.updateOccurrence(occurrence)
                    }
                }
            }
        }
        NotificationHelper.scheduleOccurrenceReminder(context, occurrence, reminderLeadMinutes, settings)
        refreshWidget()
    }

    suspend fun createTask(def: TaskDefinitionEntity, targetDate: String) {
        val id = taskDao.insertDefinition(def)
        val created = def.copy(id = id)
        if (DateUtil.isTaskScheduledForDate(
                created.repeatType, created.repeatDaysMask, created.specificDate,
                created.validFromDate, created.validUntilDate, created.isActive, targetDate
            )
        ) {
            val occ = TaskOccurrenceEntity(
                taskId = id,
                scheduledDate = targetDate,
                scheduledTimeMinutes = created.startTimeMinutes,
                deadlineMinutes = created.deadlineMinutes,
                durationMinutes = created.durationMinutes,
                titleSnapshot = created.title,
                descriptionSnapshot = created.description,
                categorySnapshot = created.category,
                sectionSnapshot = created.section,
                iconSnapshot = created.iconName,
                prioritySnapshot = created.priority,
                isMandatorySnapshot = created.isMandatory,
                linkedPrayerTypeSnapshot = created.linkedPrayerType,
                isGymTaskSnapshot = created.isGymTask,
                notes = created.notes,
                sortOrderSnapshot = created.sortOrder
            )
            val occId = taskDao.insertOccurrenceIgnore(occ)
            if (occId > 0L) {
                val settings = prefs.getSettingsOnce()
                NotificationHelper.scheduleOccurrenceReminder(context, occ.copy(occurrenceId = occId), created.reminderLeadMinutes, settings)
            }
        }
        refreshWidget()
    }

    suspend fun removeOccurrenceOnly(occurrenceId: Long) {
        val occ = taskDao.getOccurrenceById(occurrenceId) ?: return
        taskDao.updateOccurrence(occ.copy(isDisabledForDate = true))
        NotificationHelper.cancelOccurrenceNotification(context, occurrenceId)
        refreshWidget()
    }

    suspend fun restoreOccurrence(occurrenceId: Long) {
        val occ = taskDao.getOccurrenceById(occurrenceId) ?: return
        taskDao.updateOccurrence(occ.copy(isDisabledForDate = false))
        refreshWidget()
    }

    suspend fun deleteTaskDefinition(taskId: Long, fromDate: String) {
        db.withTransaction {
            taskDao.deletePendingFutureOccurrences(taskId, fromDate)
            taskDao.deleteDefinitionById(taskId)
        }
        refreshWidget()
    }

    suspend fun reorderOccurrences(reordered: List<TaskOccurrenceEntity>) {
        db.withTransaction {
            reordered.forEachIndexed { idx, occ ->
                taskDao.updateOccurrence(occ.copy(sortOrderSnapshot = idx + 1))
                val def = taskDao.getDefinitionById(occ.taskId)
                if (def != null) {
                    taskDao.updateDefinition(def.copy(sortOrder = idx + 1))
                }
            }
        }
    }

    suspend fun setTaskDefinitionActive(taskId: Long, active: Boolean) {
        val def = taskDao.getDefinitionById(taskId) ?: return
        taskDao.updateDefinition(def.copy(isActive = active))
        val today = DateUtil.todayIso()
        val occ = taskDao.getOccurrenceByTaskAndDate(taskId, today)
        if (occ != null) {
            taskDao.updateOccurrence(occ.copy(isDisabledForDate = !active))
        }
        refreshWidget()
    }

    suspend fun setRoutineMode(date: String, mode: RoutineMode) {
        reviewDao.upsertMode(DailyModeOverrideEntity(date = date, mode = mode.name))
    }

    suspend fun saveReview(review: DailyReviewEntity) {
        reviewDao.upsert(review.copy(updatedAt = System.currentTimeMillis()))
    }

    // ---- Habits ----
    suspend fun setHabitStatus(habitId: Long, date: String, status: String) {
        habitFocusDao.upsertHabitLog(
            HabitLogEntity(
                habitId = habitId,
                scheduledDate = date,
                status = status,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun addCustomHabit(name: String, repeatDaysMask: Int) {
        val count = habitFocusDao.countHabits()
        habitFocusDao.insertHabit(
            HabitDefinitionEntity(
                name = name.trim(),
                iconName = "check_circle",
                linkedMetric = null,
                repeatDaysMask = repeatDaysMask,
                isCustom = true,
                sortOrder = count + 1
            )
        )
    }

    suspend fun deleteHabit(habit: HabitDefinitionEntity) {
        val today = DateUtil.todayIso()
        val now = System.currentTimeMillis()
        db.withTransaction {
            habitFocusDao.updateHabit(
                habit.copy(
                    isActive = false,
                    validUntilDate = today,
                    archivedAt = now,
                    updatedAt = now
                )
            )
            habit.linkedTaskDefinitionId?.let { taskId ->
                val task = taskDao.getDefinitionById(taskId)
                if (task != null && task.linkedPrayerType == null && !task.isGymTask) {
                    taskDao.updateDefinition(task.copy(isActive = false, validUntilDate = today))
                    taskDao.disablePendingOccurrences(listOf(taskId), today)
                }
            }
        }
        rescheduleAllNotifications()
    }

    private suspend fun syncDerivedHabitsForDate(date: String) {
        val habits = habitFocusDao.getAllHabitsOnce()
        val occs = taskDao.getAllOccurrencesForDateOnce(date).filter { !it.isDisabledForDate }
        val prayers = prayerDao.getPrayersForDateOnce(date)
        val settings = prefs.getSettingsOnce()
        val waterTotal = nutritionDao.getWaterForDateOnce(date).sumOf { it.amountMl }
        val proteinTotal = nutritionDao.getAllProteinOnce()
            .filter { it.scheduledDate == date }
            .sumOf { it.grams }

        habits.forEach { h ->
            val linkedTaskId = h.linkedTaskDefinitionId
            if (linkedTaskId != null) {
                if (h.trackingType == "NUMERIC_TARGET") return@forEach
                val occurrence = occs.firstOrNull { it.taskId == linkedTaskId } ?: return@forEach
                val existing = habitFocusDao.getHabitLog(h.id, date)
                val linkedStatus = when (occurrence.status) {
                    TaskStatus.COMPLETED.name -> "COMPLETED"
                    TaskStatus.SKIPPED.name -> "SKIPPED"
                    TaskStatus.MISSED.name -> "MISSED"
                    else -> "PENDING"
                }

                if (existing?.status != linkedStatus) {
                    habitFocusDao.upsertHabitLog(
                        HabitLogEntity(
                            id = existing?.id ?: 0,
                            habitId = h.id,
                            scheduledDate = date,
                            status = linkedStatus,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                if (h.frequencyType == "TIMES_PER_WEEK" && h.weeklyTarget > 0) {
                    val weekStart = DateUtil.addDays(date, -DateUtil.dayOfWeekIndex(date))
                    val weekEnd = DateUtil.addDays(weekStart, 6)
                    val targetReached = habitFocusDao.countCompletedHabitLogs(h.id, weekStart, weekEnd) >= h.weeklyTarget
                    val futurePending = taskDao.getFuturePendingOccurrences(linkedTaskId, date)
                    if (targetReached) {
                        futurePending.forEach { future ->
                            taskDao.updateOccurrence(future.copy(isDisabledForDate = true))
                            NotificationHelper.cancelOccurrenceNotification(context, future.occurrenceId)
                        }
                    } else {
                        futurePending.filter { it.isDisabledForDate }.forEach { future ->
                            taskDao.updateOccurrence(future.copy(isDisabledForDate = false))
                        }
                    }
                }
                return@forEach
            }
            val metric = h.linkedMetric ?: return@forEach
            if (h.trackingType == "NUMERIC_TARGET" && metric in setOf("WATER", "PROTEIN")) {
                val target = h.targetValue ?: when (metric) {
                    "WATER" -> settings.waterTargetMl.toDouble()
                    else -> settings.proteinTargetGrams.toDouble()
                }
                val actual = when (metric) {
                    "WATER" -> waterTotal.toDouble()
                    else -> proteinTotal.toDouble()
                }
                val previousProgress = habitFocusDao.getHabitProgress(h.id, date)
                habitFocusDao.upsertHabitProgress(
                    HabitProgressEntity(
                        id = previousProgress?.id ?: 0,
                        habitId = h.id,
                        scheduledDate = date,
                        actualValue = actual,
                        targetSnapshot = target,
                        unitSnapshot = h.targetUnit,
                        note = previousProgress?.note.orEmpty(),
                        updatedAt = System.currentTimeMillis(),
                        completedAt = System.currentTimeMillis().takeIf { actual >= target }
                    )
                )
            }
            val completed = when (metric) {
                "QURAN" -> occs.any { it.titleSnapshot.contains("Quran", ignoreCase = true) && it.status == TaskStatus.COMPLETED.name }
                "PRAYERS" -> {
                    val fard = PrayerType.entries.filter { it.isFard }.map { it.name }.toSet()
                    val fardLogs = prayers.filter { it.prayerType in fard }
                    fardLogs.isNotEmpty() && fardLogs.all { it.status == TaskStatus.COMPLETED.name }
                }
                "GYM" -> occs.any { it.isGymTaskSnapshot && it.status == TaskStatus.COMPLETED.name }
                "MEDITATION" -> occs.any { it.titleSnapshot.contains("Meditation", ignoreCase = true) && it.status == TaskStatus.COMPLETED.name }
                "WATER" -> waterTotal >= (h.targetValue?.toInt() ?: settings.waterTargetMl)
                "PROTEIN" -> proteinTotal >= (h.targetValue?.toInt() ?: settings.proteinTargetGrams)
                "SLEEP" -> occs.any { it.titleSnapshot.startsWith("Sleep", ignoreCase = true) && it.status == TaskStatus.COMPLETED.name }
                else -> false
            }
            val existing = habitFocusDao.getHabitLog(h.id, date)
            if (completed) {
                habitFocusDao.upsertHabitLog(
                    HabitLogEntity(
                        id = existing?.id ?: 0,
                        habitId = h.id,
                        scheduledDate = date,
                        status = "COMPLETED",
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } else if (existing?.status == "COMPLETED") {
                habitFocusDao.upsertHabitLog(existing.copy(status = "PENDING", updatedAt = System.currentTimeMillis()))
            }
        }
    }

    suspend fun refreshHabitProgress(date: String) {
        db.withTransaction { syncDerivedHabitsForDate(date) }
    }

    // ---- Focus Mode ----
    suspend fun saveFocusSession(session: FocusSessionEntity) {
        habitFocusDao.insertFocusSession(session)
    }

    // ---- Gym & Workouts ----
    suspend fun saveWorkoutDayPlan(plan: WorkoutDayPlanEntity) {
        workoutDao.upsertDayPlan(plan)
    }

    suspend fun addExercise(exercise: ExerciseDefinitionEntity) {
        workoutDao.insertExercise(exercise)
        val plan = workoutDao.getDayPlan(exercise.cycleDay)
        if (plan != null && !plan.isConfiguredByUser) {
            workoutDao.upsertDayPlan(plan.copy(isConfiguredByUser = true))
        }
    }

    suspend fun updateExercise(exercise: ExerciseDefinitionEntity) {
        workoutDao.updateExercise(exercise)
    }

    suspend fun deleteExercise(exercise: ExerciseDefinitionEntity) {
        workoutDao.deleteExercise(exercise)
    }

    suspend fun replaceExercisesForDay(cycleDay: Int, exercises: List<ExerciseDefinitionEntity>) {
        db.withTransaction {
            workoutDao.deleteExercisesForDay(cycleDay)
            exercises.forEachIndexed { idx, ex ->
                workoutDao.insertExercise(ex.copy(id = 0, cycleDay = cycleDay, sortOrder = idx + 1))
            }
            val plan = workoutDao.getDayPlan(cycleDay)
            if (plan != null) {
                workoutDao.upsertDayPlan(plan.copy(isConfiguredByUser = exercises.isNotEmpty()))
            }
        }
    }

    /**
     * Completes a workout session atomically:
     * - saves session & set logs with PR detection
     * - marks today's Gym Workout task Completed
     * - syncs Gym habit
     * - advances active cycle day (1..7 loop)
     */
    suspend fun completeWorkoutSession(
        cycleDay: Int,
        dayTitle: String,
        scheduledDate: String,
        startTimestamp: Long,
        durationMinutes: Int,
        notes: String,
        isRestDay: Boolean,
        completedRecoveryItems: List<String>,
        sets: List<WorkoutSetLogEntity>
    ) {
        val nowMs = System.currentTimeMillis()
        ensureDateInitialized(scheduledDate)
        db.withTransaction {
            val sessionId = workoutDao.insertSession(
                WorkoutSessionEntity(
                    cycleDay = cycleDay,
                    dayTitleSnapshot = dayTitle,
                    scheduledDate = scheduledDate,
                    startTimestamp = startTimestamp,
                    endTimestamp = nowMs,
                    durationMinutes = durationMinutes.coerceAtLeast(1),
                    notes = notes,
                    isCompleted = true,
                    isRestDay = isRestDay,
                    completedRecoveryItemsText = completedRecoveryItems.joinToString("\n")
                )
            )

            if (!isRestDay && sets.isNotEmpty()) {
                val previousLogs = workoutDao.getAllSetLogsOnce().filter { it.isCompleted }
                val prChecked = sets.map { log ->
                    val prevBest = previousLogs
                        .filter { it.exerciseId == log.exerciseId }
                        .maxOfOrNull { it.weightKg * (1.0 + it.reps / 30.0) } ?: 0.0
                    val currentScore = log.weightKg * (1.0 + log.reps / 30.0)
                    val isPr = log.isCompleted && log.weightKg > 0.0 && currentScore > prevBest
                    log.copy(id = 0, sessionId = sessionId, isPersonalRecord = isPr, loggedAt = nowMs)
                }
                workoutDao.insertSetLogs(prChecked)
            }

            if (!isRestDay) {
                val gymOcc = taskDao.getGymOccurrence(scheduledDate)
                if (gymOcc != null) {
                    taskDao.updateOccurrence(
                        gymOcc.copy(
                            status = TaskStatus.COMPLETED.name,
                            completionTimestamp = nowMs,
                            statusChangedAt = nowMs,
                            actualDurationMinutes = durationMinutes.coerceAtLeast(1)
                        )
                    )
                }
            }
            syncDerivedHabitsForDate(scheduledDate)
        }
        val nextDay = if (cycleDay >= 7) 1 else cycleDay + 1
        prefs.updateSettings { it.copy(activeWorkoutCycleDay = nextDay) }
        refreshWidget()
    }

    suspend fun getRecentSetsForExercise(exerciseId: Long): List<WorkoutSetLogEntity> =
        workoutDao.getRecentSetsForExercise(exerciseId)

    // ---- Nutrition & Body Weight ----
    suspend fun addWater(date: String, amountMl: Int) {
        if (amountMl <= 0) return
        nutritionDao.insertWater(WaterLogEntity(scheduledDate = date, amountMl = amountMl))
        syncDerivedHabitsForDate(date)
    }

    suspend fun deleteWater(log: WaterLogEntity) {
        nutritionDao.deleteWater(log)
        syncDerivedHabitsForDate(log.scheduledDate)
    }

    suspend fun addProtein(date: String, foodName: String, grams: Int) {
        if (grams <= 0) return
        nutritionDao.insertProtein(ProteinLogEntity(scheduledDate = date, foodName = foodName.trim(), grams = grams))
        syncDerivedHabitsForDate(date)
    }

    suspend fun deleteProtein(log: ProteinLogEntity) {
        nutritionDao.deleteProtein(log)
        syncDerivedHabitsForDate(log.scheduledDate)
    }

    suspend fun addBodyWeight(date: String, weightKg: Double, note: String) {
        if (weightKg <= 0.0) return
        nutritionDao.insertWeight(BodyWeightLogEntity(scheduledDate = date, weightKg = weightKg, note = note.trim()))
    }

    suspend fun deleteBodyWeight(log: BodyWeightLogEntity) {
        nutritionDao.deleteWeight(log)
    }

    // ---- Weekly Reports ----
    suspend fun saveWeeklyReport(report: WeeklyReportEntity) {
        habitFocusDao.upsertWeeklyReport(report)
    }

    // ---- Settings & Routine Reset ----
    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        prefs.updateSettings(transform)
        rescheduleAllNotifications()
    }

    suspend fun resetRoutineToDefaults(deleteHistory: Boolean) {
        db.withTransaction {
            val allDefs = taskDao.getAllDefinitionsOnce()
            allDefs.forEach { taskDao.deleteDefinition(it) }
            if (deleteHistory) {
                taskDao.getAllOccurrencesOnce().forEach { taskDao.deleteOccurrenceById(it.occurrenceId) }
            }
            taskDao.insertDefinitions(DatabaseSeeder.defaultTasks())
        }
        val today = DateUtil.todayIso()
        ensureDateInitialized(today)
        rescheduleAllNotifications()
        refreshWidget()
    }

    // ---- Backup / Restore ----
    suspend fun buildBackupJson(): String {
        val settings = prefs.getSettingsOnce()
        val payload = BackupPayload(
            settings = BackupManager.settingsToBackup(settings),
            taskDefinitions = taskDao.getAllDefinitionsOnce(),
            taskOccurrences = taskDao.getAllOccurrencesOnce(),
            prayerRecords = prayerDao.getAllPrayersOnce(),
            dailyReviews = reviewDao.getAllReviewsOnce(),
            dailyModeOverrides = reviewDao.getAllModesOnce(),
            workoutDayPlans = workoutDao.getAllDayPlansOnce(),
            exercises = workoutDao.getAllExercisesOnce(),
            workoutSessions = workoutDao.getAllSessionsOnce(),
            workoutSetLogs = workoutDao.getAllSetLogsOnce(),
            waterLogs = nutritionDao.getAllWaterOnce(),
            proteinLogs = nutritionDao.getAllProteinOnce(),
            bodyWeightLogs = nutritionDao.getAllWeightsOnce(),
            habits = habitFocusDao.getAllHabitsOnce(),
            habitLogs = habitFocusDao.getAllHabitLogsOnce(),
            habitProgress = habitFocusDao.getAllHabitProgressOnce(),
            focusSessions = habitFocusDao.getAllFocusSessionsOnce(),
            weeklyReports = habitFocusDao.getAllWeeklyReportsOnce()
        )
        return BackupManager.exportToJson(payload)
    }

    suspend fun getExistingTaskTitles(): Set<String> =
        taskDao.getAllDefinitionsOnce().map { it.title }.toSet()

    suspend fun restoreFromBackup(payload: BackupPayload, replaceExisting: Boolean) {
        db.withTransaction {
            if (replaceExisting) {
                taskDao.deleteAllOccurrences()
                taskDao.deleteAllDefinitions()
                prayerDao.deleteAll()
                reviewDao.deleteAllReviews()
                reviewDao.deleteAllModes()
                workoutDao.deleteAllSetLogs()
                workoutDao.deleteAllSessions()
                workoutDao.deleteAllExercises()
                workoutDao.deleteAllDayPlans()
                nutritionDao.deleteAllWater()
                nutritionDao.deleteAllProtein()
                nutritionDao.deleteAllWeights()
                habitFocusDao.deleteAllHabitLogs()
                habitFocusDao.deleteAllHabitProgress()
                habitFocusDao.deleteAllHabits()
                habitFocusDao.deleteAllFocusSessions()
                habitFocusDao.deleteAllWeeklyReports()
            }

            val taskIds = mutableMapOf<Long, Long>()
            payload.taskDefinitions.forEach { definition ->
                taskIds[definition.id] = taskDao.insertDefinition(
                    if (replaceExisting) definition else definition.copy(id = 0)
                )
            }
            val orphanTaskIds = (payload.taskOccurrences.map { it.taskId } +
                payload.focusSessions.mapNotNull { it.taskId })
                .distinct()
                .filterNot { it in taskIds }
                .associateWithIndexed { index, _ -> Long.MIN_VALUE + index }

            payload.taskOccurrences.forEach { occ ->
                val mappedTaskId = taskIds[occ.taskId] ?: orphanTaskIds.getValue(occ.taskId)
                val restored = occ.copy(
                    occurrenceId = if (replaceExisting) occ.occurrenceId else 0,
                    taskId = mappedTaskId
                )
                if (replaceExisting) taskDao.insertOccurrenceReplace(restored)
                else taskDao.insertOccurrenceIgnore(restored)
            }
            payload.prayerRecords.forEach {
                if (replaceExisting) prayerDao.insertReplace(it) else prayerDao.insertIgnore(it.copy(id = 0))
            }
            payload.dailyReviews.forEach {
                if (replaceExisting) reviewDao.upsert(it) else reviewDao.insertReviewIfAbsent(it)
            }
            payload.dailyModeOverrides.forEach {
                if (replaceExisting) reviewDao.upsertMode(it) else reviewDao.insertModeIfAbsent(it)
            }
            payload.workoutDayPlans.forEach {
                if (replaceExisting) workoutDao.upsertDayPlan(it) else workoutDao.insertDayPlanIfAbsent(it)
            }
            val exerciseIds = payload.exercises.associate { exercise ->
                exercise.id to workoutDao.insertExercise(
                    if (replaceExisting) exercise else exercise.copy(id = 0)
                )
            }.toMutableMap()
            val orphanExerciseIds = payload.workoutSetLogs.map { it.exerciseId }
                .distinct()
                .filterNot { it in exerciseIds }
                .associateWithIndexed { index, _ -> Long.MIN_VALUE + index }
            val sessionIds = payload.workoutSessions.associate { session ->
                session.id to workoutDao.insertSession(
                    if (replaceExisting) session else session.copy(id = 0)
                )
            }.toMutableMap()
            val orphanSessionIds = payload.workoutSetLogs.map { it.sessionId }
                .distinct()
                .filterNot { it in sessionIds }
                .associateWithIndexed { index, _ -> Long.MIN_VALUE + index }
            payload.workoutSetLogs.forEach { log ->
                val restored = log.copy(
                    id = if (replaceExisting) log.id else 0,
                    sessionId = sessionIds[log.sessionId] ?: orphanSessionIds.getValue(log.sessionId),
                    exerciseId = exerciseIds[log.exerciseId] ?: orphanExerciseIds.getValue(log.exerciseId)
                )
                workoutDao.insertSetLog(restored)
            }
            val habitIds = payload.habits.associate { habit ->
                val existing = if (!replaceExisting && habit.sourcePresetItemId != null) {
                    habitFocusDao.getHabitByPresetItemId(habit.sourcePresetItemId)
                } else null
                val mappedTaskId = habit.linkedTaskDefinitionId?.let { taskIds[it] }
                habit.id to (existing?.id ?: habitFocusDao.insertHabit(
                    if (replaceExisting) habit.copy(linkedTaskDefinitionId = mappedTaskId)
                    else habit.copy(id = 0, linkedTaskDefinitionId = mappedTaskId)
                ))
            }.toMutableMap()
            val orphanHabitIds = (payload.habitLogs.map { it.habitId } +
                payload.habitProgress.map { it.habitId })
                .distinct()
                .filterNot { it in habitIds }
                .associateWithIndexed { index, _ -> Long.MIN_VALUE + index }
            payload.waterLogs.forEach { log ->
                val mappedHabitId = log.sourceHabitId?.let { habitIds[it] }
                if (!replaceExisting && mappedHabitId != null &&
                    nutritionDao.getWaterLogForHabit(mappedHabitId, log.scheduledDate) != null
                ) return@forEach
                nutritionDao.insertWater(
                    log.copy(
                        id = if (replaceExisting) log.id else 0,
                        sourceHabitId = mappedHabitId
                    )
                )
            }
            payload.proteinLogs.forEach { log ->
                val mappedHabitId = log.sourceHabitId?.let { habitIds[it] }
                if (!replaceExisting && mappedHabitId != null &&
                    nutritionDao.getProteinLogForHabit(mappedHabitId, log.scheduledDate) != null
                ) return@forEach
                nutritionDao.insertProtein(
                    log.copy(
                        id = if (replaceExisting) log.id else 0,
                        sourceHabitId = mappedHabitId
                    )
                )
            }
            payload.bodyWeightLogs.forEach { nutritionDao.insertWeight(if (replaceExisting) it else it.copy(id = 0)) }
            payload.habitLogs.forEach { log ->
                val mappedHabitId = habitIds[log.habitId] ?: orphanHabitIds.getValue(log.habitId)
                if (!replaceExisting && habitFocusDao.getHabitLog(mappedHabitId, log.scheduledDate) != null) {
                    return@forEach
                }
                val restored = log.copy(
                    id = if (replaceExisting) log.id else 0,
                    habitId = mappedHabitId
                )
                habitFocusDao.upsertHabitLog(restored)
            }
            payload.habitProgress.forEach { progress ->
                val mappedHabitId = habitIds[progress.habitId] ?: orphanHabitIds.getValue(progress.habitId)
                if (!replaceExisting && habitFocusDao.getHabitProgress(mappedHabitId, progress.scheduledDate) != null) {
                    return@forEach
                }
                habitFocusDao.upsertHabitProgress(
                    progress.copy(
                        id = if (replaceExisting) progress.id else 0,
                        habitId = mappedHabitId
                    )
                )
            }
            payload.focusSessions.forEach { session ->
                val mappedTaskId = session.taskId?.let { taskIds[it] ?: orphanTaskIds.getValue(it) }
                habitFocusDao.insertFocusSession(
                    session.copy(
                        id = if (replaceExisting) session.id else 0,
                        taskId = mappedTaskId
                    )
                )
            }
            payload.weeklyReports.forEach {
                if (replaceExisting) habitFocusDao.upsertWeeklyReport(it)
                else habitFocusDao.insertWeeklyReportIfAbsent(it)
            }
        }
        if (replaceExisting) {
            payload.settings?.let { b ->
                prefs.updateSettings { BackupManager.applyBackupSettings(it, b) }
            }
        }
        ensureDateInitialized(DateUtil.todayIso())
        rescheduleAllNotifications()
        refreshWidget()
    }

    private inline fun <K> List<K>.associateWithIndexed(valueSelector: (Int, K) -> Long): Map<K, Long> =
        mapIndexed { index, key -> key to valueSelector(index, key) }.toMap()

    suspend fun rescheduleAllNotifications() {
        val settings = prefs.getSettingsOnce()
        val today = DateUtil.todayIso()
        val occs = taskDao.getAllOccurrencesForDateOnce(today)
        val defs = taskDao.getAllDefinitionsOnce().associateBy { it.id }
        occs.forEach { occ ->
            val lead = defs[occ.taskId]?.reminderLeadMinutes ?: settings.defaultReminderLeadMinutes
            NotificationHelper.scheduleOccurrenceReminder(context, occ, lead, settings)
        }
        habitFocusDao.getAllHabitsOnce().forEach { habit ->
            if (habit.linkedTaskDefinitionId == null) {
                NotificationHelper.scheduleHabitReminder(context, habit, today)
            } else {
                NotificationHelper.cancelHabitReminder(context, habit.id)
            }
        }
        NotificationHelper.scheduleDailyReminders(context, settings)
    }

    fun refreshWidget() {
        DisciplineWidgetActions.triggerRefresh(context)
    }
}
