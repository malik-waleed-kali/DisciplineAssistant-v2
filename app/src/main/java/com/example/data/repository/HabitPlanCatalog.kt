package com.example.data.repository

import com.example.data.local.TaskDefinitionEntity
import com.example.data.local.UserRoutineData
import com.example.data.model.HabitCategory
import com.example.data.model.HabitFrequency
import com.example.data.model.HabitTimeBlock
import com.example.data.model.HabitTrackingType
import com.example.data.model.PresetHabitItem
import com.example.data.model.PresetHabitPlan

object HabitPlanCatalog {
    const val CORE_26 = "core_26"
    const val SPIRITUAL_FOCUS = "spiritual_focus"
    const val FITNESS_RECOVERY = "fitness_recovery"
    const val STARTER_LIGHT = "starter_light"

    fun builtInPlans(tasks: List<TaskDefinitionEntity> = UserRoutineData.tasks()): List<PresetHabitPlan> {
        val tasksById = tasks.associateBy { it.id }
        val coreIds = (1L..26L).toList()
        val coreHabits = coreIds.mapNotNull { id ->
            tasksById[id]?.toHabitItem("task:$id")
        }

        val spiritualTaskIds = listOf(3L, 4L, 5L, 9L, 13L, 15L, 17L, 20L, 21L, 24L, 25L)
        val spiritualHabits = spiritualTaskIds.mapNotNull { id ->
            tasksById[id]?.toHabitItem("task:$id")
        }

        val fitnessTaskIds = listOf(16L, 18L, 19L, 22L, 26L)
        val fitnessHabits = fitnessTaskIds.mapNotNull { id ->
            tasksById[id]?.toHabitItem("task:$id")
        } + listOf(
            PresetHabitItem(
                id = "$FITNESS_RECOVERY:water",
                title = "Water Target",
                description = "Track your daily water intake to stay hydrated.",
                category = HabitCategory.HEALTH,
                iconName = "water_drop",
                timeBlock = HabitTimeBlock.ANYTIME,
                trackingType = HabitTrackingType.NUMERIC_TARGET,
                targetValue = 2500.0,
                targetUnit = "ml",
                linkedMetric = "WATER"
            ),
            PresetHabitItem(
                id = "$FITNESS_RECOVERY:protein",
                title = "Protein Target",
                description = "Track daily protein intake to support recovery.",
                category = HabitCategory.FITNESS,
                iconName = "restaurant",
                timeBlock = HabitTimeBlock.ANYTIME,
                trackingType = HabitTrackingType.NUMERIC_TARGET,
                targetValue = 100.0,
                targetUnit = "g",
                linkedMetric = "PROTEIN"
            )
        )

        val starterHabits = listOfNotNull(
            tasksById[1L]?.toHabitItem("task:1"),
            tasksById[5L]?.toHabitItem("task:5"),
            PresetHabitItem(
                id = "$STARTER_LIGHT:hydration",
                title = "Hydration",
                description = "Build a steady daily hydration habit.",
                category = HabitCategory.HEALTH,
                iconName = "water_drop",
                timeBlock = HabitTimeBlock.ANYTIME,
                trackingType = HabitTrackingType.NUMERIC_TARGET,
                targetValue = 1000.0,
                targetUnit = "ml",
                linkedMetric = "WATER"
            ),
            PresetHabitItem(
                id = "$STARTER_LIGHT:focus",
                title = "15m Focused Work",
                description = "Spend 15 uninterrupted minutes on one focused task.",
                category = HabitCategory.PRODUCTIVITY,
                iconName = "self_improvement",
                timeBlock = HabitTimeBlock.ANYTIME,
                trackingType = HabitTrackingType.NUMERIC_TARGET,
                targetValue = 15.0,
                targetUnit = "mins",
                estimatedDurationMinutes = 15
            ),
            tasksById[26L]?.toHabitItem("task:26")
        )

        return listOf(
            PresetHabitPlan(
                id = CORE_26,
                title = "The Discipline Core (26 Tasks)",
                description = "Matches your existing default daily routine with full morning-to-night structure.",
                iconName = "checklist",
                habits = coreHabits
            ),
            PresetHabitPlan(
                id = SPIRITUAL_FOCUS,
                title = "Spiritual Focus",
                description = "5 Prayers, Tahajjud, Quran, Morning & Evening Wazaif, Surah Al-Fath, Al-Waqiah & Al-Mulk.",
                iconName = "mosque",
                habits = spiritualHabits
            ),
            PresetHabitPlan(
                id = FITNESS_RECOVERY,
                title = "Fitness & Recovery",
                description = "Gym Workout, Pre/Post-Workout meals, Water & Protein targets, 90-min rest, and Sleep.",
                iconName = "fitness_center",
                habits = fitnessHabits
            ),
            PresetHabitPlan(
                id = STARTER_LIGHT,
                title = "Starter Light (5 Essentials)",
                description = "Wake Up, Fajr, Hydration, 15m Focused Work, and Sleep for a calm start.",
                iconName = "auto_awesome",
                habits = starterHabits
            )
        )
    }

    private fun TaskDefinitionEntity.toHabitItem(itemId: String): PresetHabitItem {
        val category = when (category) {
            "SPIRITUAL" -> HabitCategory.SPIRITUALITY
            "FITNESS" -> HabitCategory.FITNESS
            "SCHOOL" -> HabitCategory.EDUCATION
            "HEALTH", "NUTRITION" -> HabitCategory.HEALTH
            "MINDFULNESS" -> HabitCategory.PRODUCTIVITY
            "SLEEP" -> HabitCategory.LIFESTYLE
            else -> HabitCategory.PERSONAL_CARE
        }
        val timeBlock = when (section) {
            "EARLY_MORNING" -> HabitTimeBlock.EARLY_MORNING
            "AFTER_SCHOOL" -> HabitTimeBlock.AFTER_SCHOOL
            "EVENING" -> HabitTimeBlock.EVENING
            "NIGHT" -> HabitTimeBlock.NIGHT
            else -> HabitTimeBlock.ANYTIME
        }
        val isWeekdays = repeatType == "WEEKDAYS"
        return PresetHabitItem(
            id = itemId,
            title = title,
            description = description,
            category = category,
            iconName = iconName,
            timeBlock = timeBlock,
            frequency = if (isWeekdays) HabitFrequency.SPECIFIC_WEEKDAYS else HabitFrequency.DAILY,
            selectedWeekdaysMask = if (isWeekdays) 0b0011111 else repeatDaysMask,
            suggestedTimeMinutes = startTimeMinutes,
            estimatedDurationMinutes = durationMinutes.takeIf { it > 0 },
            taskDefinitionId = id,
            linkedPrayerType = linkedPrayerType,
            isMandatory = isMandatory
        )
    }
}
