package com.example.data.ai

import com.example.data.local.TaskDefinitionEntity
import com.example.data.local.UserRoutineData
import com.example.data.model.PrayerType
import com.squareup.moshi.JsonClass
import java.util.Locale

enum class RoutineSection(val displayName: String, val sortOrder: Int) {
    EARLY_MORNING("Early Morning", 0),
    AFTER_SCHOOL("After School", 1),
    EVENING("Evening", 2),
    NIGHT("Night", 3)
}

enum class DraftSource(val badgeLabel: String) {
    AI_REMOTE("AI Draft"),
    OFFLINE_FALLBACK("Offline Draft"),
    DEFAULT_26("Default Routine (26)"),
    STARTER_LIGHT("Starter Light")
}

@JsonClass(generateAdapter = true)
data class DraftTask(
    val id: String,
    val title: String,
    val description: String = "",
    val category: String = "ROUTINE",
    val section: RoutineSection = RoutineSection.EARLY_MORNING,
    val startTime: String? = null, // Strict HH:mm (00:00..23:59) or null for flexible
    val durationMinutes: Int = 15,
    val priority: String = "MEDIUM",
    val iconName: String = "check_circle",
    val isMandatory: Boolean = false,
    val linkedPrayerType: String? = null,
    val isGymTask: Boolean = false,
    val repeatType: String = "DAILY",
    val reminderLeadMinutes: Int = 10,
    val enabled: Boolean = true
)

@JsonClass(generateAdapter = true)
data class RoutineDraft(
    val planName: String,
    val summary: String = "",
    val source: DraftSource = DraftSource.OFFLINE_FALLBACK,
    val fallbackReason: String? = null,
    val tasks: List<DraftTask> = emptyList()
) {
    val enabledTasks: List<DraftTask> get() = tasks.filter { it.enabled }
    val enabledCount: Int get() = tasks.count { it.enabled }
}

data class TimeConflict(
    val firstTaskId: String,
    val firstTitle: String,
    val secondTaskId: String,
    val secondTitle: String,
    val timeRangeLabel: String
) {
    val message: String
        get() = "\"$firstTitle\" overlaps with \"$secondTitle\" ($timeRangeLabel)."
}

data class RoutineDraftValidationResult(
    val isValid: Boolean,
    val errors: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val conflicts: List<TimeConflict> = emptyList()
)

object RoutineTimeUtils {
    private val STRICT_HH_MM = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$")

    fun isValidTime(hhmm: String?): Boolean {
        if (hhmm == null) return true
        return STRICT_HH_MM.matches(hhmm.trim())
    }

    fun parseToMinutes(hhmm: String?): Int? {
        if (hhmm.isNullOrBlank()) return null
        val trimmed = hhmm.trim()
        val match = STRICT_HH_MM.matchEntire(trimmed) ?: return null
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toInt()
        return hour * 60 + minute
    }

    fun formatMinutes(minutes: Int?): String? {
        if (minutes == null) return null
        val norm = ((minutes % 1440) + 1440) % 1440
        return "%02d:%02d".format(Locale.US, norm / 60, norm % 60)
    }
}

object RoutineDraftValidator {
    private val VALID_PRIORITIES = setOf("HIGH", "MEDIUM", "LOW")
    private val VALID_CATEGORIES = setOf(
        "SPIRITUAL", "HEALTH", "FITNESS", "NUTRITION", "SCHOOL", "SLEEP", "MINDFULNESS", "ROUTINE"
    )
    private val VALID_REPEAT_TYPES = setOf("DAILY", "WEEKDAYS", "SPECIFIC_DATE", "CUSTOM_DAYS")

    private val PRAYER_CANONICAL_KEYWORDS: Map<PrayerType, List<String>> = mapOf(
        PrayerType.TAHAJJUD to listOf("tahajjud"),
        PrayerType.FAJR to listOf("fajr", "fajir"),
        PrayerType.ZUHR to listOf("zuhr", "dhuhr", "zohr"),
        PrayerType.ASR to listOf("asr"),
        PrayerType.MAGHRIB to listOf("maghrib", "magrib"),
        PrayerType.ISHA to listOf("isha")
    )

    private val FARD_PRAYERS = PrayerType.entries.filter { it.isFard }

    fun validate(
        draft: RoutineDraft,
        requireAllFardPrayers: Boolean = false,
        requiredPrayerTypes: Set<PrayerType> = if (requireAllFardPrayers) FARD_PRAYERS.toSet() else emptySet()
    ): RoutineDraftValidationResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val activeTasks = draft.enabledTasks

        if (draft.planName.isBlank()) {
            errors.add("Plan name cannot be empty.")
        }
        if (activeTasks.isEmpty()) {
            errors.add("Select at least one task to apply.")
            return RoutineDraftValidationResult(isValid = false, errors = errors)
        }

