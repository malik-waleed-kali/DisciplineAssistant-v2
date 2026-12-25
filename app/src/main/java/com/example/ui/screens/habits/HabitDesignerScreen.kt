package com.example.ui.screens.habits

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.HabitDefinitionEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.HabitProgressEntity
import com.example.data.local.TaskDefinitionEntity
import com.example.data.model.HabitCategory
import com.example.data.model.HabitFrequency
import com.example.data.model.HabitTimeBlock
import com.example.data.model.HabitTrackingType
import com.example.data.model.PresetHabitItem
import com.example.data.model.PresetHabitPlan
import com.example.domain.DateUtil
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.iconForName
import com.example.ui.theme.DisciplineColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.SlateBlue
import com.example.ui.theme.TealPrimary
import com.example.ui.viewmodel.HabitDesignerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitDesignerScreen(
    viewModel: HabitDesignerViewModel,
    onBack: () -> Unit,
    onOpenPrayers: () -> Unit,
    onOpenGym: () -> Unit,
    use24Hour: Boolean = false
) {
    BackHandler(onBack = onBack)

    val habits by viewModel.habits.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val progress by viewModel.progress.collectAsState()
    val definitions by viewModel.taskDefinitions.collectAsState()
    val today by viewModel.today.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val error by viewModel.error.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Preset Plans, 1 = Custom Habits
    var previewingPlan by remember { mutableStateOf<PresetHabitPlan?>(null) }
    var pendingApply by remember { mutableStateOf<Pair<PresetHabitPlan, Set<String>>?>(null) }
    var showCustomSheet by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<HabitDefinitionEntity?>(null) }
    var numericHabit by remember { mutableStateOf<HabitDefinitionEntity?>(null) }
    var deletingHabit by remember { mutableStateOf<HabitDefinitionEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }
    LaunchedEffect(Unit) {
        viewModel.undoEvents.collect { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = "Undo",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoChange(event)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Column {
                        Text(
                            text = "Habit Designer",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Build plans or craft custom habits",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
        ) {
            // Segmented two-tab control
            val tabs = listOf("Preset Plans", "Custom Habits")
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                tabs.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                        label = {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            AnimatedVisibility(visible = error != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = error.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = viewModel::dismissError) {
                            Text("Dismiss")
                        }
                    }
                }
            }

            AnimatedVisibility(visible = busy) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "habit_designer_tab",
                modifier = Modifier.fillMaxSize()
            ) { tab ->
                if (tab == 0) {
                    PresetPlansTab(
                        plans = viewModel.plans,
                        activePlanHabitCounts = habits
                            .filter { it.isActive && it.archivedAt == null && it.sourcePresetId != null }
                            .groupingBy { it.sourcePresetId.orEmpty() }
                            .eachCount(),
                        busy = busy,
                        onPreviewPlan = { previewingPlan = it }
                    )
                } else {
                    CustomHabitsTab(
                        habits = habits,
                        logs = logs,
                        progress = progress,
                        definitions = definitions,
                        today = today,
                        use24Hour = use24Hour,
                        onCreateHabit = {
                            editingHabit = null
                            showCustomSheet = true
                        },
                        onEditHabit = { habit ->
                            editingHabit = habit
                            showCustomSheet = true
                        },
                        onToggleHabit = { habit, isCompleted, linkedTask ->
                            if (habit.trackingType == HabitTrackingType.NUMERIC_TARGET.name) {
                                numericHabit = habit
                            } else if (linkedTask?.isGymTask == true) {
                                onOpenGym()
                            } else {
                                val next = if (isCompleted) "PENDING" else "COMPLETED"
                                viewModel.setHabitStatus(habit.id, today, next)
                            }
                        },
                        onOpenLinkedScreen = { linkedTask ->
                            if (linkedTask.isGymTask) onOpenGym()
                            else if (linkedTask.linkedPrayerType != null) onOpenPrayers()
                        },
                        onPauseHabit = { viewModel.setHabitActive(it.id, active = false) },
                        onResumeHabit = { viewModel.setHabitActive(it.id, active = true) },
                        onDeleteHabit = { deletingHabit = it }
                    )
                }
            }
        }
    }

    // Preview & Customize Preset Plan bottom sheet
    previewingPlan?.let { plan ->
        PresetPlanPreviewSheet(
            plan = plan,
            use24Hour = use24Hour,
            busy = busy,
            onDismiss = { previewingPlan = null },
            onApply = { selectedIds ->
                previewingPlan = null
                pendingApply = plan to selectedIds
            }
        )
    }

    // Merge vs Replace Confirmation Dialog
    pendingApply?.let { (plan, selectedIds) ->
        ApplyPlanConfirmationDialog(
            plan = plan,
            selectedCount = selectedIds.size,
            busy = busy,
            onDismiss = { pendingApply = null },
            onMerge = {
                pendingApply = null
                viewModel.applyPlan(plan, selectedIds, replaceExisting = false)
            },
            onReplace = {
                pendingApply = null
                viewModel.applyPlan(plan, selectedIds, replaceExisting = true)
            }
        )
    }

    // Custom Habit Builder ModalBottomSheet
    if (showCustomSheet) {
        CustomHabitSheet(
            existing = editingHabit,
            use24Hour = use24Hour,
            onDismiss = {
                showCustomSheet = false
                editingHabit = null
            },
            onSave = { input ->
                viewModel.createOrUpdateCustomHabit(input)
                showCustomSheet = false
                editingHabit = null
                selectedTab = 1
            }
        )
    }

    // Numeric Progress Log Dialog
    numericHabit?.let { habit ->
        val saved = progress.firstOrNull { it.habitId == habit.id && it.scheduledDate == today }
        NumericProgressDialog(
            habit = habit,
            initialValue = saved?.actualValue ?: 0.0,
            initialNote = saved?.note.orEmpty(),
            onDismiss = { numericHabit = null },
            onSave = { value, note ->
                viewModel.saveNumericProgress(habit.id, today, value, note)
                numericHabit = null
            }
        )
    }

    // Delete Confirmation Dialog (preserves past history & supports Snackbar Undo)
    deletingHabit?.let { habit ->
        AlertDialog(
            onDismissRequest = { deletingHabit = null },
            title = { Text("Delete \"${habit.name}\"?") },
            text = {
                Text(
                    "This removes the habit from your active routine while keeping all historical records safe. You can also tap Undo right after."
                )
            },
            dismissButton = {
                TextButton(onClick = { deletingHabit = null }) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setHabitActive(habit.id, active = false, archive = true)
                        deletingHabit = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetPlansTab(
    plans: List<PresetHabitPlan>,
    activePlanHabitCounts: Map<String, Int>,
    busy: Boolean,
    onPreviewPlan: (PresetHabitPlan) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Curated offline routines. Preview any bundle, toggle individual habits, then merge or replace safely.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        items(plans, key = { it.id }) { plan ->
            val activeCount = activePlanHabitCounts[plan.id] ?: 0
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (activeCount > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForName(plan.iconName),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = plan.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = plan.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Stats row (habit count + real estimated daily time + active badge)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PlanMetaPill(
                            label = "${plan.habitCount} habits",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        val estimatedMinutes = plan.estimatedDailyMinutes
                        val timeLabel = when {
                            estimatedMinutes != null -> "~${DateUtil.formatDurationMinutes(estimatedMinutes)}/day"
                            plan.hasPartialTimeEstimate -> "~${DateUtil.formatDurationMinutes(plan.knownDailyMinutes)}+/day"
                            else -> "Flexible timing"
                        }
                        PlanMetaPill(
                            label = timeLabel,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (activeCount > 0) {
                            PlanMetaPill(
                                label = "$activeCount active",
                                containerColor = DisciplineColors.semantic.completed.copy(alpha = 0.14f),
                                contentColor = DisciplineColors.semantic.completed
                            )
                        }
                    }

                    // Category chips
                    if (plan.categories.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            plan.categories.forEach { cat ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = cat.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onPreviewPlan(plan) },
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "Preview & Customize",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanMetaPill(
    label: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PresetPlanPreviewSheet(
    plan: PresetHabitPlan,
    use24Hour: Boolean,
    busy: Boolean,
    onDismiss: () -> Unit,
    onApply: (Set<String>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedIds by remember(plan.id) { mutableStateOf(plan.habits.map { it.id }.toSet()) }
    val allSelected = selectedIds.size == plan.habits.size

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForName(plan.iconName),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plan.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${selectedIds.size} of ${plan.habitCount} habits selected",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Select All / Clear toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Toggle individual habits to customize",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TextButton(
                    onClick = {
                        selectedIds = if (allSelected) emptySet() else plan.habits.map { it.id }.toSet()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (allSelected) "Deselect All" else "Select All", maxLines = 1)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Checklist
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(plan.habits, key = { it.id }) { item ->
                    PresetHabitChecklistRow(
                        item = item,
                        checked = item.id in selectedIds,
                        use24Hour = use24Hour,
                        onToggle = {
                            selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                        }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(0.7f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Cancel", maxLines = 1)
                }
                Button(
                    onClick = { onApply(selectedIds) },
                    enabled = selectedIds.isNotEmpty() && !busy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "Apply Plan (${selectedIds.size})",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetHabitChecklistRow(
    item: PresetHabitItem,
    checked: Boolean,
    use24Hour: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(14.dp),
        color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = if (checked) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() }
            )
            Icon(
                imageVector = iconForName(item.iconName),
                contentDescription = null,
                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.timeBlock.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    item.suggestedTimeMinutes?.let { min ->
                        Text(
                            text = "• ${DateUtil.formatTime(min, use24Hour)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (item.trackingType == HabitTrackingType.NUMERIC_TARGET && item.targetValue != null) {
                        Text(
                            text = "• ${formatValue(item.targetValue)} ${item.targetUnit}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    item.estimatedDurationMinutes?.takeIf { it > 0 }?.let { dur ->
                        Text(
                            text = "• ${DateUtil.formatDurationMinutes(dur)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ApplyPlanConfirmationDialog(
    plan: PresetHabitPlan,
    selectedCount: Int,
    busy: Boolean,
    onDismiss: () -> Unit,
    onMerge: () -> Unit,
    onReplace: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Apply \"${plan.title}\"?",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Choose how to apply the $selectedCount selected habit${if (selectedCount == 1) "" else "s"} to your routine:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    onClick = onMerge,
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Merge with my current routine",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Adds or activates these habits while keeping all existing tasks untouched.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Surface(
                    onClick = onReplace,
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Replace active routine (keep past history)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Deactivates other routine tasks (isActive = false, validUntil = today). Past history, prayers, and gym sync stay intact.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (busy) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun CustomHabitsTab(
    habits: List<HabitDefinitionEntity>,
    logs: List<HabitLogEntity>,
    progress: List<HabitProgressEntity>,
    definitions: List<TaskDefinitionEntity>,
    today: String,
    use24Hour: Boolean,
    onCreateHabit: () -> Unit,
    onEditHabit: (HabitDefinitionEntity) -> Unit,
    onToggleHabit: (HabitDefinitionEntity, Boolean, TaskDefinitionEntity?) -> Unit,
    onOpenLinkedScreen: (TaskDefinitionEntity) -> Unit,
    onPauseHabit: (HabitDefinitionEntity) -> Unit,
    onResumeHabit: (HabitDefinitionEntity) -> Unit,
    onDeleteHabit: (HabitDefinitionEntity) -> Unit
) {
    val customHabits = habits.filter { it.isCustom && it.sourcePresetItemId == null }
    val activeCustom = customHabits.filter { it.isActive && it.archivedAt == null }
    val pausedCustom = customHabits.filter { !it.isActive && it.archivedAt == null }
    val archivedCustom = customHabits.filter { it.archivedAt != null }

    val activePlanHabits = habits.filter { !it.isCustom && it.sourcePresetItemId != null && it.isActive && it.archivedAt == null }
    var showPlanHabits by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero "+ Create Custom Habit" button
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(NavyDeep, SlateBlue, TealPrimary)))
                    .clickable(onClick = onCreateHabit)
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x2EFFFFFF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "+ Create Custom Habit",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Set category, frequency, numeric targets & Today sync",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD5E4F0),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Active Custom Habits
        if (activeCustom.isEmpty() && pausedCustom.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Layers,
                    title = "No custom habits yet",
                    subtitle = "Tap \"+ Create Custom Habit\" above or apply a curated bundle from the Preset Plans tab."
                )
            }
        } else {
            if (activeCustom.isNotEmpty()) {
                item {
                    Text(
                        text = "Active Custom Habits (${activeCustom.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(activeCustom, key = { "custom-active-${it.id}" }) { habit ->
                    val dailyLog = logs.firstOrNull { it.habitId == habit.id && it.scheduledDate == today }
                    val completed = dailyLog?.status == "COMPLETED"
                    val linkedTask = habit.linkedTaskDefinitionId?.let { id -> definitions.firstOrNull { it.id == id } }
                    val numericProgress = progress.firstOrNull { it.habitId == habit.id && it.scheduledDate == today }
                    val weekStart = DateUtil.addDays(today, -DateUtil.dayOfWeekIndex(today))
                    val weeklyCount = if (habit.frequencyType == HabitFrequency.TIMES_PER_WEEK.name) {
                        logs.count {
                            it.habitId == habit.id &&
                                it.scheduledDate in weekStart..today &&
                                it.status == "COMPLETED"
                        }
                    } else 0

                    DesignerHabitCard(
                        habit = habit,
                        status = dailyLog?.status ?: "PENDING",
                        numericValue = numericProgress?.actualValue,
                        use24Hour = use24Hour,
                        isScheduledToday = habit.frequencyType != HabitFrequency.SPECIFIC_WEEKDAYS.name ||
                            (habit.repeatDaysMask and DateUtil.dayOfWeekBit(today)) != 0,
                        weeklyCount = weeklyCount,
                        linkedTask = linkedTask,
                        onToggle = { onToggleHabit(habit, completed, linkedTask) },
                        onOpenLinked = linkedTask?.takeIf { it.isGymTask || it.linkedPrayerType != null }?.let { task ->
                            { onOpenLinkedScreen(task) }
                        },
                        onEdit = { onEditHabit(habit) },
                        onPause = { onPauseHabit(habit) },
                        onDelete = { onDeleteHabit(habit) }
                    )
                }
            }

            // Paused Custom Habits
            if (pausedCustom.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Paused (${pausedCustom.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(pausedCustom, key = { "custom-paused-${it.id}" }) { habit ->
                    CompactInactiveHabitRow(
                        habit = habit,
                        subtitle = "Paused • History kept",
                        actionLabel = "Resume",
                        actionIcon = Icons.Outlined.PlayArrow,
                        onAction = { onResumeHabit(habit) },
                        onDelete = { onDeleteHabit(habit) }
                    )
                }
            }
        }

        // Archived Custom Habits
        if (archivedCustom.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Archived (${archivedCustom.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(archivedCustom, key = { "custom-archived-${it.id}" }) { habit ->
                CompactInactiveHabitRow(
                    habit = habit,
                    subtitle = "Archived • History preserved",
                    actionLabel = "Restore",
                    actionIcon = Icons.Outlined.Restore,
                    onAction = { onResumeHabit(habit) },
                    onDelete = null
                )
            }
        }

        // Active Preset Plan Habits (collapsible so users can log Water/Protein/Focus targets directly)
        if (activePlanHabits.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    onClick = { showPlanHabits = !showPlanHabits },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Active Plan Habits (${activePlanHabits.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = if (showPlanHabits) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = if (showPlanHabits) "Collapse" else "Expand"
                        )
                    }
                }
            }
            if (showPlanHabits) {
                items(activePlanHabits, key = { "plan-active-${it.id}" }) { habit ->
                    val dailyLog = logs.firstOrNull { it.habitId == habit.id && it.scheduledDate == today }
                    val completed = dailyLog?.status == "COMPLETED"
                    val linkedTask = habit.linkedTaskDefinitionId?.let { id -> definitions.firstOrNull { it.id == id } }
                    val numericProgress = progress.firstOrNull { it.habitId == habit.id && it.scheduledDate == today }

                    DesignerHabitCard(
                        habit = habit,
                        status = dailyLog?.status ?: "PENDING",
                        numericValue = numericProgress?.actualValue,
                        use24Hour = use24Hour,
                        isScheduledToday = habit.frequencyType != HabitFrequency.SPECIFIC_WEEKDAYS.name ||
                            (habit.repeatDaysMask and DateUtil.dayOfWeekBit(today)) != 0,
                        weeklyCount = 0,
                        linkedTask = linkedTask,
                        onToggle = { onToggleHabit(habit, completed, linkedTask) },
                        onOpenLinked = linkedTask?.takeIf { it.isGymTask || it.linkedPrayerType != null }?.let { task ->
                            { onOpenLinkedScreen(task) }
                        },
                        onEdit = null,
                        onPause = { onPauseHabit(habit) },
                        onDelete = null
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesignerHabitCard(
    habit: HabitDefinitionEntity,
    status: String,
    numericValue: Double?,
    use24Hour: Boolean,
    isScheduledToday: Boolean,
    weeklyCount: Int,
    linkedTask: TaskDefinitionEntity?,
    onToggle: () -> Unit,
    onOpenLinked: (() -> Unit)?,
    onEdit: (() -> Unit)?,
    onPause: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val isNumeric = habit.trackingType == HabitTrackingType.NUMERIC_TARGET.name
    val isWeekly = habit.frequencyType == HabitFrequency.TIMES_PER_WEEK.name
    val isCompleted = status == "COMPLETED"
    val target = habit.targetValue ?: 0.0
    val fraction = if (isNumeric && target > 0.0) ((numericValue ?: 0.0) / target).toFloat().coerceIn(0f, 1f) else 0f

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggle,
                    enabled = isScheduledToday,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isCompleted) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (isNumeric) "Log ${habit.name} progress" else "Toggle ${habit.name}",
                        tint = if (isCompleted) DisciplineColors.semantic.completed else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForName(habit.iconName),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = habit.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(timeBlockName(habit.timeBlock))
                            append(" • ")
                            append(frequencyName(habit.frequencyType))
                            habit.startTimeMinutes?.let {
                                append(" • ")
                                append(DateUtil.formatTime(it, use24Hour))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (habit.note.isNotBlank()) {
                Text(
                    text = habit.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            if (!isScheduledToday) {
                Text(
                    text = "Not scheduled today",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            if (isNumeric) {
                Column(
                    modifier = Modifier.padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${formatValue(numericValue ?: 0.0)} / ${formatValue(target)} ${habit.targetUnit}",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${(fraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (isCompleted) DisciplineColors.semantic.completed else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            } else if (isWeekly) {
                Text(
                    text = "$weeklyCount / ${habit.weeklyTarget} check-ins this week",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // Tags + Action controls (FlowRow ensures zero clipping on narrow phones)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = categoryName(habit.category),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        maxLines = 1
                    )
                }
                if (habit.isMandatory) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Mandatory",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1
                        )
                    }
                }
                if (habit.showInToday) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Outlined.Today, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 48dp minimum touch targets for actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onOpenLinked != null && linkedTask != null) {
                    IconButton(onClick = onOpenLinked, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = if (linkedTask.isGymTask) Icons.Outlined.FitnessCenter else Icons.Outlined.Mosque,
                            contentDescription = if (linkedTask.isGymTask) "Open Gym" else "Open Prayers",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (onEdit != null) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit ${habit.name}")
                    }
                }
                IconButton(onClick = onPause, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Pause, contentDescription = "Pause ${habit.name}")
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete ${habit.name}",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactInactiveHabitRow(
    habit: HabitDefinitionEntity,
    subtitle: String,
    actionLabel: String,
    actionIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onAction: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.5.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = iconForName(habit.iconName),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = habit.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onAction, modifier = Modifier.size(48.dp)) {
                Icon(actionIcon, contentDescription = "$actionLabel ${habit.name}", tint = MaterialTheme.colorScheme.primary)
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete ${habit.name}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun NumericProgressDialog(
    habit: HabitDefinitionEntity,
    initialValue: Double,
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (Double, String) -> Unit
) {
    var value by remember(habit.id, initialValue) {
        mutableStateOf(if (initialValue > 0.0) formatValue(initialValue) else "")
    }
    var note by remember(habit.id, initialNote) { mutableStateOf(initialNote) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log ${habit.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter today's total progress. You can update it again anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { raw ->
                        value = raw.filter { it.isDigit() || it == '.' }.take(12)
                        error = null
                    },
                    label = {
                        Text("${habit.targetUnit} today (goal ${formatValue(habit.targetValue ?: 0.0)})")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(120) },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amount = value.toDoubleOrNull()
                if (amount == null || !amount.isFinite() || amount < 0.0) {
                    error = "Enter a valid non-negative number."
                } else {
                    onSave(amount, note)
                }
            }) {
                Text("Save Progress")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun categoryName(value: String): String =
    HabitCategory.entries.firstOrNull { it.name == value }?.displayName ?: HabitCategory.CUSTOM.displayName

private fun timeBlockName(value: String): String =
    HabitTimeBlock.entries.firstOrNull { it.name == value }?.displayName ?: HabitTimeBlock.ANYTIME.displayName

private fun frequencyName(value: String): String =
    HabitFrequency.entries.firstOrNull { it.name == value }?.displayName ?: HabitFrequency.DAILY.displayName

private fun formatValue(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(value)
