package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        TaskDefinitionEntity::class,
        TaskOccurrenceEntity::class,
        PrayerRecordEntity::class,
        DailyReviewEntity::class,
        DailyModeOverrideEntity::class,
        WorkoutDayPlanEntity::class,
        ExerciseDefinitionEntity::class,
        WorkoutSessionEntity::class,
        WorkoutSetLogEntity::class,
        WaterLogEntity::class,
        ProteinLogEntity::class,
        BodyWeightLogEntity::class,
        HabitDefinitionEntity::class,
        HabitProgressEntity::class,
        HabitLogEntity::class,
        FocusSessionEntity::class,
        WeeklyReportEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun prayerDao(): PrayerDao
    abstract fun reviewDao(): ReviewDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun nutritionDao(): NutritionDao
    abstract fun habitAndFocusDao(): HabitAndFocusDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        // Ready for future schema upgrades without losing historical records
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN category TEXT NOT NULL DEFAULT 'CUSTOM'")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN note TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN timeBlock TEXT NOT NULL DEFAULT 'ANYTIME'")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN frequencyType TEXT NOT NULL DEFAULT 'DAILY'")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN weeklyTarget INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN trackingType TEXT NOT NULL DEFAULT 'CHECK_OFF'")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN targetValue REAL")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN targetUnit TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN startTimeMinutes INTEGER")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN reminderTimeMinutes INTEGER")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN isMandatory INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN showInToday INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN validFromDate TEXT NOT NULL DEFAULT '2020-01-01'")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN validUntilDate TEXT")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN linkedTaskDefinitionId INTEGER")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN sourcePresetId TEXT")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN sourcePresetItemId TEXT")
                db.execSQL("ALTER TABLE habit_definitions ADD COLUMN archivedAt INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_habit_definitions_linkedTaskDefinitionId ON habit_definitions(linkedTaskDefinitionId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_habit_definitions_sourcePresetItemId ON habit_definitions(sourcePresetItemId)")

                db.execSQL("ALTER TABLE water_logs ADD COLUMN sourceHabitId INTEGER")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_water_logs_sourceHabitId_scheduledDate ON water_logs(sourceHabitId, scheduledDate)")
                db.execSQL("ALTER TABLE protein_logs ADD COLUMN sourceHabitId INTEGER")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_protein_logs_sourceHabitId_scheduledDate ON protein_logs(sourceHabitId, scheduledDate)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS habit_progress (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        habitId INTEGER NOT NULL,
                        scheduledDate TEXT NOT NULL,
                        actualValue REAL NOT NULL,
                        targetSnapshot REAL NOT NULL,
                        unitSnapshot TEXT NOT NULL DEFAULT '',
                        note TEXT NOT NULL DEFAULT '',
                        updatedAt INTEGER NOT NULL,
                        completedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_habit_progress_habitId_scheduledDate ON habit_progress(habitId, scheduledDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_habit_progress_scheduledDate ON habit_progress(scheduledDate)")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "personal_discipline_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                INSTANCE?.let { DatabaseSeeder.seedIfEmpty(it) }
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

object DatabaseSeeder {
    /**
     * Pre-seeds the user's exact 31 routine tasks, descriptions, schedules,
     * and 62 historical records from the provided JSON configuration.
     */
    fun defaultTasks(): List<TaskDefinitionEntity> = UserRoutineData.tasks()

    fun defaultHabits(): List<HabitDefinitionEntity> = listOf(
        HabitDefinitionEntity(name = "Quran", iconName = "menu_book", linkedMetric = "QURAN", sortOrder = 1),
        HabitDefinitionEntity(name = "Prayers", iconName = "mosque", linkedMetric = "PRAYERS", sortOrder = 2),
        HabitDefinitionEntity(name = "Gym", iconName = "fitness_center", linkedMetric = "GYM", sortOrder = 3),
        HabitDefinitionEntity(name = "Meditation", iconName = "self_improvement", linkedMetric = "MEDITATION", sortOrder = 4),
        HabitDefinitionEntity(name = "Water", iconName = "water_drop", linkedMetric = "WATER", sortOrder = 5),
        HabitDefinitionEntity(name = "Sleep", iconName = "bedtime", linkedMetric = "SLEEP", sortOrder = 6)
    )

    /**
     * Exact 7-day training split and 28 exercises from the user's WORKOUT SCHEDULE PDF.
     */
    fun defaultWorkoutPlans(): List<WorkoutDayPlanEntity> = UserWorkoutData.dayPlans()

    fun defaultExercises(): List<ExerciseDefinitionEntity> = UserWorkoutData.exercises()

    suspend fun seedIfEmpty(db: AppDatabase) {
        if (db.taskDao().countDefinitions() == 0) {
            val tasks = defaultTasks()
            db.taskDao().insertDefinitions(tasks)
            val taskMap = tasks.associateBy { it.id }
            db.taskDao().insertOccurrencesIgnore(UserRoutineData.buildOccurrences(taskMap))
            UserRoutineData.buildPrayerRecords(taskMap).forEach {
                db.prayerDao().insertIgnore(it)
            }
        }
        if (db.habitAndFocusDao().countHabits() == 0) {
            db.habitAndFocusDao().insertHabitsIgnore(defaultHabits())
        }
        if (db.workoutDao().getAllDayPlansOnce().isEmpty()) {
            db.workoutDao().insertDayPlansIgnore(defaultWorkoutPlans())
        }
        if (db.workoutDao().getAllExercisesOnce().isEmpty()) {
            defaultExercises().forEach { db.workoutDao().insertExercise(it) }
        }
    }
}
