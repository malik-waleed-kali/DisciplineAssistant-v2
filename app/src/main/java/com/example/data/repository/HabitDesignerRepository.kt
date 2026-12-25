package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.HabitDefinitionEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitProgressEntity
import com.example.data.local.ProteinLogEntity
import com.example.data.local.TaskDefinitionEntity
import com.example.data.local.WaterLogEntity
import com.example.data.model.CustomHabitInput
import com.example.data.model.HabitCategory
import com.example.data.model.HabitFrequency
import com.example.data.model.HabitTrackingType
import com.example.data.model.PresetHabitItem
import com.example.data.model.PresetHabitPlan
import com.example.data.model.PrayerType
import com.example.data.model.TaskStatus
import com.example.domain.DateUtil
import com.example.notifications.NotificationHelper
import kotlinx.coroutines.flow.Flow

data class HabitChangeSnapshot(val habit: HabitDefinitionEntity)

data class PlanApplyResult(
    val addedHabitNames: List<String>,
    val pausedTaskCount: Int
)

class HabitDesignerRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val disciplineRepository: DisciplineRepository
) {
    private val taskDao = db.taskDao()
    private val habitDao = db.habitAndFocusDao()
    private val nutritionDao = db.nutritionDao()

    val presetPlans: List<PresetHabitPlan> = HabitPlanCatalog.builtInPlans()
    val allHabitsFlow: Flow<List<HabitDefinitionEntity>> = habitDao.observeAllHabits()
    val allHabitLogsFlow: Flow<List<HabitLogEntity>> = habitDao.observeAllHabitLogs()
    val allProgressFlow: Flow<List<HabitProgressEntity>> = habitDao.observeAllHabitProgress()
    val allTaskDefinitionsFlow: Flow<List<TaskDefinitionEntity>> = taskDao.observeAllDefinitions()

    fun observeProgressBetween(startDate: String, endDate: String): Flow<List<HabitProgressEntity>> =
        habitDao.observeHabitProgressBetween(startDate, endDate)

    suspend fun applyPlan(
        plan: PresetHabitPlan,
        selectedIds: Set<String>,
        replaceExisting: Boolean
    ): PlanApplyResult {
        require(plan.id in presetPlans.map { it.id }) { "Unknown built-in plan." }
        require(selectedIds.isNotEmpty()) { "Select at least one habit." }
        val selected = plan.habits.filter { it.id in selectedIds }
        require(selected.size == selectedIds.size) { "The selection contains a habit not in this plan." }
        val today = DateUtil.todayIso()
        disciplineRepository.ensureDateInitialized(today)
        val selectedTaskIds = selected.mapNotNull { it.taskDefinitionId }.toSet()
        var pausedCount = 0

        db.withTransaction {
            val definitions = taskDao.getAllDefinitionsOnce()
            val selectedTaskDefinitions = selectedTaskIds.mapNotNull { id ->
                definitions.firstOrNull { it.id == id } ?: com.example.data.local.UserRoutineData.tasks()
                    .firstOrNull { it.id == id }
            }
            val resolvedTaskIds = selectedTaskDefinitions.map { it.id }.toSet()

            if (replaceExisting) {
                val toPause = definitions.filter {
                    it.isActive &&
                        it.id !in resolvedTaskIds &&
                        it.linkedPrayerType == null &&
                        !it.isGymTask
                }
                toPause.forEach { task ->
                    taskDao.updateDefinition(task.copy(isActive = false, validUntilDate = today))
                }
                if (toPause.isNotEmpty()) {
                    taskDao.disablePendingOccurrences(toPause.map { it.id }, today)
                }
                pausedCount = toPause.size

                val selectedItemKeys = selected.map { sourceItemId(plan.id, it) }.toSet()
                habitDao.getAllHabitsOnce()
                    .filter { it.isActive && it.sourcePresetItemId != null && it.sourcePresetItemId !in selectedItemKeys }
                    .forEach { habit ->
                        habitDao.updateHabit(habit.copy(isActive = false, updatedAt = System.currentTimeMillis()))
                    }
            }

            selected.forEachIndexed { index, item ->
                val taskDefinition = item.taskDefinitionId?.let { taskId ->
                    val existing = taskDao.getDefinitionById(taskId)
                    when {
                        existing != null -> existing.copy(isActive = true, validUntilDate = null)
                        else -> selectedTaskDefinitions.firstOrNull { it.id == taskId }?.copy(isActive = true)
                    }
                }
                if (taskDefinition != null) {
                    if (taskDao.getDefinitionById(taskDefinition.id) == null) {
                        taskDao.insertDefinition(taskDefinition)
                    } else {
                        taskDao.updateDefinition(taskDefinition)
                    }
                }

                val itemKey = sourceItemId(plan.id, item)
                val previous = habitDao.getHabitByPresetItemId(itemKey)
                val now = System.currentTimeMillis()
                val habit = HabitDefinitionEntity(
                    id = previous?.id ?: 0,
                    name = taskDefinition?.title ?: item.title,
                    iconName = taskDefinition?.iconName ?: item.iconName,
                    linkedMetric = item.linkedMetric,
                    repeatDaysMask = item.selectedWeekdaysMask,
                    isCustom = false,
                    isActive = true,
                    sortOrder = previous?.sortOrder ?: index + 1,
                    category = item.category.name,
                    note = taskDefinition?.description ?: item.description,
                    timeBlock = item.timeBlock.name,
                    frequencyType = item.frequency.name,
                    weeklyTarget = item.weeklyTarget,
                    trackingType = item.trackingType.name,
                    targetValue = item.targetValue,
                    targetUnit = item.targetUnit,
                    startTimeMinutes = taskDefinition?.startTimeMinutes ?: item.suggestedTimeMinutes,
                    reminderEnabled = previous?.reminderEnabled ?: false,
                    reminderTimeMinutes = previous?.reminderTimeMinutes,
                    isMandatory = taskDefinition?.isMandatory ?: item.isMandatory,
                    showInToday = taskDefinition != null,
                    createdAt = previous?.createdAt?.takeIf { it > 0 } ?: now,
                    updatedAt = now,
                    validFromDate = previous?.validFromDate ?: today,
                    validUntilDate = null,
                    linkedTaskDefinitionId = taskDefinition?.id,
                    sourcePresetId = plan.id,
                    sourcePresetItemId = itemKey,
                    archivedAt = null
                )
                if (previous == null) habitDao.insertHabit(habit) else habitDao.updateHabit(habit)
            }

            if (resolvedTaskIds.isNotEmpty()) {
                taskDao.enablePendingOccurrences(resolvedTaskIds.toList(), today)
            }
        }

        disciplineRepository.ensureDateInitialized(today)
        disciplineRepository.ensureDateInitialized(DateUtil.addDays(today, 1))
        disciplineRepository.rescheduleAllNotifications()
        disciplineRepository.refreshWidget()
        return PlanApplyResult(selected.map { it.title }, pausedCount)
    }

    /** Creates or updates a custom habit and syncs a linked Today task when requested. */
    suspend fun createOrUpdateCustomHabit(input: CustomHabitInput): Long = saveCustomHabit(input)

    suspend fun saveCustomHabit(input: CustomHabitInput): Long {
        require(input.validationError() == null) { input.validationError() ?: "Invalid habit." }
        val today = DateUtil.todayIso()
        val now = System.currentTimeMillis()
        var savedId = 0L

        db.withTransaction {
            val previous = input.id?.let { habitDao.getHabitById(it) }
            require(input.id == null || previous?.isCustom == true && previous.sourcePresetItemId == null) {
                "Only custom habits can be edited here."
            }
            var linkedTaskId = previous?.linkedTaskDefinitionId
            val unitIsMinutes = input.targetUnit.equals("minutes", ignoreCase = true) ||
                input.targetUnit.equals("mins", ignoreCase = true) ||
                input.targetUnit.equals("min", ignoreCase = true)
            val durationMinutes = if (input.trackingType == HabitTrackingType.NUMERIC_TARGET && unitIsMinutes) {
                input.targetValue?.toInt()?.coerceAtLeast(0) ?: 0
            } else 0
            if (input.showInToday) {
                val repeatType = when (input.frequency) {
                    HabitFrequency.SPECIFIC_WEEKDAYS -> "CUSTOM_DAYS"
                    else -> "DAILY"
                }
                val updatedTask = linkedTaskId?.let { taskDao.getDefinitionById(it) }
                    ?.takeIf { it.linkedPrayerType == null && !it.isGymTask }
                    ?.copy(
                        title = input.name.trim(),
                        description = input.note.trim(),
                        category = input.category.toTaskCategory(),
                        section = input.timeBlock.taskSection ?: "ANYTIME",
                        iconName = input.iconName,
                        startTimeMinutes = input.startTimeMinutes,
                        durationMinutes = durationMinutes,
                        repeatType = repeatType,
                        repeatDaysMask = input.weekdayMask(),
                        isMandatory = input.isMandatory,
                        isActive = true,
                        validUntilDate = null
                    )

                linkedTaskId = if (updatedTask != null) {
                    taskDao.updateDefinition(updatedTask)
                    updatedTask.id
                } else {
                    taskDao.insertDefinition(
                        TaskDefinitionEntity(
                            title = input.name.trim(),
                            description = input.note.trim(),
                            category = input.category.toTaskCategory(),
                            section = input.timeBlock.taskSection ?: "ANYTIME",
                            iconName = input.iconName,
                            startTimeMinutes = input.startTimeMinutes,
                            durationMinutes = durationMinutes,
                            repeatType = repeatType,
                            repeatDaysMask = input.weekdayMask(),
                            isMandatory = input.isMandatory,
                            sortOrder = (taskDao.getAllDefinitionsOnce().maxOfOrNull { it.sortOrder } ?: 0) + 1,
                            validFromDate = today
                        )
                    )
                }
            } else if (linkedTaskId != null) {
                val task = taskDao.getDefinitionById(linkedTaskId)
                if (task != null && task.linkedPrayerType == null && !task.isGymTask) {
                    taskDao.updateDefinition(task.copy(isActive = false, validUntilDate = today))
                    taskDao.disablePendingOccurrences(listOf(task.id), today)
                }
                linkedTaskId = null
            }

            val category = input.category.name
            val habit = HabitDefinitionEntity(
                id = previous?.id ?: 0,
                name = input.name.trim(),
                iconName = input.iconName,
                linkedMetric = previous?.linkedMetric,
                repeatDaysMask = input.weekdayMask(),
                isCustom = true,
                isActive = true,
                sortOrder = previous?.sortOrder ?: habitDao.countHabits() + 1,
                category = category,
                note = input.note.trim(),
                timeBlock = input.timeBlock.name,
                frequencyType = input.frequency.name,
                weeklyTarget = input.weeklyTarget,
                trackingType = input.trackingType.name,
                targetValue = input.targetValue,
                targetUnit = input.targetUnit.trim(),
                startTimeMinutes = input.startTimeMinutes,
                reminderEnabled = input.reminderEnabled,
                reminderTimeMinutes = input.reminderTimeMinutes,
                isMandatory = input.isMandatory,
                showInToday = input.showInToday,
                createdAt = previous?.createdAt?.takeIf { it > 0 } ?: now,
                updatedAt = now,
                validFromDate = previous?.validFromDate ?: today,
                linkedTaskDefinitionId = linkedTaskId,
                sourcePresetItemId = null,
                archivedAt = null
            )
            savedId = if (previous == null) habitDao.insertHabit(habit) else {
                habitDao.updateHabit(habit)
                previous.id
            }
            syncWeeklyTargetSchedule(habit.copy(id = savedId), today)
        }

        if (input.showInToday) disciplineRepository.ensureDateInitialized(today)
        disciplineRepository.ensureDateInitialized(DateUtil.addDays(today, 1))
        scheduleReminder(savedId, skipToday = false)
        disciplineRepository.rescheduleAllNotifications()
        return savedId
    }

    suspend fun setHabitStatus(habitId: Long, date: String, status: String) {
        require(status in setOf("COMPLETED", "SKIPPED", "PAUSED", "PENDING", "MISSED")) {
            "Unsupported habit status."
        }
        val habit = habitDao.getHabitById(habitId) ?: error("Habit no longer exists.")
        require(habit.isActive && habit.archivedAt == null) { "This habit is paused or archived." }
        require(habit.trackingType == HabitTrackingType.CHECK_OFF.name) {
            "Numeric habits must be updated with progress."
        }
        val scheduledWeekday = habit.frequencyType != "SPECIFIC_WEEKDAYS" ||
            (habit.repeatDaysMask and DateUtil.dayOfWeekBit(date)) != 0
        require(scheduledWeekday) { "This habit is not scheduled for that weekday." }

        val linkedTaskId = habit.linkedTaskDefinitionId
        if (linkedTaskId != null) {
            disciplineRepository.ensureDateInitialized(date)
            val occurrence = taskDao.getOccurrenceByTaskAndDate(linkedTaskId, date)
            if (occurrence == null && habit.frequencyType == HabitFrequency.TIMES_PER_WEEK.name) {
                habitDao.upsertHabitLog(
                    HabitLogEntity(
                        habitId = habitId,
                        scheduledDate = date,
                        status = status,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                scheduleReminder(habitId, skipToday = status == "COMPLETED" && date == DateUtil.todayIso())
                return
            }
            val scheduledOccurrence = occurrence ?: error("No task is scheduled for this habit on that date.")
            if (scheduledOccurrence.isGymTaskSnapshot) {
                error("Complete this habit through the Gym screen.")
            }
            if (status == "PAUSED") {
                habitDao.upsertHabitLog(
                    HabitLogEntity(
                        habitId = habitId,
                        scheduledDate = date,
                        status = status,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } else {
                val taskStatus = runCatching { TaskStatus.valueOf(status) }
                    .getOrElse { error("Unsupported task status.") }
                if (scheduledOccurrence.linkedPrayerTypeSnapshot != null) {
                    val prayerType = PrayerType.valueOf(scheduledOccurrence.linkedPrayerTypeSnapshot)
                    disciplineRepository.setPrayerStatus(date, prayerType, taskStatus)
                } else {
                    disciplineRepository.setOccurrenceStatus(scheduledOccurrence.occurrenceId, taskStatus)
                }
            }
        } else {
            habitDao.upsertHabitLog(
                HabitLogEntity(
                    habitId = habitId,
                    scheduledDate = date,
                    status = status,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        scheduleReminder(habitId, skipToday = status == "COMPLETED" && date == DateUtil.todayIso())
    }

    suspend fun saveNumericProgress(
        habitId: Long,
        date: String,
        actualValue: Double,
        note: String = ""
    ): HabitProgressEntity {
        require(actualValue.isFinite() && actualValue >= 0.0) { "Enter a non-negative progress value." }
        val habit = habitDao.getHabitById(habitId) ?: error("Habit no longer exists.")
        require(habit.isActive && habit.archivedAt == null) { "This habit is paused or archived." }
        require(habit.trackingType == HabitTrackingType.NUMERIC_TARGET.name) {
            "This habit does not use numeric progress."
        }
        val target = habit.targetValue ?: error("This habit has no numeric target.")
        val now = System.currentTimeMillis()

        val previous = habitDao.getHabitProgress(habitId, date)
        var savedProgress: HabitProgressEntity? = null
        db.withTransaction {
            val effectiveValue = when (habit.linkedMetric) {
                "WATER" -> {
                    require(actualValue % 1.0 == 0.0) { "Water progress must use whole milliliters." }
                    val logs = nutritionDao.getWaterForDateOnce(date)
                    val externalTotal = logs.filter { it.sourceHabitId != habitId }.sumOf { it.amountMl }
                    require(actualValue >= externalTotal) {
                        "Existing water entries already total $externalTotal ml; adjust them in Nutrition first."
                    }
                    val sourceAmount = actualValue.toInt() - externalTotal
                    val existing = nutritionDao.getWaterLogForHabit(habitId, date)
                    if (sourceAmount == 0) {
                        if (existing != null) nutritionDao.deleteWater(existing)
                    } else {
                        nutritionDao.insertWater(
                            WaterLogEntity(
                                id = existing?.id ?: 0,
                                scheduledDate = date,
                                amountMl = sourceAmount,
                                loggedAt = now,
                                sourceHabitId = habitId
                            )
                        )
                    }
                    actualValue
                }
                "PROTEIN" -> {
                    require(actualValue % 1.0 == 0.0) { "Protein progress must use whole grams." }
                    val logs = nutritionDao.getAllProteinOnce().filter { it.scheduledDate == date }
                    val externalTotal = logs.filter { it.sourceHabitId != habitId }.sumOf { it.grams }
                    require(actualValue >= externalTotal) {
                        "Existing protein entries already total $externalTotal g; adjust them in Nutrition first."
                    }
                    val sourceAmount = actualValue.toInt() - externalTotal
                    val existing = nutritionDao.getProteinLogForHabit(habitId, date)
                    if (sourceAmount == 0) {
                        if (existing != null) nutritionDao.deleteProtein(existing)
                    } else {
                        nutritionDao.insertProtein(
                            ProteinLogEntity(
                                id = existing?.id ?: 0,
                                scheduledDate = date,
                                foodName = habit.name,
                                grams = sourceAmount,
                                loggedAt = now,
                                sourceHabitId = habitId
                            )
                        )
                    }
                    actualValue
                }
                else -> actualValue
            }
            val completedAt = now.takeIf { effectiveValue >= target }
            val progress = HabitProgressEntity(
                id = previous?.id ?: 0,
                habitId = habitId,
                scheduledDate = date,
                actualValue = effectiveValue,
                targetSnapshot = target,
                unitSnapshot = habit.targetUnit,
                note = note.trim(),
                updatedAt = now,
                completedAt = completedAt
            )
            habitDao.upsertHabitProgress(progress)
            val existingLog = habitDao.getHabitLog(habitId, date)
            habitDao.upsertHabitLog(
                HabitLogEntity(
                    id = existingLog?.id ?: 0,
                    habitId = habitId,
                    scheduledDate = date,
                    status = if (completedAt != null) "COMPLETED" else "PENDING",
                    updatedAt = now
                )
            )
            savedProgress = progress
        }
        disciplineRepository.refreshHabitProgress(date)
        val result = savedProgress ?: error("Unable to save habit progress.")
        scheduleReminder(habitId, skipToday = result.completedAt != null && date == DateUtil.todayIso())
        return result
    }

    suspend fun setHabitActive(habitId: Long, active: Boolean, archive: Boolean = false): HabitChangeSnapshot {
        val today = DateUtil.todayIso()
        var snapshot: HabitDefinitionEntity? = null
        db.withTransaction {
            val habit = habitDao.getHabitById(habitId) ?: error("Habit no longer exists.")
            snapshot = habit
            val next = habit.copy(
                isActive = active,
                validUntilDate = if (active) null else today,
                archivedAt = if (archive) System.currentTimeMillis() else if (active) null else habit.archivedAt,
                updatedAt = System.currentTimeMillis()
            )
            habitDao.updateHabit(next)
            habit.linkedTaskDefinitionId?.let { taskId ->
                val task = taskDao.getDefinitionById(taskId)
                if (task != null && task.linkedPrayerType == null && !task.isGymTask) {
                    taskDao.updateDefinition(task.copy(isActive = active, validUntilDate = if (active) null else today))
                    if (active) taskDao.enablePendingOccurrences(listOf(taskId), today)
                    else taskDao.disablePendingOccurrences(listOf(taskId), today)
                    if (active) syncWeeklyTargetSchedule(habit.copy(isActive = true), today)
                }
            }
        }
        val previous = snapshot ?: error("Habit no longer exists.")
        scheduleReminder(habitId, skipToday = false)
        disciplineRepository.ensureDateInitialized(today)
        disciplineRepository.rescheduleAllNotifications()
        return HabitChangeSnapshot(previous)
    }

    suspend fun restoreHabit(snapshot: HabitChangeSnapshot) {
        db.withTransaction {
            habitDao.updateHabit(snapshot.habit)
            snapshot.habit.linkedTaskDefinitionId?.let { taskId ->
                val task = taskDao.getDefinitionById(taskId)
                if (task != null && task.linkedPrayerType == null && !task.isGymTask) {
                    taskDao.updateDefinition(
                        task.copy(
                            isActive = snapshot.habit.isActive,
                            validUntilDate = snapshot.habit.validUntilDate
                        )
                    )
                    if (snapshot.habit.isActive) taskDao.enablePendingOccurrences(listOf(taskId), DateUtil.todayIso())
                    else taskDao.disablePendingOccurrences(listOf(taskId), DateUtil.todayIso())
                    if (snapshot.habit.isActive) syncWeeklyTargetSchedule(snapshot.habit, DateUtil.todayIso())
                }
            }
        }
        scheduleReminder(snapshot.habit.id, skipToday = false)
        disciplineRepository.ensureDateInitialized(DateUtil.todayIso())
        disciplineRepository.rescheduleAllNotifications()
    }

    suspend fun getHabit(habitId: Long): HabitDefinitionEntity? = habitDao.getHabitById(habitId)

    suspend fun getHabitProgress(habitId: Long, date: String): HabitProgressEntity? =
        habitDao.getHabitProgress(habitId, date)

    suspend fun scheduleReminder(habitId: Long, skipToday: Boolean) {
        val habit = habitDao.getHabitById(habitId)
        if (habit == null || !habit.isActive || habit.archivedAt != null ||
            !habit.reminderEnabled || habit.reminderTimeMinutes == null ||
            habit.linkedTaskDefinitionId != null
        ) {
            NotificationHelper.cancelHabitReminder(context, habitId)
            return
        }
        var notBeforeDate = if (skipToday) DateUtil.addDays(DateUtil.todayIso(), 1) else DateUtil.todayIso()
        if (habit.frequencyType == HabitFrequency.TIMES_PER_WEEK.name && habit.weeklyTarget > 0) {
            val weekStart = DateUtil.addDays(notBeforeDate, -DateUtil.dayOfWeekIndex(notBeforeDate))
            val weekEnd = DateUtil.addDays(weekStart, 6)
            if (habitDao.countCompletedHabitLogs(habit.id, weekStart, weekEnd) >= habit.weeklyTarget) {
                notBeforeDate = DateUtil.addDays(weekEnd, 1)
            }
        }
        NotificationHelper.scheduleHabitReminder(
            context = context,
            habit = habit,
            notBeforeDate = notBeforeDate
        )
    }

    private fun sourceItemId(planId: String, item: PresetHabitItem): String =
        if (item.id.startsWith("task:")) item.id else "preset:$planId:${item.id.substringAfter(':')}"

    private suspend fun syncWeeklyTargetSchedule(habit: HabitDefinitionEntity, date: String) {
        val taskId = habit.linkedTaskDefinitionId ?: return
        if (habit.frequencyType == HabitFrequency.TIMES_PER_WEEK.name && habit.weeklyTarget > 0) {
            val weekStart = DateUtil.addDays(date, -DateUtil.dayOfWeekIndex(date))
            val weekEnd = DateUtil.addDays(weekStart, 6)
            val reached = habitDao.countCompletedHabitLogs(habit.id, weekStart, weekEnd) >= habit.weeklyTarget
            if (reached) {
                taskDao.disablePendingOccurrences(listOf(taskId), date)
                return
            }
        }
        taskDao.enablePendingOccurrences(listOf(taskId), date)
    }

    private fun HabitCategory.toTaskCategory(): String = when (this) {
        HabitCategory.SPIRITUALITY -> "SPIRITUAL"
        HabitCategory.HEALTH -> "NUTRITION"
        HabitCategory.FITNESS -> "FITNESS"
        HabitCategory.EDUCATION -> "SCHOOL"
        HabitCategory.PERSONAL_CARE -> "ROUTINE"
        HabitCategory.PRODUCTIVITY -> "MINDFULNESS"
        HabitCategory.LIFESTYLE -> "SLEEP"
        HabitCategory.CUSTOM -> "ROUTINE"
    }
}
