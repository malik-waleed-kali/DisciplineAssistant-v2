package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TaskOccurrenceEntity
import com.example.data.model.DisplayTaskState
import com.example.data.model.RoutineMode
import com.example.data.model.TaskCategory
import com.example.data.model.TaskPriority
import com.example.data.model.TaskSection
import com.example.data.model.TaskStatus
import com.example.domain.DateUtil
import com.example.domain.TaskStatusEngine
import com.example.ui.components.AdaptiveContentContainer
import com.example.ui.components.AnimatedCheckCircle
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NativeTimePickerDialog
import com.example.ui.theme.DisciplineColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.DisciplineViewModel
import com.example.ui.viewmodel.TodayFilterState
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    viewModel: DisciplineViewModel,
    onOpenSettings: () -> Unit,
    onOpenFocus: (TaskOccurrenceEntity?) -> Unit,
    onOpenPlanning: () -> Unit,
    onOpenGym: () -> Unit,
    onOpenPrayers: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val settings by viewModel.settings.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val nowMin by viewModel.nowTickMinutes.collectAsState()
    val occurrences by viewModel.occurrencesForSelectedDate.collectAsState()
    val routineMode by viewModel.modeForSelectedDate.collectAsState()
    val filter by viewModel.filter.collectAsState()

    val todayIso = DateUtil.todayIso()
    val isToday = selectedDate == todayIso

    var showSearch by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showProgressDetails by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var activeTaskForSheet by remember { mutableStateOf<TaskOccurrenceEntity?>(null) }
    var editingOccurrence by remember { mutableStateOf<TaskOccurrenceEntity?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var deletingOccurrence by remember { mutableStateOf<TaskOccurrenceEntity?>(null) }
    var reschedulingOccurrence by remember { mutableStateOf<TaskOccurrenceEntity?>(null) }
    var missReasonOccurrence by remember { mutableStateOf<TaskOccurrenceEntity?>(null) }

    val expandedSections = remember {
        mutableStateMapOf(
            TaskSection.EARLY_MORNING.name to true,
            TaskSection.AFTER_SCHOOL.name to true,
            TaskSection.EVENING.name to true,
            TaskSection.NIGHT.name to true,
            TaskSection.ANYTIME.name to true
        )
    }

    val modeOccurrences = remember(occurrences, routineMode) {
        occurrences.filter { TaskStatusEngine.isVisibleInMode(it, routineMode) }
    }
    val stateMap = remember(modeOccurrences, todayIso, nowMin, settings.dayEndMinutes) {
        modeOccurrences.associate { occ ->
            occ.occurrenceId to TaskStatusEngine.computeDisplayState(occ, todayIso, nowMin, settings.dayEndMinutes)
        }
    }

    val completedCount = modeOccurrences.count { it.status == TaskStatus.COMPLETED.name }
    val totalCount = modeOccurrences.size
    val progressFraction = if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f
    val missedCount = stateMap.values.count { it == DisplayTaskState.MISSED }
    val overdueCount = stateMap.values.count { it == DisplayTaskState.OVERDUE }
    val productiveMinutes = modeOccurrences
        .filter { it.status == TaskStatus.COMPLETED.name }
        .sumOf { it.actualDurationMinutes ?: it.durationMinutes }

    val heroPair = remember(modeOccurrences, todayIso, nowMin, settings.dayEndMinutes) {
        TaskStatusEngine.pickHeroTask(modeOccurrences, todayIso, nowMin, settings.dayEndMinutes)
    }

    val activeFilterCount = remember(filter, routineMode) {
        var count = 0
        if (filter.statusFilter != null) count++
        if (filter.categoryFilter != null) count++
        if (filter.priorityFilter != null) count++
        if (filter.mandatoryOnly) count++
        if (routineMode != RoutineMode.NORMAL) count++
        count
    }

    val filteredOccurrences = remember(modeOccurrences, filter, stateMap) {
        modeOccurrences.filter { occ ->
            val st = stateMap[occ.occurrenceId] ?: DisplayTaskState.PENDING
            val matchQuery = filter.searchQuery.isBlank() ||
                occ.titleSnapshot.contains(filter.searchQuery, ignoreCase = true) ||
                occ.descriptionSnapshot.contains(filter.searchQuery, ignoreCase = true) ||
                occ.notes.contains(filter.searchQuery, ignoreCase = true)
            val matchStatus = filter.statusFilter == null || st == filter.statusFilter
            val matchCat = filter.categoryFilter == null || occ.categorySnapshot == filter.categoryFilter
            val matchPrio = filter.priorityFilter == null || occ.prioritySnapshot == filter.priorityFilter
            val matchMand = !filter.mandatoryOnly || occ.isMandatorySnapshot
            matchQuery && matchStatus && matchCat && matchPrio && matchMand
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("today_add_task_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add task")
            }
        }
    ) { innerPadding ->
        AdaptiveContentContainer(
            modifier = Modifier.padding(innerPadding)
        ) { _, hPad ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = hPad, end = hPad, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Minimal Header: Greeting + Date + Search + Filter + Settings
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showDatePicker = true }
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = DateUtil.contextualGreeting(settings.userName, nowMin),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    softWrap = true,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isToday) "Today • ${DateUtil.formatDisplayDate(selectedDate)}"
                                    else DateUtil.formatDisplayDate(selectedDate),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    showSearch = !showSearch
                                    if (!showSearch && filter.searchQuery.isNotEmpty()) {
                                        viewModel.updateFilter { it.copy(searchQuery = "") }
                                    }
                                },
                                modifier = Modifier.testTag("today_search_button")
                            ) {
                                Icon(
                                    imageVector = if (showSearch) Icons.Outlined.Close else Icons.Outlined.Search,
                                    contentDescription = "Search tasks",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { showFilterSheet = true },
                                modifier = Modifier.testTag("today_filter_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (activeFilterCount > 0) {
                                            Badge { Text("$activeFilterCount") }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Tune,
                                        contentDescription = "Filters and day options",
                                        tint = if (activeFilterCount > 0) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("today_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Hidden until tapped
                        AnimatedVisibility(
                            visible = showSearch,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            OutlinedTextField(
                                value = filter.searchQuery,
                                onValueChange = { q -> viewModel.updateFilter { it.copy(searchQuery = q) } },
                                placeholder = { Text("Search today's tasks...") },
                                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (filter.searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.updateFilter { it.copy(searchQuery = "") } }) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("today_search_input")
                            )
                        }
                    }
                }

                // 2. Single-line sleek progress bar (tap to expand details)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showProgressDetails = !showProgressDetails }
                            .padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "$completedCount of $totalCount done${if (isToday) " today" else ""}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (showProgressDetails) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = "Toggle day summary",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )

                        // Progressive disclosure: detailed stats & date switch hidden by default
                        AnimatedVisibility(visible = showProgressDetails) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    QuietStat("Focus", DateUtil.formatDurationMinutes(productiveMinutes), Modifier.weight(1f))
                                    QuietStat("Overdue", "$overdueCount", Modifier.weight(1f))
                                    QuietStat("Missed", "$missedCount", Modifier.weight(1f))
                                }
                                if (routineMode != RoutineMode.NORMAL) {
                                    Text(
                                        text = "${routineMode.displayName} active",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { viewModel.shiftDate(-1) }) {
                                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous day")
                                        }
                                        if (!isToday) {
                                            TextButton(onClick = { viewModel.jumpToToday() }) {
                                                Text("Today", maxLines = 1)
                                            }
                                        }
                                        IconButton(onClick = { viewModel.shiftDate(1) }) {
                                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next day")
                                        }
                                    }
                                    TextButton(onClick = onOpenPlanning) {
                                        Icon(Icons.Outlined.EventNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Plan tomorrow", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Calm Up Next Hero Card: Task Name + Time + ONE Done button + quiet Skip
                if (isToday && heroPair != null) {
                    item {
                        val (heroOcc, heroState) = heroPair
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = when (heroState) {
                                            DisplayTaskState.OVERDUE -> "Overdue"
                                            DisplayTaskState.DUE_NOW -> "Right now"
                                            else -> "Up next"
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = heroOcc.titleSnapshot,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        softWrap = true,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = DateUtil.formatTime(heroOcc.scheduledTimeMinutes, settings.use24HourFormat),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.setOccurrenceStatus(heroOcc, TaskStatus.COMPLETED)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("hero_complete_button")
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Done", maxLines = 1)
                                    }
                                    TextButton(
                                        onClick = { viewModel.setOccurrenceStatus(heroOcc, TaskStatus.SKIPPED) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = "Skip",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Clean Airy Task List (dividers instead of nested cards)
                if (filteredOccurrences.isEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(12.dp))
                        EmptyStateCard(
                            icon = Icons.Outlined.CheckCircle,
                            title = if (modeOccurrences.isEmpty()) "All clear for this day" else "No matching tasks",
                            subtitle = if (modeOccurrences.isEmpty()) "Tap + whenever you want to add something."
                            else "Try adjusting your search or filter.",
                            action = if (activeFilterCount > 0 || filter.searchQuery.isNotEmpty()) {
                                {
                                    TextButton(onClick = {
                                        viewModel.updateFilter { TodayFilterState() }
                                        viewModel.setRoutineMode(RoutineMode.NORMAL)
                                    }) {
                                        Text("Reset filters")
                                    }
                                }
                            } else null
                        )
                    }
                } else {
                    TaskSection.entries.forEach { section ->
                        val sectionItems = filteredOccurrences.filter { it.sectionSnapshot == section.name }
                        if (sectionItems.isNotEmpty()) {
                            val isExpanded = expandedSections[section.name] ?: true
                            val secDone = sectionItems.count { it.status == TaskStatus.COMPLETED.name }
                            item(key = "header_${section.name}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { expandedSections[section.name] = !isExpanded }
                                        .padding(top = 14.dp, bottom = 6.dp, start = 4.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = section.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "$secDone/${sectionItems.size}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            if (isExpanded) {
                                itemsIndexed(
                                    items = sectionItems,
                                    key = { _, occ -> occ.occurrenceId }
                                ) { index, occ ->
                                    val isDone = occ.status == TaskStatus.COMPLETED.name
                                    val isSkippedOrMissed = occ.status == TaskStatus.SKIPPED.name || occ.status == TaskStatus.MISSED.name

                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 56.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { activeTaskForSheet = occ }
                                                .padding(vertical = 4.dp)
                                                .testTag("task_card_${occ.occurrenceId}"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AnimatedCheckCircle(
                                                checked = isDone,
                                                contentDescription = if (isDone) "Mark ${occ.titleSnapshot} pending" else "Complete ${occ.titleSnapshot}",
                                                onToggle = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    val next = if (isDone) TaskStatus.PENDING else TaskStatus.COMPLETED
                                                    viewModel.setOccurrenceStatus(occ, next)
                                                },
                                                modifier = Modifier.testTag("task_toggle_${occ.occurrenceId}")
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = occ.titleSnapshot,
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    fontWeight = if (isDone) FontWeight.Normal else FontWeight.Medium,
                                                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                                                ),
                                                color = when {
                                                    isDone -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                                    isSkippedOrMissed -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                },
                                                softWrap = true,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 8.dp)
                                            )
                                            occ.scheduledTimeMinutes?.let { min ->
                                                Text(
                                                    text = DateUtil.formatTime(min, settings.use24HourFormat),
                                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(end = 8.dp)
                                                )
                                            }
                                        }
                                        if (index < sectionItems.lastIndex) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                                modifier = Modifier.padding(start = 54.dp, end = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Progressive Disclosure: Task Actions ModalBottomSheet
    activeTaskForSheet?.let { occ ->
        val sectionItems = filteredOccurrences.filter { it.sectionSnapshot == occ.sectionSnapshot }
        val index = sectionItems.indexOfFirst { it.occurrenceId == occ.occurrenceId }
        val displayState = stateMap[occ.occurrenceId] ?: DisplayTaskState.PENDING
        ModalBottomSheet(
            onDismissRequest = { activeTaskForSheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = occ.titleSnapshot,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            append(displayState.displayName)
                            occ.scheduledTimeMinutes?.let {
                                append(" • ")
                                append(DateUtil.formatTime(it, settings.use24HourFormat))
                            }
                            if (occ.durationMinutes > 0) {
                                append(" • ")
                                append(DateUtil.formatDurationMinutes(occ.durationMinutes))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (occ.descriptionSnapshot.isNotBlank()) {
                    Text(
                        text = occ.descriptionSnapshot,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (occ.notes.isNotBlank()) {
                    Text(
                        text = "Note: ${occ.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (occ.missedReason != null) {
                    Text(
                        text = "Missed reason: ${occ.missedReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = DisciplineColors.semantic.missed
                    )
                }

                // Status selector
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TaskStatus.entries.forEach { st ->
                        FilterChip(
                            selected = occ.status == st.name,
                            onClick = {
                                activeTaskForSheet = null
                                if (st == TaskStatus.MISSED) missReasonOccurrence = occ
                                else viewModel.setOccurrenceStatus(occ, st)
                            },
                            label = { Text(st.displayName, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Clean action list (minimum 48dp touch targets)
                SheetActionRow(Icons.Outlined.Timer, "Start Focus Timer") {
                    activeTaskForSheet = null
                    onOpenFocus(occ)
                }
                SheetActionRow(Icons.Outlined.Schedule, "Reschedule Time") {
                    activeTaskForSheet = null
                    reschedulingOccurrence = occ
                }
                SheetActionRow(Icons.Outlined.Edit, "Edit Task") {
                    activeTaskForSheet = null
                    editingOccurrence = occ
                }
                if (occ.isGymTaskSnapshot) {
                    SheetActionRow(Icons.Outlined.FitnessCenter, "Open Gym") {
                        activeTaskForSheet = null
                        onOpenGym()
                    }
                } else if (occ.linkedPrayerTypeSnapshot != null) {
                    SheetActionRow(Icons.Outlined.Mosque, "Open Prayers") {
                        activeTaskForSheet = null
                        onOpenPrayers()
                    }
                }
                if (index > 0) {
                    SheetActionRow(Icons.Outlined.ArrowUpward, "Move Up") {
                        val mutable = sectionItems.toMutableList()
                        val item = mutable.removeAt(index)
                        mutable.add(index - 1, item)
                        viewModel.reorderSection(mutable)
                        activeTaskForSheet = null
                    }
                }
                if (index in 0 until sectionItems.lastIndex) {
                    SheetActionRow(Icons.Outlined.ArrowDownward, "Move Down") {
                        val mutable = sectionItems.toMutableList()
                        val item = mutable.removeAt(index)
                        mutable.add(index + 1, item)
                        viewModel.reorderSection(mutable)
                        activeTaskForSheet = null
                    }
                }
                SheetActionRow(
                    icon = Icons.Outlined.DeleteOutline,
                    label = "Delete Task",
                    tint = MaterialTheme.colorScheme.error
                ) {
                    activeTaskForSheet = null
                    deletingOccurrence = occ
                }
            }
        }
    }

    // Progressive Disclosure: Filter & Day Options ModalBottomSheet
    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Filter & Day Options", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    TextButton(onClick = {
                        viewModel.updateFilter { TodayFilterState() }
                        viewModel.setRoutineMode(RoutineMode.NORMAL)
                    }) { Text("Reset") }
                }

                SheetGroup("Day Mode") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RoutineMode.entries.forEach { mode ->
                            FilterChip(
                                selected = routineMode == mode,
                                onClick = { viewModel.setRoutineMode(mode) },
                                label = { Text(mode.displayName, maxLines = 1) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                SheetGroup("Status") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = filter.statusFilter == null,
                            onClick = { viewModel.updateFilter { it.copy(statusFilter = null) } },
                            label = { Text("All", maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        listOf(
                            DisplayTaskState.COMPLETED,
                            DisplayTaskState.DUE_NOW,
                            DisplayTaskState.OVERDUE,
                            DisplayTaskState.MISSED,
                            DisplayTaskState.SKIPPED
                        ).forEach { st ->
                            FilterChip(
                                selected = filter.statusFilter == st,
                                onClick = {
                                    viewModel.updateFilter {
                                        it.copy(statusFilter = if (it.statusFilter == st) null else st)
                                    }
                                },
                                label = { Text(st.displayName, maxLines = 1) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                SheetGroup("Category") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = filter.categoryFilter == null,
                            onClick = { viewModel.updateFilter { it.copy(categoryFilter = null) } },
                            label = { Text("All", maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        TaskCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = filter.categoryFilter == cat.name,
                                onClick = {
                                    viewModel.updateFilter {
                                        it.copy(categoryFilter = if (it.categoryFilter == cat.name) null else cat.name)
                                    }
                                },
                                label = { Text(cat.displayName, maxLines = 1) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                SheetGroup("Priority") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TaskPriority.entries.forEach { prio ->
                            FilterChip(
                                selected = filter.priorityFilter == prio.name,
                                onClick = {
                                    viewModel.updateFilter {
                                        it.copy(priorityFilter = if (it.priorityFilter == prio.name) null else prio.name)
                                    }
                                },
                                label = { Text(prio.displayName, maxLines = 1) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                        FilterChip(
                            selected = filter.mandatoryOnly,
                            onClick = { viewModel.updateFilter { it.copy(mandatoryOnly = !it.mandatoryOnly) } },
                            label = { Text("Core only", maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        showFilterSheet = false
                        onOpenPlanning()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.EventNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Plan Tomorrow", maxLines = 1)
                }

                Button(
                    onClick = { showFilterSheet = false },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Done", maxLines = 1)
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = DateUtil.epochMillisFor(selectedDate, 720, TimeZone.getTimeZone("UTC"))
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = ms }
                        val iso = DateUtil.formatIso(
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH) + 1,
                            cal.get(Calendar.DAY_OF_MONTH)
                        )
                        viewModel.selectDate(iso)
                    }
                    showDatePicker = false
                }) { Text("Open Date") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showCreateSheet) {
        TaskEditorSheet(
            occurrence = null,
            selectedDate = selectedDate,
            use24Hour = settings.use24HourFormat,
            defaultReminderLead = settings.defaultReminderLeadMinutes,
            onDismiss = { showCreateSheet = false },
            onSaveNew = { def ->
                viewModel.createTask(def, selectedDate)
                showCreateSheet = false
            },
            onSaveEdit = { _, _, _, _, _, _ -> }
        )
    }

    editingOccurrence?.let { occ ->
        TaskEditorSheet(
            occurrence = occ,
            selectedDate = selectedDate,
            use24Hour = settings.use24HourFormat,
            defaultReminderLead = settings.defaultReminderLeadMinutes,
            onDismiss = { editingOccurrence = null },
            onSaveNew = {},
            onSaveEdit = { updated, scope, lead, repeat, mask, active ->
                viewModel.saveTaskEdit(updated, scope, lead, repeat, mask, active)
                editingOccurrence = null
            }
        )
    }

    reschedulingOccurrence?.let { occ ->
        NativeTimePickerDialog(
            title = "Reschedule ${occ.titleSnapshot}",
            initialMinutes = occ.scheduledTimeMinutes ?: nowMin,
            is24Hour = settings.use24HourFormat,
            allowClear = true,
            onDismiss = { reschedulingOccurrence = null },
            onConfirm = { min ->
                val newDeadline = if (min != null && occ.durationMinutes > 0) {
                    (min + occ.durationMinutes).coerceAtMost(1439)
                } else occ.deadlineMinutes
                viewModel.rescheduleOccurrence(occ.occurrenceId, min, newDeadline)
                reschedulingOccurrence = null
            }
        )
    }

    missReasonOccurrence?.let { occ ->
        var reason by remember { mutableStateOf(occ.missedReason ?: "") }
        AlertDialog(
            onDismissRequest = { missReasonOccurrence = null },
            title = { Text("Mark as Missed") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Optionally add a short note for \"${occ.titleSnapshot}\".",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { missReasonOccurrence = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.setOccurrenceStatus(occ, TaskStatus.MISSED, reason.takeIf { it.isNotBlank() })
                    missReasonOccurrence = null
                }) { Text("Save") }
            }
        )
    }

    deletingOccurrence?.let { occ ->
        AlertDialog(
            onDismissRequest = { deletingOccurrence = null },
            title = { Text("Delete \"${occ.titleSnapshot}\"?") },
            text = {
                Text("Remove it just for this day, or remove the recurring task (past history stays safe).")
            },
            dismissButton = {
                TextButton(onClick = { deletingOccurrence = null }) { Text("Cancel") }
            },
            confirmButton = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(onClick = {
                        viewModel.removeOccurrenceOnly(occ)
                        deletingOccurrence = null
                    }) { Text("Today Only", maxLines = 1) }
                    TextButton(onClick = {
                        viewModel.deleteTaskDefinition(occ)
                        deletingOccurrence = null
                    }) { Text("Delete Recurring", color = MaterialTheme.colorScheme.error, maxLines = 1) }
                }
            }
        )
    }
}

@Composable
private fun QuietStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun SheetGroup(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()
    }
}

@Composable
private fun SheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
