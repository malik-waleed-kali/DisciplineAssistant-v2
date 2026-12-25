package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM task_definitions ORDER BY section, sortOrder, id")
    fun observeAllDefinitions(): Flow<List<TaskDefinitionEntity>>

    @Query("SELECT * FROM task_definitions ORDER BY section, sortOrder, id")
    suspend fun getAllDefinitionsOnce(): List<TaskDefinitionEntity>

    @Query("SELECT * FROM task_definitions WHERE isActive = 1 ORDER BY section, sortOrder, id")
    suspend fun getActiveDefinitionsOnce(): List<TaskDefinitionEntity>

    @Query("SELECT * FROM task_definitions WHERE id = :id LIMIT 1")
    suspend fun getDefinitionById(id: Long): TaskDefinitionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDefinition(task: TaskDefinitionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefinitions(tasks: List<TaskDefinitionEntity>)

    @Update
    suspend fun updateDefinition(task: TaskDefinitionEntity)

    @Delete
    suspend fun deleteDefinition(task: TaskDefinitionEntity)

    @Query("DELETE FROM task_definitions WHERE id = :id")
    suspend fun deleteDefinitionById(id: Long)

    @Query("UPDATE task_occurrences SET taskId = :newTaskId WHERE taskId = :oldTaskId")
    suspend fun reassignOccurrences(oldTaskId: Long, newTaskId: Long)

    @Query("UPDATE task_occurrences SET isDisabledForDate = 1 WHERE taskId IN (:taskIds) AND scheduledDate >= :fromDate AND status = 'PENDING'")
    suspend fun disablePendingOccurrences(taskIds: List<Long>, fromDate: String)

    @Query("UPDATE task_occurrences SET isDisabledForDate = 0 WHERE taskId IN (:taskIds) AND scheduledDate >= :fromDate AND status = 'PENDING'")
    suspend fun enablePendingOccurrences(taskIds: List<Long>, fromDate: String)

    @Query("UPDATE focus_sessions SET taskId = :newTaskId WHERE taskId = :oldTaskId")
    suspend fun reassignFocusSessions(oldTaskId: Long, newTaskId: Long)

    @Query("DELETE FROM task_definitions")
    suspend fun deleteAllDefinitions()

    @Query("DELETE FROM task_occurrences")
    suspend fun deleteAllOccurrences()

    @Query("SELECT COUNT(*) FROM task_definitions")
    suspend fun countDefinitions(): Int

    @Query("SELECT * FROM task_occurrences WHERE scheduledDate = :date AND isDisabledForDate = 0 ORDER BY sortOrderSnapshot, occurrenceId")
    fun observeOccurrencesForDate(date: String): Flow<List<TaskOccurrenceEntity>>

    @Query("SELECT * FROM task_occurrences WHERE scheduledDate = :date ORDER BY sortOrderSnapshot, occurrenceId")
    suspend fun getAllOccurrencesForDateOnce(date: String): List<TaskOccurrenceEntity>

    @Query("SELECT * FROM task_occurrences WHERE scheduledDate BETWEEN :startDate AND :endDate AND isDisabledForDate = 0 ORDER BY scheduledDate, sortOrderSnapshot")
    fun observeOccurrencesBetween(startDate: String, endDate: String): Flow<List<TaskOccurrenceEntity>>

    @Query("SELECT * FROM task_occurrences WHERE scheduledDate BETWEEN :startDate AND :endDate AND isDisabledForDate = 0")
    suspend fun getOccurrencesBetweenOnce(startDate: String, endDate: String): List<TaskOccurrenceEntity>

    @Query("SELECT * FROM task_occurrences WHERE taskId = :taskId AND scheduledDate = :date LIMIT 1")
    suspend fun getOccurrenceByTaskAndDate(taskId: Long, date: String): TaskOccurrenceEntity?

    @Query("SELECT * FROM task_occurrences WHERE taskId = :taskId AND scheduledDate > :afterDate AND status = 'PENDING'")
    suspend fun getFuturePendingOccurrences(taskId: Long, afterDate: String): List<TaskOccurrenceEntity>

    @Query("SELECT * FROM task_occurrences WHERE occurrenceId = :id LIMIT 1")
    suspend fun getOccurrenceById(id: Long): TaskOccurrenceEntity?

    @Query("SELECT * FROM task_occurrences WHERE linkedPrayerTypeSnapshot = :prayerType AND scheduledDate = :date LIMIT 1")
    suspend fun getPrayerOccurrence(prayerType: String, date: String): TaskOccurrenceEntity?

    @Query("SELECT * FROM task_occurrences WHERE isGymTaskSnapshot = 1 AND scheduledDate = :date LIMIT 1")
    suspend fun getGymOccurrence(date: String): TaskOccurrenceEntity?

    @Query("SELECT * FROM task_occurrences ORDER BY scheduledDate, sortOrderSnapshot")
    suspend fun getAllOccurrencesOnce(): List<TaskOccurrenceEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOccurrenceIgnore(occurrence: TaskOccurrenceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOccurrenceReplace(occurrence: TaskOccurrenceEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOccurrencesIgnore(occurrences: List<TaskOccurrenceEntity>)

    @Update
    suspend fun updateOccurrence(occurrence: TaskOccurrenceEntity)

    @Query("DELETE FROM task_occurrences WHERE occurrenceId = :id")
    suspend fun deleteOccurrenceById(id: Long)

    @Query("DELETE FROM task_occurrences WHERE taskId = :taskId AND scheduledDate >= :fromDate AND status = 'PENDING'")
    suspend fun deletePendingFutureOccurrences(taskId: Long, fromDate: String)

    @Query("SELECT * FROM task_occurrences WHERE scheduledDate < :today AND status = 'PENDING' AND isDisabledForDate = 0")
    suspend fun getUnresolvedPastOccurrences(today: String): List<TaskOccurrenceEntity>
}

@Dao
interface PrayerDao {
    @Query("SELECT * FROM prayer_records WHERE scheduledDate = :date")
    fun observePrayersForDate(date: String): Flow<List<PrayerRecordEntity>>

    @Query("SELECT * FROM prayer_records WHERE scheduledDate = :date")
    suspend fun getPrayersForDateOnce(date: String): List<PrayerRecordEntity>

    @Query("SELECT * FROM prayer_records WHERE scheduledDate BETWEEN :startDate AND :endDate")
    fun observePrayersBetween(startDate: String, endDate: String): Flow<List<PrayerRecordEntity>>

    @Query("SELECT * FROM prayer_records WHERE scheduledDate BETWEEN :startDate AND :endDate")
    suspend fun getPrayersBetweenOnce(startDate: String, endDate: String): List<PrayerRecordEntity>

    @Query("SELECT * FROM prayer_records WHERE prayerType = :type AND scheduledDate = :date LIMIT 1")
    suspend fun getPrayerRecord(type: String, date: String): PrayerRecordEntity?

    @Query("SELECT * FROM prayer_records ORDER BY scheduledDate")
    suspend fun getAllPrayersOnce(): List<PrayerRecordEntity>

    @Query("DELETE FROM prayer_records")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(record: PrayerRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReplace(record: PrayerRecordEntity): Long

    @Update
    suspend fun update(record: PrayerRecordEntity)
}

@Dao
interface ReviewDao {
    @Query("SELECT * FROM daily_reviews WHERE date = :date LIMIT 1")
    fun observeReview(date: String): Flow<DailyReviewEntity?>

    @Query("SELECT * FROM daily_reviews WHERE date = :date LIMIT 1")
    suspend fun getReviewOnce(date: String): DailyReviewEntity?

    @Query("SELECT * FROM daily_reviews ORDER BY date DESC")
    fun observeAllReviews(): Flow<List<DailyReviewEntity>>

    @Query("SELECT * FROM daily_reviews ORDER BY date DESC")
    suspend fun getAllReviewsOnce(): List<DailyReviewEntity>

    @Query("DELETE FROM daily_reviews")
    suspend fun deleteAllReviews()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(review: DailyReviewEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReviewIfAbsent(review: DailyReviewEntity)

    @Query("SELECT * FROM daily_mode_overrides WHERE date = :date LIMIT 1")
    fun observeModeForDate(date: String): Flow<DailyModeOverrideEntity?>

    @Query("SELECT * FROM daily_mode_overrides WHERE date = :date LIMIT 1")
    suspend fun getModeForDateOnce(date: String): DailyModeOverrideEntity?

    @Query("SELECT * FROM daily_mode_overrides ORDER BY date")
    suspend fun getAllModesOnce(): List<DailyModeOverrideEntity>

    @Query("DELETE FROM daily_mode_overrides")
    suspend fun deleteAllModes()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMode(override: DailyModeOverrideEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertModeIfAbsent(override: DailyModeOverrideEntity)
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workout_day_plans ORDER BY cycleDay")
    fun observeAllDayPlans(): Flow<List<WorkoutDayPlanEntity>>

    @Query("SELECT * FROM workout_day_plans ORDER BY cycleDay")
    suspend fun getAllDayPlansOnce(): List<WorkoutDayPlanEntity>

    @Query("SELECT * FROM workout_day_plans WHERE cycleDay = :cycleDay LIMIT 1")
    suspend fun getDayPlan(cycleDay: Int): WorkoutDayPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDayPlan(plan: WorkoutDayPlanEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDayPlanIfAbsent(plan: WorkoutDayPlanEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDayPlansIgnore(plans: List<WorkoutDayPlanEntity>)

    @Query("DELETE FROM workout_day_plans")
    suspend fun deleteAllDayPlans()

    @Query("SELECT * FROM exercise_definitions WHERE cycleDay = :cycleDay ORDER BY sortOrder, id")
    fun observeExercisesForDay(cycleDay: Int): Flow<List<ExerciseDefinitionEntity>>

    @Query("SELECT * FROM exercise_definitions ORDER BY cycleDay, sortOrder, id")
    fun observeAllExercises(): Flow<List<ExerciseDefinitionEntity>>

    @Query("SELECT * FROM exercise_definitions ORDER BY cycleDay, sortOrder, id")
    suspend fun getAllExercisesOnce(): List<ExerciseDefinitionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercise(exercise: ExerciseDefinitionEntity): Long

    @Update
    suspend fun updateExercise(exercise: ExerciseDefinitionEntity)

    @Delete
    suspend fun deleteExercise(exercise: ExerciseDefinitionEntity)

    @Query("DELETE FROM exercise_definitions WHERE cycleDay = :cycleDay")
    suspend fun deleteExercisesForDay(cycleDay: Int)

    @Query("DELETE FROM exercise_definitions")
    suspend fun deleteAllExercises()

    @Query("SELECT * FROM workout_sessions ORDER BY startTimestamp DESC")
    fun observeAllSessions(): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sessions ORDER BY startTimestamp DESC")
    suspend fun getAllSessionsOnce(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_sessions WHERE scheduledDate BETWEEN :startDate AND :endDate")
    fun observeSessionsBetween(startDate: String, endDate: String): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sessions WHERE scheduledDate = :date AND isCompleted = 1 LIMIT 1")
    suspend fun getCompletedSessionForDate(date: String): WorkoutSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Update
    suspend fun updateSession(session: WorkoutSessionEntity)

    @Query("DELETE FROM workout_sessions")
    suspend fun deleteAllSessions()

    @Query("SELECT * FROM workout_set_logs WHERE sessionId = :sessionId ORDER BY exerciseId, setNumber")
    fun observeSetsForSession(sessionId: Long): Flow<List<WorkoutSetLogEntity>>

    @Query("SELECT * FROM workout_set_logs WHERE sessionId = :sessionId ORDER BY exerciseId, setNumber")
    suspend fun getSetsForSessionOnce(sessionId: Long): List<WorkoutSetLogEntity>

    @Query("SELECT * FROM workout_set_logs ORDER BY loggedAt DESC")
    fun observeAllSetLogs(): Flow<List<WorkoutSetLogEntity>>

    @Query("SELECT * FROM workout_set_logs ORDER BY loggedAt DESC")
    suspend fun getAllSetLogsOnce(): List<WorkoutSetLogEntity>

    @Query("SELECT * FROM workout_set_logs WHERE exerciseId = :exerciseId AND isCompleted = 1 ORDER BY loggedAt DESC LIMIT 20")
    suspend fun getRecentSetsForExercise(exerciseId: Long): List<WorkoutSetLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetLog(log: WorkoutSetLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetLogs(logs: List<WorkoutSetLogEntity>)

    @Update
    suspend fun updateSetLog(log: WorkoutSetLogEntity)

    @Query("DELETE FROM workout_set_logs")
    suspend fun deleteAllSetLogs()
}

@Dao
interface NutritionDao {
    @Query("SELECT * FROM water_logs WHERE scheduledDate = :date ORDER BY loggedAt DESC")
    fun observeWaterForDate(date: String): Flow<List<WaterLogEntity>>

    @Query("SELECT * FROM water_logs WHERE scheduledDate BETWEEN :startDate AND :endDate ORDER BY scheduledDate")
    fun observeWaterBetween(startDate: String, endDate: String): Flow<List<WaterLogEntity>>

    @Query("SELECT * FROM water_logs WHERE scheduledDate = :date")
    suspend fun getWaterForDateOnce(date: String): List<WaterLogEntity>

    @Query("SELECT * FROM water_logs WHERE sourceHabitId = :habitId AND scheduledDate = :date LIMIT 1")
    suspend fun getWaterLogForHabit(habitId: Long, date: String): WaterLogEntity?

    @Query("SELECT * FROM water_logs ORDER BY loggedAt DESC")
    suspend fun getAllWaterOnce(): List<WaterLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWater(log: WaterLogEntity)

    @Delete
    suspend fun deleteWater(log: WaterLogEntity)

    @Query("DELETE FROM water_logs")
    suspend fun deleteAllWater()

    @Query("SELECT * FROM protein_logs WHERE scheduledDate = :date ORDER BY loggedAt DESC")
    fun observeProteinForDate(date: String): Flow<List<ProteinLogEntity>>

    @Query("SELECT * FROM protein_logs ORDER BY loggedAt DESC LIMIT 100")
    fun observeRecentProtein(): Flow<List<ProteinLogEntity>>

    @Query("SELECT * FROM protein_logs ORDER BY loggedAt DESC")
    suspend fun getAllProteinOnce(): List<ProteinLogEntity>

    @Query("SELECT * FROM protein_logs WHERE sourceHabitId = :habitId AND scheduledDate = :date LIMIT 1")
    suspend fun getProteinLogForHabit(habitId: Long, date: String): ProteinLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProtein(log: ProteinLogEntity)

    @Delete
    suspend fun deleteProtein(log: ProteinLogEntity)

    @Query("DELETE FROM protein_logs")
    suspend fun deleteAllProtein()

    @Query("SELECT * FROM body_weight_logs ORDER BY scheduledDate ASC, loggedAt ASC")
    fun observeAllWeights(): Flow<List<BodyWeightLogEntity>>

    @Query("SELECT * FROM body_weight_logs ORDER BY scheduledDate ASC, loggedAt ASC")
    suspend fun getAllWeightsOnce(): List<BodyWeightLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeight(log: BodyWeightLogEntity)

    @Delete
    suspend fun deleteWeight(log: BodyWeightLogEntity)

    @Query("DELETE FROM body_weight_logs")
    suspend fun deleteAllWeights()
}

@Dao
interface HabitAndFocusDao {
    @Query("SELECT * FROM habit_definitions WHERE isActive = 1 ORDER BY sortOrder, id")
    fun observeActiveHabits(): Flow<List<HabitDefinitionEntity>>

    @Query("SELECT * FROM habit_definitions ORDER BY sortOrder, id")
    fun observeAllHabits(): Flow<List<HabitDefinitionEntity>>

    @Query("SELECT * FROM habit_definitions ORDER BY sortOrder, id")
    suspend fun getAllHabitsOnce(): List<HabitDefinitionEntity>

    @Query("SELECT * FROM habit_definitions WHERE id = :id LIMIT 1")
    suspend fun getHabitById(id: Long): HabitDefinitionEntity?

    @Query("SELECT * FROM habit_definitions WHERE sourcePresetItemId = :itemId LIMIT 1")
    suspend fun getHabitByPresetItemId(itemId: String): HabitDefinitionEntity?

    @Query("SELECT * FROM habit_definitions WHERE linkedTaskDefinitionId = :taskId LIMIT 1")
    suspend fun getHabitByLinkedTaskId(taskId: Long): HabitDefinitionEntity?

    @Query("SELECT COUNT(*) FROM habit_definitions")
    suspend fun countHabits(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: HabitDefinitionEntity): Long

    @Update
    suspend fun updateHabit(habit: HabitDefinitionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertHabitsIgnore(habits: List<HabitDefinitionEntity>)

    @Delete
    suspend fun deleteHabit(habit: HabitDefinitionEntity)

    @Query("DELETE FROM habit_definitions")
    suspend fun deleteAllHabits()

    @Query("SELECT * FROM habit_logs WHERE scheduledDate BETWEEN :startDate AND :endDate")
    fun observeHabitLogsBetween(startDate: String, endDate: String): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs ORDER BY scheduledDate")
    fun observeAllHabitLogs(): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs ORDER BY scheduledDate")
    suspend fun getAllHabitLogsOnce(): List<HabitLogEntity>

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId AND scheduledDate = :date LIMIT 1")
    suspend fun getHabitLog(habitId: Long, date: String): HabitLogEntity?

    @Query("SELECT COUNT(*) FROM habit_logs WHERE habitId = :habitId AND scheduledDate BETWEEN :startDate AND :endDate AND status = 'COMPLETED'")
    suspend fun countCompletedHabitLogs(habitId: Long, startDate: String, endDate: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabitLog(log: HabitLogEntity)

    @Query("SELECT * FROM habit_progress WHERE habitId = :habitId AND scheduledDate = :date LIMIT 1")
    suspend fun getHabitProgress(habitId: Long, date: String): HabitProgressEntity?

    @Query("SELECT * FROM habit_progress WHERE scheduledDate BETWEEN :startDate AND :endDate")
    fun observeHabitProgressBetween(startDate: String, endDate: String): Flow<List<HabitProgressEntity>>

    @Query("SELECT * FROM habit_progress ORDER BY scheduledDate DESC")
    fun observeAllHabitProgress(): Flow<List<HabitProgressEntity>>

    @Query("SELECT * FROM habit_progress ORDER BY scheduledDate")
    suspend fun getAllHabitProgressOnce(): List<HabitProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabitProgress(progress: HabitProgressEntity)

    @Query("DELETE FROM habit_progress")
    suspend fun deleteAllHabitProgress()

    @Query("DELETE FROM habit_logs")
    suspend fun deleteAllHabitLogs()

    @Query("SELECT * FROM focus_sessions ORDER BY completedAt DESC")
    fun observeAllFocusSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE scheduledDate = :date ORDER BY completedAt DESC")
    fun observeFocusSessionsForDate(date: String): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE scheduledDate BETWEEN :startDate AND :endDate")
    suspend fun getFocusSessionsBetweenOnce(startDate: String, endDate: String): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions ORDER BY completedAt DESC")
    suspend fun getAllFocusSessionsOnce(): List<FocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFocusSession(session: FocusSessionEntity): Long

    @Query("DELETE FROM focus_sessions")
    suspend fun deleteAllFocusSessions()

    @Query("SELECT * FROM weekly_reports ORDER BY weekStartDate DESC")
    fun observeAllWeeklyReports(): Flow<List<WeeklyReportEntity>>

    @Query("SELECT * FROM weekly_reports ORDER BY weekStartDate DESC")
    suspend fun getAllWeeklyReportsOnce(): List<WeeklyReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeeklyReport(report: WeeklyReportEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWeeklyReportIfAbsent(report: WeeklyReportEntity)

    @Query("DELETE FROM weekly_reports")
    suspend fun deleteAllWeeklyReports()
}
