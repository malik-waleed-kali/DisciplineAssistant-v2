package com.example.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.DraftSource
import com.example.data.ai.DraftTask
import com.example.data.ai.RoutineSection
import com.example.data.ai.RoutineTimeUtils
import com.example.domain.DateUtil
import com.example.ui.components.NativeTimePickerDialog
import com.example.ui.components.iconForName
import com.example.ui.theme.DisciplineColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.OnboardingUiState

private val REMINDER_LEAD_OPTIONS = listOf(0, 5, 10, 15, 30)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoutineVerificationScreen(
    uiState: OnboardingUiState,
    use24Hour: Boolean,
    onBack: () -> Unit,
    onToggleTask: (String) -> Unit,
    onUpdateTime: (String, Int?) -> Unit,
    onUpdateSection: (String, RoutineSection) -> Unit,
    onUpdateReminderLead: (String, Int) -> Unit,
    onEditTask: (String, String, Int) -> Unit,
    onAddTask: (String, RoutineSection, Int?, Int) -> Unit,
    onClearError: () -> Unit,
    onApply: () -> Unit
) {
    BackHandler(enabled = !uiState.isApplying, onBack = onBack)
    val draft = uiState.activeDraft ?: return
    val validation = uiState.validation
    val sem = DisciplineColors.semantic

    var timePickerTask by remember { mutableStateOf<DraftTask?>(null) }
    var editingTask by remember { mutableStateOf<DraftTask?>(null) }
    var showAddTaskDialog by remember { mutableStateOf(false) }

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
                            text = "Review & Verify Routine",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${draft.enabledCount} of ${draft.tasks.size} tasks selected",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !uiState.isApplying) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showAddTaskDialog = true }, enabled = !uiState.isApplying) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add task")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!validation.isValid) {
                        Text(
                            text = "Fix ${validation.errors.size} validation issue${if (validation.errors.size == 1) "" else "s"} before applying.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onApply,
                        enabled = validation.isValid && !uiState.isApplying && draft.enabledCount > 0,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("onboarding_apply_routine_button")
                    ) {
                        if (uiState.isApplying) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Applying Routine...", maxLines = 1)
                        } else {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Apply Routine (${draft.enabledCount})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    ) { insets ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Draft Origin & Summary Card
            item {
                val isOfflineFallback = draft.source == DraftSource.OFFLINE_FALLBACK
                val badgeBg = when (draft.source) {
                    DraftSource.AI_REMOTE -> MaterialTheme.colorScheme.primaryContainer
                    DraftSource.OFFLINE_FALLBACK -> MaterialTheme.colorScheme.secondaryContainer
                    DraftSource.DEFAULT_26 -> MaterialTheme.colorScheme.primaryContainer
                    DraftSource.STARTER_LIGHT -> MaterialTheme.colorScheme.surfaceVariant
                }
                val badgeFg = when (draft.source) {
                    DraftSource.AI_REMOTE, DraftSource.DEFAULT_26 -> MaterialTheme.colorScheme.primary
                    DraftSource.OFFLINE_FALLBACK -> MaterialTheme.colorScheme.secondary
                    DraftSource.STARTER_LIGHT -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(color = badgeBg, shape = RoundedCornerShape(8.dp)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isOfflineFallback) Icons.Outlined.CloudOff else Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        tint = badgeFg,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = draft.source.badgeLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = badgeFg,
                                        maxLines = 1
                                    )
                                }
                            }
                            Text(
                                text = draft.planName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (draft.summary.isNotBlank()) {
                            Text(
                                text = draft.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!draft.fallbackReason.isNullOrBlank()) {
                            Text(
                                text = "Offline fallback: ${draft.fallbackReason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            // Runtime error banner
            if (!uiState.errorMessage.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onClearError) { Text("Dismiss") }
                        }
                    }
                }
            }

            // Validation errors banner (blocking)
            if (validation.errors.isNotEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verification_error_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Please fix before applying",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            validation.errors.take(4).forEach { err ->
                                Text(
                                    text = "• $err",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }

            // Time-overlap conflict warning banner (non-blocking)
            if (validation.conflicts.isNotEmpty()) {
                item {
                    Surface(
                        color = sem.overdue.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, sem.overdue.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verification_conflict_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = sem.overdue, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "${validation.conflicts.size} time overlap${if (validation.conflicts.size == 1) "" else "s"} detected",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            validation.conflicts.take(3).forEach { conflict ->
                                Text(
                                    text = "• ${conflict.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (validation.conflicts.size > 3) {
                                Text(
                                    text = "…and ${validation.conflicts.size - 3} more overlap(s). Adjust times inline to resolve.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 4 Routine Sections
            val conflictingIds = validation.conflicts.flatMap { listOf(it.firstTaskId, it.secondTaskId) }.toSet()
            RoutineSection.entries.forEach { section ->
                val sectionTasks = draft.tasks.filter { it.section == section }
                if (sectionTasks.isNotEmpty()) {
                    item(key = "section_${section.name}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = section.displayName.uppercase(),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${sectionTasks.count { it.enabled }}/${sectionTasks.size}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    items(sectionTasks, key = { it.id }) { task ->
                        DraftTaskRow(
                            task = task,
                            use24Hour = use24Hour,
                            hasConflict = task.id in conflictingIds,
                            onToggle = { onToggleTask(task.id) },
                            onPickTime = { timePickerTask = task },
                            onMoveSection = { target -> onUpdateSection(task.id, target) },
                            onCycleReminder = {
                                val nextIdx = (REMINDER_LEAD_OPTIONS.indexOf(task.reminderLeadMinutes) + 1) % REMINDER_LEAD_OPTIONS.size
                                onUpdateReminderLead(task.id, REMINDER_LEAD_OPTIONS[nextIdx])
                            },
                            onEdit = { editingTask = task }
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { showAddTaskDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add another task", maxLines = 1)
                }
            }
        }
    }

    timePickerTask?.let { task ->
        NativeTimePickerDialog(
            title = "Time for ${task.title}",
            initialMinutes = RoutineTimeUtils.parseToMinutes(task.startTime),
            is24Hour = use24Hour,
            allowClear = true,
            onDismiss = { timePickerTask = null },
            onConfirm = { picked ->
                onUpdateTime(task.id, picked)
                timePickerTask = null
            }
        )
    }

    editingTask?.let { task ->
        EditDraftTaskDialog(
            title = "Edit Task",
            initialTitle = task.title,
            initialDuration = task.durationMinutes,
            initialSection = task.section,
            showSectionPicker = false,
            onDismiss = { editingTask = null },
            onConfirm = { newTitle, newDuration, _ ->
                onEditTask(task.id, newTitle, newDuration)
                editingTask = null
            }
        )
    }

    if (showAddTaskDialog) {
        EditDraftTaskDialog(
            title = "Add Task to Routine",
            initialTitle = "",
            initialDuration = 20,
            initialSection = RoutineSection.EVENING,
            showSectionPicker = true,
            onDismiss = { showAddTaskDialog = false },
            onConfirm = { newTitle, newDuration, section ->
                onAddTask(newTitle, section, null, newDuration)
                showAddTaskDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraftTaskRow(
    task: DraftTask,
    use24Hour: Boolean,
    hasConflict: Boolean,
    onToggle: () -> Unit,
    onPickTime: () -> Unit,
    onMoveSection: (RoutineSection) -> Unit,
    onCycleReminder: () -> Unit,
    onEdit: () -> Unit
) {
    var moveMenuExpanded by remember { mutableStateOf(false) }
    val sem = DisciplineColors.semantic
    val startMin = RoutineTimeUtils.parseToMinutes(task.startTime)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (task.enabled) MaterialTheme.colorScheme.surface
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        tonalElevation = if (task.enabled) 1.dp else 0.dp,
        border = if (hasConflict && task.enabled) BorderStroke(1.dp, sem.overdue.copy(alpha = 0.65f)) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = task.enabled,
                    onCheckedChange = { onToggle() }
                )
                Icon(
                    imageVector = iconForName(task.iconName),
                    contentDescription = null,
                    tint = if (task.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = if (!task.enabled) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (task.enabled) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (task.linkedPrayerType != null || task.isGymTask || task.durationMinutes > 0) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (task.durationMinutes > 0) {
                                Text(
                                    text = DateUtil.formatDurationMinutes(task.durationMinutes),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (task.linkedPrayerType != null) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Icon(Icons.Outlined.Mosque, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text("Prayer sync", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            if (task.isGymTask) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Icon(Icons.Outlined.FitnessCenter, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text("Gym sync", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit ${task.title}", modifier = Modifier.size(18.dp))
                }
            }

            // Inline controls: Time picker, Reminder lead, Move section
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = startMin != null,
                    onClick = onPickTime,
                    leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = {
                        Text(
                            text = if (startMin != null) DateUtil.formatTime(startMin, use24Hour) else "Set time",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.heightIn(min = 40.dp)
                )
                FilterChip(
                    selected = task.reminderLeadMinutes > 0,
                    onClick = onCycleReminder,
                    leadingIcon = { Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = {
                        Text(
                            text = if (task.reminderLeadMinutes > 0) "-${task.reminderLeadMinutes}m" else "Off",
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.heightIn(min = 40.dp)
                )
                Box {
                    FilterChip(
                        selected = false,
                        onClick = { moveMenuExpanded = true },
                        leadingIcon = { Icon(Icons.Outlined.DriveFileMove, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Move", maxLines = 1) },
                        modifier = Modifier.heightIn(min = 40.dp)
                    )
                    DropdownMenu(
                        expanded = moveMenuExpanded,
                        onDismissRequest = { moveMenuExpanded = false }
                    ) {
                        RoutineSection.entries.forEach { target ->
                            DropdownMenuItem(
                                text = { Text(target.displayName) },
                                enabled = target != task.section,
                                onClick = {
                                    moveMenuExpanded = false
                                    onMoveSection(target)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditDraftTaskDialog(
    title: String,
    initialTitle: String,
    initialDuration: Int,
    initialSection: RoutineSection,
    showSectionPicker: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Int, RoutineSection) -> Unit
) {
    var name by remember { mutableStateOf(initialTitle) }
    var durationText by remember { mutableStateOf(if (initialDuration > 0) initialDuration.toString() else "") }
    var section by remember { mutableStateOf(initialSection) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Task title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Duration (minutes)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (showSectionPicker) {
                    Text("Section", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RoutineSection.entries.forEach { sec ->
                            FilterChip(
                                selected = section == sec,
                                onClick = { section = sec },
                                label = { Text(sec.displayName, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dur = durationText.toIntOrNull()?.coerceIn(0, 720) ?: 0
                    onConfirm(name.trim(), dur, section)
                },
                enabled = name.isNotBlank()
            ) {
                Text("Save")
            }
        }
    )
}
