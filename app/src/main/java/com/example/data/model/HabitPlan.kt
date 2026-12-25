package com.example.data.model

enum class HabitCategory(val displayName: String, val iconName: String) {
    PRODUCTIVITY("Productivity", "auto_awesome"),
    HEALTH("Health", "favorite"),
    FITNESS("Fitness", "fitness_center"),
    SPIRITUALITY("Spirituality", "mosque"),
    EDUCATION("Education", "school"),
    PERSONAL_CARE("Personal Care", "spa"),
    LIFESTYLE("Lifestyle", "bedtime"),
    CUSTOM("Custom", "check_circle")
}

enum class HabitTimeBlock(val displayName: String, val taskSection: String?) {
    EARLY_MORNING("Early Morning", "EARLY_MORNING"),
    AFTER_SCHOOL("After School", "AFTER_SCHOOL"),
    EVENING("Evening", "EVENING"),
    NIGHT("Night", "NIGHT"),
    ANYTIME("Anytime", null)
}

enum class HabitFrequency(val displayName: String) {
    DAILY("Daily"),
    SPECIFIC_WEEKDAYS("Specific weekdays"),
    TIMES_PER_WEEK("Times per week")
}

enum class HabitTrackingType(val displayName: String) {
    CHECK_OFF("Check-off"),
    NUMERIC_TARGET("Numeric target")
}

data class PresetHabitItem(
    val id: String,
    val title: String,
    val description: String,
    val category: HabitCategory,
    val iconName: String,
    val timeBlock: HabitTimeBlock,
    val frequency: HabitFrequency = HabitFrequency.DAILY,
    val selectedWeekdaysMask: Int = 0b1111111,
    val weeklyTarget: Int = 0,
    val trackingType: HabitTrackingType = HabitTrackingType.CHECK_OFF,
    val targetValue: Double? = null,
    val targetUnit: String = "",
    val suggestedTimeMinutes: Int? = null,
    val estimatedDurationMinutes: Int? = null,
    val taskDefinitionId: Long? = null,
    val linkedPrayerType: String? = null,
    val linkedMetric: String? = null,
    val isMandatory: Boolean = false
)

data class PresetHabitPlan(
    val id: String,
    val title: String,
    val description: String,
    val iconName: String,
    val habits: List<PresetHabitItem>
) {
    val habitCount: Int get() = habits.size
    val categories: Set<HabitCategory> get() = habits.mapTo(linkedSetOf()) { it.category }
    val estimatedDailyMinutes: Int?
        get() {
            var total = 0
            habits.forEach { item ->
                val duration = item.estimatedDurationMinutes ?: return null
                total += when (item.frequency) {
                    HabitFrequency.DAILY -> duration
                    HabitFrequency.SPECIFIC_WEEKDAYS -> duration * Integer.bitCount(item.selectedWeekdaysMask) / 7
                    HabitFrequency.TIMES_PER_WEEK -> return null
                }
            }
            return total
        }

    /** Total duration of items that have an explicit estimate (never invents fake minutes). */
    val knownDailyMinutes: Int
        get() = habits.sumOf { item ->
            val duration = item.estimatedDurationMinutes ?: return@sumOf 0
            when (item.frequency) {
                HabitFrequency.DAILY -> duration
                HabitFrequency.SPECIFIC_WEEKDAYS -> duration * Integer.bitCount(item.selectedWeekdaysMask) / 7
                HabitFrequency.TIMES_PER_WEEK -> 0
            }
        }

    val hasPartialTimeEstimate: Boolean
        get() = estimatedDailyMinutes == null && knownDailyMinutes > 0
}

/**
 * Convenience accessor exposing the four built-in offline preset habit plans directly
 * from `data/model/HabitPlan.kt` while keeping `HabitPlanCatalog` as the single source of truth.
 */
object PresetHabitPlans {
    const val CORE_26 = "core_26"
    const val SPIRITUAL_FOCUS = "spiritual_focus"
    const val FITNESS_RECOVERY = "fitness_recovery"
    const val STARTER_LIGHT = "starter_light"

    val all: List<PresetHabitPlan>
        get() = com.example.data.repository.HabitPlanCatalog.builtInPlans()
}