        val seenTitles = mutableMapOf<String, String>()
        val seenIds = mutableSetOf<String>()
        val presentPrayers = mutableSetOf<PrayerType>()

        activeTasks.forEachIndexed { index, task ->
            val label = task.title.trim().ifBlank { "Task #${index + 1}" }
            if (task.id.isBlank() || !seenIds.add(task.id)) {
                errors.add("Duplicate or blank task ID for \"$label\".")
            }
            if (task.title.isBlank()) {
                errors.add("Task #${index + 1} has an empty title.")
            } else {
                val key = task.title.trim().lowercase(Locale.ROOT)
                val first = seenTitles.putIfAbsent(key, task.title.trim())
                if (first != null) {
                    errors.add("Duplicate task title: \"${task.title.trim()}\".")
                }
            }

            if (task.startTime != null && !RoutineTimeUtils.isValidTime(task.startTime)) {
                errors.add("Invalid time format for \"$label\": \"${task.startTime}\" (expected HH:mm).")
            }
            if (task.durationMinutes < 0 || task.durationMinutes > 720) {
                errors.add("Invalid duration for \"$label\": ${task.durationMinutes} min (must be 0–720).")
            }
            if (task.reminderLeadMinutes < 0 || task.reminderLeadMinutes > 180) {
                errors.add("Invalid reminder lead time for \"$label\": ${task.reminderLeadMinutes} min.")
            }
            if (task.priority.uppercase(Locale.ROOT) !in VALID_PRIORITIES) {
                warnings.add("\"$label\" uses unrecognized priority \"${task.priority}\"; defaulting to MEDIUM.")
            }
            if (task.category.uppercase(Locale.ROOT) !in VALID_CATEGORIES) {
                warnings.add("\"$label\" uses unrecognized category \"${task.category}\"; defaulting to ROUTINE.")
            }
            if (task.repeatType.uppercase(Locale.ROOT) !in VALID_REPEAT_TYPES) {
                warnings.add("\"$label\" uses unrecognized repeat type \"${task.repeatType}\"; defaulting to DAILY.")
            }

            // Preserve prayer names when linkedPrayerType is present
            task.linkedPrayerType?.let { linkedRaw ->
                val prayer = runCatching { PrayerType.valueOf(linkedRaw.uppercase(Locale.ROOT)) }.getOrNull()
                if (prayer == null) {
                    errors.add("Unknown prayer link \"$linkedRaw\" on \"$label\".")
                } else {
                    presentPrayers.add(prayer)
                    val keywords = PRAYER_CANONICAL_KEYWORDS[prayer].orEmpty()
                    val titleLower = task.title.lowercase(Locale.ROOT)
                    if (keywords.isNotEmpty() && keywords.none { titleLower.contains(it) }) {
                        errors.add("Prayer task \"${task.title.trim()}\" must preserve the prayer name \"${prayer.displayName}\".")
                    }
                }
            }
        }

        // Also detect missing required prayers (e.g., all 5 fard prayers)
        val missingPrayers = requiredPrayerTypes.filter { it !in presentPrayers }
        if (missingPrayers.isNotEmpty()) {
            errors.add("Missing required prayer(s): ${missingPrayers.joinToString { it.displayName }}.")
        }

        val conflicts = detectTimeConflicts(activeTasks)
        if (conflicts.isNotEmpty()) {
            warnings.add("${conflicts.size} schedule overlap${if (conflicts.size == 1) "" else "s"} detected.")
        }

        return RoutineDraftValidationResult(
            isValid = errors.isEmpty(),
            errors = errors,
            warnings = warnings,
            conflicts = conflicts
        )
    }

    /** Detects overlapping scheduled windows between enabled tasks. */
    fun detectTimeConflicts(tasks: List<DraftTask>): List<TimeConflict> {
        data class Window(val task: DraftTask, val start: Int, val end: Int)

        val windows = tasks.filter { it.enabled }.mapNotNull { task ->
            val start = RoutineTimeUtils.parseToMinutes(task.startTime) ?: return@mapNotNull null
            val duration = task.durationMinutes.coerceAtLeast(1)
            Window(task = task, start = start, end = start + duration)
        }.sortedWith(compareBy<Window> { it.start }.thenBy { it.end })

        val conflicts = mutableListOf<TimeConflict>()
        for (i in windows.indices) {
            val a = windows[i]
            for (j in i + 1 until windows.size) {
                val b = windows[j]
                if (b.start >= a.end) break
                val overlapStart = maxOf(a.start, b.start)
                val overlapEnd = minOf(a.end, b.end)
                val startStr = RoutineTimeUtils.formatMinutes(overlapStart) ?: ""
                val endStr = RoutineTimeUtils.formatMinutes(overlapEnd) ?: ""
                conflicts.add(
                    TimeConflict(
                        firstTaskId = a.task.id,
                        firstTitle = a.task.title.trim(),
                        secondTaskId = b.task.id,
                        secondTitle = b.task.title.trim(),
                        timeRangeLabel = "$startStr–$endStr"
                    )
                )
            }
        }
        return conflicts
    }

    fun sanitizeCategory(category: String): String {
        val up = category.trim().uppercase(Locale.ROOT)
        return if (up in VALID_CATEGORIES) up else "ROUTINE"
    }

    fun sanitizePriority(priority: String): String {
        val up = priority.trim().uppercase(Locale.ROOT)
        return if (up in VALID_PRIORITIES) up else "MEDIUM"
    }

    fun sanitizeRepeatType(repeatType: String): String {
        val up = repeatType.trim().uppercase(Locale.ROOT)
        return if (up in VALID_REPEAT_TYPES) up else "DAILY"
    }
}

