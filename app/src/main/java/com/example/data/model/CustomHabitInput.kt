package com.example.data.model

data class CustomHabitInput(
    val id: Long? = null,
    val name: String,
    val note: String = "",
    val category: HabitCategory,
    val iconName: String,
    val timeBlock: HabitTimeBlock,
    val frequency: HabitFrequency,
    val selectedWeekdays: Set<Int> = emptySet(),
    val weeklyTarget: Int = 0,
    val trackingType: HabitTrackingType,
    val targetValue: Double? = null,
    val targetUnit: String = "",
    val startTimeMinutes: Int? = null,
    val reminderEnabled: Boolean = false,
    val reminderTimeMinutes: Int? = null,
    val isMandatory: Boolean = false,
    val showInToday: Boolean = false
) {
    fun validationError(): String? {
        if (name.isBlank()) return "Enter a habit name."
        if (name.trim().length > 80) return "Habit names must be 80 characters or fewer."
        if (iconName.isBlank()) return "Choose an icon."
        if (frequency == HabitFrequency.SPECIFIC_WEEKDAYS &&
            (selectedWeekdays.isEmpty() || selectedWeekdays.any { it !in 0..6 })
        ) return "Choose at least one weekday."
        if (frequency == HabitFrequency.TIMES_PER_WEEK && weeklyTarget !in 1..7) {
            return "Choose a weekly target from 1 to 7."
        }
        if (trackingType == HabitTrackingType.NUMERIC_TARGET &&
            (targetValue == null || !targetValue.isFinite() || targetValue <= 0.0 || targetUnit.isBlank())
        ) return "Enter a positive target and its unit."
        if (startTimeMinutes != null && startTimeMinutes !in 0..1439) {
            return "Choose a valid start time."
        }
        if (reminderEnabled && reminderTimeMinutes == null) {
            return "Choose a reminder time or turn reminders off."
        }
        if (reminderTimeMinutes != null && reminderTimeMinutes !in 0..1439) {
            return "Choose a valid reminder time."
        }
        return null
    }

    fun weekdayMask(): Int = when (frequency) {
        HabitFrequency.DAILY, HabitFrequency.TIMES_PER_WEEK -> 0b1111111
        HabitFrequency.SPECIFIC_WEEKDAYS ->
            selectedWeekdays.fold(0) { mask, day -> mask or (1 shl day) }
    }
}
