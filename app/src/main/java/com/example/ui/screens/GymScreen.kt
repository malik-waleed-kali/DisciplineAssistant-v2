package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ExerciseDefinitionEntity
import com.example.domain.AnalyticsEngine
import com.example.domain.DateUtil
import com.example.ui.components.AdaptiveContentContainer
import com.example.ui.components.AnimatedCheckCircle
import com.example.ui.components.EmptyStateCard
import com.example.ui.screens.gym.onboarding.GymAiIntakeScreen
import com.example.ui.screens.gym.onboarding.GymOnboardingChoiceScreen
import com.example.ui.screens.gym.onboarding.WorkoutPlanReviewScreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.viewmodel.FitnessViewModel
import com.example.ui.viewmodel.GymOnboardingStep
import com.example.ui.viewmodel.GymOnboardingViewModel
import java.util.Locale

@Composable
fun GymScreen(
    fitnessViewModel: FitnessViewModel,
    gymOnboardingViewModel: GymOnboardingViewModel? = null
) {
    val haptics = LocalHapticFeedback.current
    val settings by fitnessViewModel.settings.collectAsState()

    if (!settings.gymPlanConfigured && gymOnboardingViewModel != null) {
        val onboardingState by gymOnboardingViewModel.uiState.collectAsState()
        when (onboardingState.step) {
            GymOnboardingStep.CHOICE -> GymOnboardingChoiceScreen(
                isRemoteAiConfigured = onboardingState.isRemoteAiConfigured,
                onUseDefaultSplit = gymOnboardingViewModel::useDefault7DaySplit,
                onBuildWithAi = gymOnboardingViewModel::openAiIntake
            )
            GymOnboardingStep.AI_INTAKE -> GymAiIntakeScreen(
                uiState = onboardingState,
                onBack = gymOnboardingViewModel::openChoice,
                onUpdateIntake = gymOnboardingViewModel::updateIntake,
                onGenerate = gymOnboardingViewModel::generatePlanDraft
            )
            GymOnboardingStep.REVIEW -> WorkoutPlanReviewScreen(
                uiState = onboardingState,
                currentProteinTargetGrams = settings.proteinTargetGrams,
                currentWaterTargetMl = settings.waterTargetMl,
                onBack = gymOnboardingViewModel::openChoice,
                onEditExercise = gymOnboardingViewModel::updateExercise,
                onDeleteExercise = gymOnboardingViewModel::deleteExercise,
                onMoveExercise = gymOnboardingViewModel::moveExercise,
                onAddExercise = gymOnboardingViewModel::addExercise,
                onToggleProteinSuggestion = gymOnboardingViewModel::toggleApplyProteinSuggestion,
                onToggleWaterSuggestion = gymOnboardingViewModel::toggleApplyWaterSuggestion,
                onClearError = gymOnboardingViewModel::clearError,
                onApprove = {
                    gymOnboardingViewModel.approveAndApply {
                        fitnessViewModel.selectCycleDay(1)
                    }
                }
            )
        }
        return
    }

    val dayPlans by fitnessViewModel.dayPlans.collectAsState()
    val allExercises by fitnessViewModel.allExercises.collectAsState()
    val selectedDay by fitnessViewModel.selectedCycleDay.collectAsState()
    val activeSets by fitnessViewModel.activeSets.collectAsState()
    val checkedRecovery by fitnessViewModel.checkedRecoveryItems.collectAsState()
    val restTimer by fitnessViewModel.restTimer.collectAsState()
    val overloadHints by fitnessViewModel.overloadHints.collectAsState()
    val allSessions by fitnessViewModel.allSessions.collectAsState()
    val allSetLogs by fitnessViewModel.allSetLogs.collectAsState()

    var innerTab by remember { mutableIntStateOf(0) } // 0=Workout, 1=Nutrition, 2=History
    var workoutExpanded by remember { mutableStateOf(false) }
    var showManageTools by remember { mutableStateOf(false) }
    var showAddExercise by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showEditRecovery by remember { mutableStateOf(false) }
    var showFinishDialog by remember { mutableStateOf(false) }
    var showStartScheduleDialog by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<ExerciseDefinitionEntity?>(null) }

    val todayIso = remember { DateUtil.todayIso() }
    val scheduledTodayCycleDay = remember(settings.workoutScheduleStartDate, settings.workoutScheduleStartDayOfWeek, todayIso) {
        DateUtil.computeWorkoutCycleDay(
            targetDateIso = todayIso,
            startDateIso = settings.workoutScheduleStartDate,
            startDayOfWeek = settings.workoutScheduleStartDayOfWeek
        )
    }
    val currentPlan = dayPlans.find { it.cycleDay == selectedDay }
    val dayExercises = remember(allExercises, selectedDay) {
        allExercises.filter { it.cycleDay == selectedDay }
    }

    LaunchedEffect(selectedDay, dayExercises) {
        fitnessViewModel.ensureActiveSetsForExercises(dayExercises)
        fitnessViewModel.loadOverloadHintsForDay(selectedDay)
    }

    LaunchedEffect(restTimer.completedAlert) {
        if (restTimer.completedAlert) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AdaptiveContentContainer { _, hPad ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = hPad,
                    end = hPad,
                    top = 12.dp,
                    bottom = if (restTimer.isActive) 120.dp else 32.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Clean Title
                item {
                    Text(
                        text = "Gym",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                // Clean Segmented Pill: Workout | Nutrition | History
                item {
                    val tabs = listOf("Workout", "Nutrition", "History")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        tabs.forEachIndexed { idx, label ->
                            SegmentedButton(
                                selected = innerTab == idx,
                                onClick = { innerTab = idx },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                when (innerTab) {
                    0 -> {
                        // ONE Clear Primary Action Hero Card at the top
                        if (currentPlan != null) {
                            item {
                                Surface(
                                    color = if (currentPlan.isRestDay) MaterialTheme.colorScheme.surface
                                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(22.dp),
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = if (currentPlan.isRestDay) "Recovery" else "${currentPlan.label} • ${dayExercises.size} exercises",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (currentPlan.isRestDay) MaterialTheme.colorScheme.onSurfaceVariant
                                                else MaterialTheme.colorScheme.primary,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = if (currentPlan.isRestDay) "Today is a Rest Day" else currentPlan.title,
                                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                softWrap = true
                                            )
                                            Text(
                                                text = if (currentPlan.isRestDay) {
                                                    "Rest supports growth and never counts as missed."
                                                } else {
                                                    "Tap below when you're ready to log your sets."
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        if (currentPlan.isRestDay) {
                                            Button(
                                                onClick = { showFinishDialog = true },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 50.dp)
                                            ) {
                                                Icon(Icons.Outlined.SelfImprovement, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Log Rest Day Complete", maxLines = 1)
                                            }
                                        } else {
                                            Button(
                                                onClick = { workoutExpanded = !workoutExpanded },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 50.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (workoutExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.PlayArrow,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (workoutExpanded) "Hide Workout Log" else "Start Day ${currentPlan.cycleDay} Workout",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Simple 7-Day Strip
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                dayPlans.forEach { plan ->
                                    val dayShort = DateUtil.scheduledWeekdayShortForCycleDay(
                                        cycleDay = plan.cycleDay,
                                        startDateIso = settings.workoutScheduleStartDate,
                                        startDayOfWeek = settings.workoutScheduleStartDayOfWeek
                                    )
                                    val isToday = scheduledTodayCycleDay == plan.cycleDay
                                    val label = buildString {
                                        append("D${plan.cycleDay}")
                                        if (dayShort != null) append(" $dayShort")
                                        if (isToday) append(" •")
                                    }
                                    FilterChip(
                                        selected = selectedDay == plan.cycleDay,
                                        onClick = { fitnessViewModel.selectCycleDay(plan.cycleDay) },
                                        label = { Text(label, maxLines = 1) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("gym_day_chip_${plan.cycleDay}")
                                    )
                                }
                            }
                        }

                        if (currentPlan != null) {
                            if (currentPlan.isRestDay) {
                                val itemsList = currentPlan.recoveryChecklistText
                                    .lines()
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }

                                if (itemsList.isNotEmpty()) {
                                    items(itemsList) { itemText ->
                                        val checked = itemText in checkedRecovery
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clickable { fitnessViewModel.toggleRecoveryItem(itemText) }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = { fitnessViewModel.toggleRecoveryItem(itemText) }
                                            )
                                            Text(itemText, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    }
                                }

                                item {
                                    TextButton(
                                        onClick = { showEditRecovery = true },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            if (itemsList.isEmpty()) "Add optional recovery checklist" else "Edit recovery checklist",
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else {
                                // Clean preview list when collapsed, full logging rows when expanded
                                if (!workoutExpanded) {
                                    item {
                                        if (dayExercises.isEmpty()) {
                                            EmptyStateCard(
                                                icon = Icons.Outlined.FitnessCenter,
                                                title = "No exercises added yet",
                                                subtitle = "Add exercises to build ${currentPlan.label}.",
                                                action = {
                                                    Button(onClick = { showAddExercise = true }) {
                                                        Text("Add Exercise")
                                                    }
                                                }
                                            )
                                        } else {
                                            Column {
                                                dayExercises.forEachIndexed { idx, ex ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 54.dp)
                                                            .clickable { workoutExpanded = true }
                                                            .padding(horizontal = 4.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = ex.name,
                                                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = ex.muscleGroup,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            text = "${ex.targetSets} × ${ex.targetRepsMin}–${ex.targetRepsMax}",
                                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1
                                                        )
                                                    }
                                                    if (idx < dayExercises.lastIndex) {
                                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    // Full interactive logging session
                                    items(dayExercises, key = { it.id }) { ex ->
                                        val exSets = activeSets.filter { it.exerciseId == ex.id }
                                        val hint = overloadHints[ex.id]
                                        val lastSummary = remember(ex.id, allSessions, allSetLogs) {
                                            AnalyticsEngine.getLastSessionSummary(ex, allSessions, allSetLogs)
                                        }
                                        val unit = settings.weightUnit.label
                                        val displayFactor = if (unit == "lb") 2.20462 else 1.0

                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(18.dp),
                                            tonalElevation = 1.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            ex.name,
                                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            "${ex.targetSets} × ${ex.targetRepsMin}–${ex.targetRepsMax} • Rest ${ex.restSeconds}s",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { editingExercise = ex },
                                                        modifier = Modifier.testTag("gym_edit_exercise_${ex.id}")
                                                    ) {
                                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit ${ex.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    IconButton(onClick = { fitnessViewModel.deleteExercise(ex) }) {
                                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove exercise", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }

                                                if (hint != null) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(Icons.Outlined.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                                        Text(hint.message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                    }
                                                }

                                                if (lastSummary != null) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                                        Text(
                                                            "Last: ${formatWeight(lastSummary.bestSet.weightKg * displayFactor, unit)} $unit × ${lastSummary.bestSet.reps} (${AnalyticsEngine.formatRelativeSessionDate(lastSummary.sessionDateIso, todayIso)})",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }

                                                exSets.forEach { setEntry ->
                                                    val displayWeight = setEntry.weightKg * displayFactor
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Text(
                                                            "S${setEntry.setNumber}",
                                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.width(26.dp)
                                                        )
                                                        OutlinedTextField(
                                                            value = if (displayWeight == 0.0) "" else formatWeight(displayWeight, unit),
                                                            onValueChange = { txt ->
                                                                val parsed = txt.toDoubleOrNull() ?: 0.0
                                                                val kg = if (unit == "lb") parsed / 2.20462 else parsed
                                                                fitnessViewModel.updateSetWeight(ex.id, setEntry.setNumber, kg)
                                                            },
                                                            label = { Text(unit) },
                                                            singleLine = true,
                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        OutlinedTextField(
                                                            value = if (setEntry.reps == 0) "" else setEntry.reps.toString(),
                                                            onValueChange = { txt ->
                                                                fitnessViewModel.updateSetReps(ex.id, setEntry.setNumber, txt.toIntOrNull() ?: 0)
                                                            },
                                                            label = { Text("reps") },
                                                            singleLine = true,
                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                            modifier = Modifier.weight(0.9f)
                                                        )
                                                        AnimatedCheckCircle(
                                                            checked = setEntry.isCompleted,
                                                            contentDescription = "Complete set ${setEntry.setNumber}",
                                                            onToggle = {
                                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                fitnessViewModel.toggleSetCompleted(ex.id, setEntry.setNumber)
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        Button(
                                            onClick = { showFinishDialog = true },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .testTag("gym_finish_workout_button")
                                        ) {
                                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Finish & Save Workout", maxLines = 1)
                                        }
                                    }
                                }
                            }

                            // Progressive disclosure for plan management tools
                            item {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showManageTools = !showManageTools }
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Manage plan & schedule",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Icon(
                                        imageVector = if (showManageTools) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AnimatedVisibility(visible = showManageTools) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { showStartScheduleDialog = true },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("gym_set_start_day_button")
                                        ) {
                                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Set weekly start day", maxLines = 1)
                                        }
                                        if (!currentPlan.isRestDay) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { showAddExercise = true },
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                ) {
                                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Add", maxLines = 1)
                                                }
                                                OutlinedButton(
                                                    onClick = { showImportDialog = true },
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                ) {
                                                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Import", maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        item { NutritionAndWeightSection(fitnessViewModel) }
                    }

                    2 -> {
                        item { WorkoutHistorySection(allSessions, allSetLogs, settings.weightUnit.label) }
                    }
                }
            }
        }

        // Floating Non-Blocking Rest Timer (responsive compact/regular)
        AnimatedVisibility(
            visible = restTimer.isActive,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
        ) {
            Surface(
                color = NavyDeep,
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val compact = maxWidth < 370.dp
                    if (compact) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.Timer, contentDescription = null, tint = Color(0xFF2BB3A9))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (restTimer.remainingSeconds == 0) "Rest Done!" else DateUtil.formatCountdown(restTimer.remainingSeconds.toLong()),
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                    Text(
                                        restTimer.exerciseName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFBDD0E2),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { fitnessViewModel.dismissRestTimer() }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Skip rest timer", tint = Color(0xFFBDD0E2))
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { fitnessViewModel.adjustRestTimer(-15) }) {
                                    Text("-15s", color = Color(0xFFBFF0EA), maxLines = 1)
                                }
                                TextButton(onClick = { fitnessViewModel.adjustRestTimer(15) }) {
                                    Text("+15s", color = Color(0xFFBFF0EA), maxLines = 1)
                                }
                                IconButton(onClick = { fitnessViewModel.togglePauseRestTimer() }) {
                                    Icon(
                                        if (restTimer.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                        contentDescription = if (restTimer.isPaused) "Resume rest timer" else "Pause rest timer",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Timer, contentDescription = null, tint = Color(0xFF2BB3A9))
                                Column {
                                    Text(
                                        text = if (restTimer.remainingSeconds == 0) "Rest Done!" else DateUtil.formatCountdown(restTimer.remainingSeconds.toLong()),
                                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                    Text(
                                        restTimer.exerciseName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFBDD0E2),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { fitnessViewModel.adjustRestTimer(-15) }) {
                                    Text("-15s", color = Color(0xFFBFF0EA), maxLines = 1)
                                }
                                TextButton(onClick = { fitnessViewModel.adjustRestTimer(15) }) {
                                    Text("+15s", color = Color(0xFFBFF0EA), maxLines = 1)
                                }
                                IconButton(onClick = { fitnessViewModel.togglePauseRestTimer() }) {
                                    Icon(
                                        if (restTimer.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                        contentDescription = if (restTimer.isPaused) "Resume rest timer" else "Pause rest timer",
                                        tint = Color.White
                                    )
                                }
                                IconButton(onClick = { fitnessViewModel.dismissRestTimer() }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Skip rest timer", tint = Color(0xFFBDD0E2))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddExercise && currentPlan != null) {
        ExerciseEditorDialog(
            title = "Add Exercise",
            confirmLabel = "Add",
            initial = null,
            cycleDay = currentPlan.cycleDay,
            sortOrder = dayExercises.size + 1,
            onDismiss = { showAddExercise = false },
            onSave = { ex ->
                fitnessViewModel.addExercise(ex)
                showAddExercise = false
            }
        )
    }

    editingExercise?.let { currentEx ->
        ExerciseEditorDialog(
            title = "Edit Exercise",
            confirmLabel = "Save",
            initial = currentEx,
            cycleDay = currentEx.cycleDay,
            sortOrder = currentEx.sortOrder,
            onDismiss = { editingExercise = null },
            onSave = { updated ->
                fitnessViewModel.updateExercise(updated)
                editingExercise = null
            }
        )
    }

    if (showImportDialog && currentPlan != null) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import ${currentPlan.label} Exercises") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "One exercise per line:\nName | Muscle Group | Sets | Min-Max | RestSec",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = raw,
                        onValueChange = { raw = it },
                        placeholder = { Text("Pull-Ups | Back | 4 | 8-12 | 90") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        fitnessViewModel.importExercisesFromText(currentPlan.cycleDay, raw)
                        showImportDialog = false
                    },
                    enabled = raw.isNotBlank()
                ) { Text("Save") }
            }
        )
    }

    if (showEditRecovery && currentPlan != null) {
        var checklistText by remember { mutableStateOf(currentPlan.recoveryChecklistText) }
        AlertDialog(
            onDismissRequest = { showEditRecovery = false },
            title = { Text("Edit Recovery Checklist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("One item per line.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = checklistText,
                        onValueChange = { checklistText = it },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditRecovery = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(onClick = {
                    fitnessViewModel.saveRecoveryChecklist(currentPlan, checklistText)
                    showEditRecovery = false
                }) { Text("Save") }
            }
        )
    }

    if (showStartScheduleDialog) {
        WorkoutStartScheduleDialog(
            settings = settings,
            dayPlans = dayPlans,
            todayIso = todayIso,
            onDismiss = { showStartScheduleDialog = false },
            onSelectStartWeekday = { dow -> fitnessViewModel.setWorkoutStartDayOfWeek(dow) },
            onSelectStartDate = { dateIso -> fitnessViewModel.setWorkoutStartDate(dateIso) },
            onClearSchedule = { fitnessViewModel.clearWorkoutStartSchedule() }
        )
    }

    if (showFinishDialog && currentPlan != null) {
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text(if (currentPlan.isRestDay) "Complete Rest Day?" else "Save Workout?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (currentPlan.isRestDay) "Logs your recovery day and advances your cycle."
                        else "Saves your session, updates Today's Gym task, and logs personal records.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(onClick = {
                    fitnessViewModel.finishWorkout(currentPlan, notes)
                    workoutExpanded = false
                    showFinishDialog = false
                }) { Text("Save") }
            }
        )
    }
}

@Composable
private fun ExerciseEditorDialog(
    title: String,
    confirmLabel: String,
    initial: ExerciseDefinitionEntity?,
    cycleDay: Int,
    sortOrder: Int,
    onDismiss: () -> Unit,
    onSave: (ExerciseDefinitionEntity) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var muscle by remember(initial) { mutableStateOf(initial?.muscleGroup ?: "") }
    var setsText by remember(initial) { mutableStateOf((initial?.targetSets ?: 3).toString()) }
    var minRepText by remember(initial) { mutableStateOf((initial?.targetRepsMin ?: 8).toString()) }
    var maxRepText by remember(initial) { mutableStateOf((initial?.targetRepsMax ?: 12).toString()) }
    var restText by remember(initial) { mutableStateOf((initial?.restSeconds ?: 90).toString()) }
    var notes by remember(initial) { mutableStateOf(initial?.instructions ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Exercise name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = muscle, onValueChange = { muscle = it }, label = { Text("Muscle group") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = setsText, onValueChange = { setsText = it.filter(Char::isDigit) }, label = { Text("Sets") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minRepText, onValueChange = { minRepText = it.filter(Char::isDigit) }, label = { Text("Min") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = maxRepText, onValueChange = { maxRepText = it.filter(Char::isDigit) }, label = { Text("Max") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = restText, onValueChange = { restText = it.filter(Char::isDigit) }, label = { Text("Rest (seconds)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = {
                    val minR = minRepText.toIntOrNull()?.coerceAtLeast(1) ?: 8
                    val maxR = maxRepText.toIntOrNull()?.coerceAtLeast(minR) ?: minR
                    val entity = (initial ?: ExerciseDefinitionEntity(
                        cycleDay = cycleDay,
                        name = "",
                        muscleGroup = "General",
                        targetSets = 3,
                        targetRepsMin = 8,
                        targetRepsMax = 12,
                        restSeconds = 90,
                        sortOrder = sortOrder
                    )).copy(
                        name = name.trim(),
                        muscleGroup = muscle.trim().ifEmpty { "General" },
                        targetSets = setsText.toIntOrNull()?.coerceIn(1, 15) ?: 3,
                        targetRepsMin = minR,
                        targetRepsMax = maxR,
                        restSeconds = restText.toIntOrNull()?.coerceIn(15, 600) ?: 90,
                        instructions = notes.trim()
                    )
                    onSave(entity)
                },
                enabled = name.isNotBlank()
            ) { Text(confirmLabel) }
        }
    )
}

internal fun formatWeight(value: Double, unit: String): String {
    return if (value % 1.0 == 0.0) value.toInt().toString()
    else String.format(Locale.US, "%.1f", value)
}