object BuiltInRoutineDrafts {
    /** Builds the default 26-task, 4-section RoutineDraft directly from UserRoutineData (IDs 1..26). */
    fun default26(): RoutineDraft {
        val tasks = UserRoutineData.tasks()
            .filter { it.id in 1L..26L }
            .sortedBy { it.sortOrder }
            .map { it.toDraftTask() }
        return RoutineDraft(
            planName = "The Discipline Core (26 Tasks)",
            summary = "Your complete 4-section routine from Wake Up (4:00 AM) to Sleep (9:15 PM), synced with Prayers and Gym.",
            source = DraftSource.DEFAULT_26,
            tasks = tasks
        )
    }

    /** Minimal calm starter routine (5 essentials) for users who prefer starting light. */
    fun starterLight(): RoutineDraft = RoutineDraft(
        planName = "Starter Light (5 Essentials)",
        summary = "A manageable foundation with Wake Up, Fajr Prayer, Hydration, 15m Focused Work, and Sleep.",
        source = DraftSource.STARTER_LIGHT,
        tasks = listOf(
            DraftTask(
                id = "light_wake",
                title = "Wake Up",
                description = "Start the day intentionally and hydrate",
                category = "ROUTINE",
                section = RoutineSection.EARLY_MORNING,
                startTime = "05:00",
                durationMinutes = 15,
                priority = "HIGH",
                iconName = "alarm",
                isMandatory = true
            ),
            DraftTask(
                id = "light_fajr",
                title = "Fajr Prayer",
                description = "Perform Fajr prayer on time",
                category = "SPIRITUAL",
                section = RoutineSection.EARLY_MORNING,
                startTime = "05:20",
                durationMinutes = 25,
                priority = "HIGH",
                iconName = "mosque",
                isMandatory = true,
                linkedPrayerType = PrayerType.FAJR.name
            ),
            DraftTask(
                id = "light_hydrate",
                title = "Hydration Check-In",
                description = "Drink steady water throughout the day",
                category = "HEALTH",
                section = RoutineSection.AFTER_SCHOOL,
                startTime = "13:00",
                durationMinutes = 10,
                priority = "MEDIUM",
                iconName = "water_drop"
            ),
            DraftTask(
                id = "light_focus",
                title = "15m Focused Work",
                description = "Spend 15 distraction-free minutes on your top priority",
                category = "SCHOOL",
                section = RoutineSection.EVENING,
                startTime = "17:30",
                durationMinutes = 15,
                priority = "HIGH",
                iconName = "self_improvement",
                isMandatory = true
            ),
            DraftTask(
                id = "light_sleep",
                title = "Sleep",
                description = "Wind down and sleep on time for steady recovery",
                category = "SLEEP",
                section = RoutineSection.NIGHT,
                startTime = "22:00",
                durationMinutes = 30,
                priority = "HIGH",
                iconName = "bedtime",
                isMandatory = true
            )
        )
    )

    private fun TaskDefinitionEntity.toDraftTask(): DraftTask = DraftTask(
        id = "default_$id",
        title = title,
        description = description,
        category = category,
        section = RoutineSection.entries.firstOrNull { it.name == section } ?: RoutineSection.EARLY_MORNING,
        startTime = RoutineTimeUtils.formatMinutes(startTimeMinutes),
        durationMinutes = durationMinutes,
        priority = priority,
        iconName = iconName,
        isMandatory = isMandatory,
        linkedPrayerType = linkedPrayerType,
        isGymTask = isGymTask,
        repeatType = repeatType,
        reminderLeadMinutes = reminderLeadMinutes,
        enabled = true
    )
}
