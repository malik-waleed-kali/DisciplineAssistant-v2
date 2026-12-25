package com.example.ui.screens.habits

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.HabitDefinitionEntity
import com.example.data.model.CustomHabitInput
import com.example.data.model.HabitCategory
import com.example.data.model.HabitFrequency
import com.example.data.model.HabitTimeBlock
import com.example.data.model.HabitTrackingType
import com.example.domain.DateUtil
import com.example.ui.components.AVAILABLE_TASK_ICONS
import com.example.ui.components.NativeTimePickerDialog
import com.example.ui.components.iconForName
import com.example.ui.theme.MonoFontFamily

private val QUICK_UNITS = listOf("mins", "pages", "ml", "g", "reps", "km")
private val WEEKDAY_LABELS = listOf("M", "T", "W", "T", "F", "S", "S")
private val WEEKDAY_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomHabitSheet(
    existing: HabitDefinitionEntity?,
    use24Hour: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (CustomHabitInput) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var note by remember(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
    var category by remember(existing?.id) {
        mutableStateOf(HabitCategory.entries.firstOrNull { it.name == existing?.category } ?: HabitCategory.CUSTOM)
    }
    var icon by remember(existing?.id) { mutableStateOf(existing?.iconName ?: category.iconName) }
    var timeBlock by remember(existing?.id) {
        mutableStateOf(HabitTimeBlock.entries.firstOrNull { it.name == existing?.timeBlock } ?: HabitTimeBlock.ANYTIME)
    }
    var frequency by remember(existing?.id) {
        mutableStateOf(HabitFrequency.entries.firstOrNull { it.name == existing?.frequencyType } ?: HabitFrequency.DAILY)
    }
    var selectedDays by remember(existing?.id) {
        val mask = existing?.repeatDaysMask ?: 0b1111111
        mutableStateOf((0..6).filter { (mask and (1 shl it)) != 0 }.toSet())
    }
    var weeklyTarget by remember(existing?.id) {
        mutableIntStateOf((existing?.weeklyTarget ?: 3).coerceIn(1, 7))
    }
    var trackingType by remember(existing?.id) {
        mutableStateOf(HabitTrackingType.entries.firstOrNull { it.name == existing?.trackingType } ?: HabitTrackingType.CHECK_OFF)
    }
    var targetValueText by remember(existing?.id) {
        val initial = existing?.targetValue
        mutableStateOf(
            when {
                initial == null || initial <= 0.0 -> ""
                initial % 1.0 == 0.0 -> initial.toLong().toString()
                else -> initial.toString()
            }
        )
    }
    var targetUnit by remember(existing?.id) { mutableStateOf(existing?.targetUnit.orEmpty()) }
    var startTimeMinutes by remember(existing?.id) { mutableStateOf(existing?.startTimeMinutes) }
    var reminderEnabled by remember(existing?.id) { mutableStateOf(existing?.reminderEnabled ?: false) }
    var reminderTimeMinutes by remember(existing?.id) { mutableStateOf(existing?.reminderTimeMinutes) }
    var isMandatory by remember(existing?.id) { mutableStateOf(existing?.isMandatory ?: false) }
    var showInToday by remember(existing?.id) { mutableStateOf(existing?.showInToday ?: true) }

    var showStartPicker by remember { mutableStateOf(false) }
    var showReminderPicker by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Sheet Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp),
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
                        imageVector = iconForName(icon),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (existing == null) "Create Custom Habit" else "Edit Custom Habit",
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Offline-first • Saved directly to your routine",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Scrollable guided form body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. Name & Note
                SectionBlock("BASICS") {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it.take(80)
                            if (formError != null) formError = null
                        },
                        label = { Text("Habit name") },
                        placeholder = { Text("e.g., Read 15 pages, Evening walk") },
                        supportingText = {
                            Text("${name.trim().length}/80 characters")
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(200) },
                        label = { Text("Short note (optional)") },
                        placeholder = { Text("Why this habit matters or how to do it") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 2. Category
                SectionBlock("CATEGORY") {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HabitCategory.entries.forEach { cat ->
                            val selected = category == cat
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    category = cat
                                    if (existing == null) icon = cat.iconName
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = iconForName(cat.iconName),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(cat.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                // 3. Icon Selector Grid (48dp touch targets)
                SectionBlock("ICON") {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AVAILABLE_TASK_ICONS.forEach { iconName ->
                            val selected = icon == iconName
                            Surface(
                                onClick = { icon = iconName },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                else null,
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics {
                                        contentDescription = iconName.replace('_', ' ')
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = iconForName(iconName),
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Time Block Selector
                SectionBlock("TIME BLOCK") {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HabitTimeBlock.entries.forEach { block ->
                            FilterChip(
                                selected = timeBlock == block,
                                onClick = { timeBlock = block },
                                label = { Text(block.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                // 5. Frequency Selector
                SectionBlock("FREQUENCY") {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val labels = listOf("Daily", "Weekdays", "Per week")
                        HabitFrequency.entries.forEachIndexed { idx, freq ->
                            SegmentedButton(
                                selected = frequency == freq,
                                onClick = {
                                    frequency = freq
                                    if (formError != null) formError = null
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = HabitFrequency.entries.size),
                                label = {
                                    Text(
                                        labels[idx],
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = frequency == HabitFrequency.SPECIFIC_WEEKDAYS,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Choose repeat days (${selectedDays.size} selected)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WEEKDAY_LABELS.forEachIndexed { index, label ->
                                    val isSelected = index in selectedDays
                                    Surface(
                                        onClick = {
                                            selectedDays = if (isSelected) selectedDays - index else selectedDays + index
                                            if (formError != null) formError = null
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .semantics {
                                                contentDescription = WEEKDAY_NAMES[index]
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = frequency == HabitFrequency.TIMES_PER_WEEK,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$weeklyTarget ${if (weeklyTarget == 1) "time" else "times"} per week",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Flexible check-ins any day",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalIconButton(
                                        onClick = { weeklyTarget = (weeklyTarget - 1).coerceAtLeast(1) },
                                        enabled = weeklyTarget > 1,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Outlined.Remove, contentDescription = "Decrease weekly target")
                                    }
                                    Text(
                                        text = "$weeklyTarget",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    FilledTonalIconButton(
                                        onClick = { weeklyTarget = (weeklyTarget + 1).coerceAtMost(7) },
                                        enabled = weeklyTarget < 7,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = "Increase weekly target")
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. Tracking Type: Check-off vs Numeric Target
                SectionBlock("TRACKING TYPE") {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        HabitTrackingType.entries.forEachIndexed { idx, type ->
                            SegmentedButton(
                                selected = trackingType == type,
                                onClick = {
                                    trackingType = type
                                    if (formError != null) formError = null
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = HabitTrackingType.entries.size),
                                label = {
                                    Text(
                                        if (type == HabitTrackingType.CHECK_OFF) "Check-off" else "Numeric Target",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = trackingType == HabitTrackingType.NUMERIC_TARGET,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = targetValueText,
                                    onValueChange = { raw ->
                                        val cleaned = raw.filter { it.isDigit() || it == '.' }
                                        val firstDot = cleaned.indexOf('.')
                                        targetValueText = if (firstDot >= 0) {
                                            cleaned.substring(0, firstDot + 1) +
                                                cleaned.substring(firstDot + 1).replace(".", "")
                                        } else {
                                            cleaned
                                        }.take(10)
                                        if (formError != null) formError = null
                                    },
                                    label = { Text("Target") },
                                    placeholder = { Text("e.g., 30") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = targetUnit,
                                    onValueChange = {
                                        targetUnit = it.take(12)
                                        if (formError != null) formError = null
                                    },
                                    label = { Text("Unit") },
                                    placeholder = { Text("mins, ml...") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                QUICK_UNITS.forEach { suggestion ->
                                    FilterChip(
                                        selected = targetUnit.equals(suggestion, ignoreCase = true),
                                        onClick = { targetUnit = suggestion },
                                        label = { Text(suggestion, maxLines = 1) },
                                        modifier = Modifier.heightIn(min = 40.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 7. Schedule & Reminder
                SectionBlock("SCHEDULE & REMINDER") {
                    OutlinedButton(
                        onClick = { showStartPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = startTimeMinutes?.let { "Start Time: ${DateUtil.formatTime(it, use24Hour)}" }
                                ?: "Add Optional Start Time",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (showInToday) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Reminders follow your global Task Reminders setting while shown in Today.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else {
                        HabitToggleRow(
                            title = "Daily reminder",
                            subtitle = "Notify when it's time to check in",
                            checked = reminderEnabled,
                            onCheckedChange = { enabled ->
                                reminderEnabled = enabled
                                if (enabled && reminderTimeMinutes == null) {
                                    reminderTimeMinutes = startTimeMinutes ?: 480
                                }
                            }
                        )
                        AnimatedVisibility(visible = reminderEnabled) {
                            OutlinedButton(
                                onClick = { showReminderPicker = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = reminderTimeMinutes?.let { "Reminder at ${DateUtil.formatTime(it, use24Hour)}" }
                                        ?: "Choose Reminder Time",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 8. Options
                SectionBlock("OPTIONS") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            HabitToggleRow(
                                title = "Mandatory habit",
                                subtitle = "Mark as a core daily essential",
                                checked = isMandatory,
                                onCheckedChange = { isMandatory = it },
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                            HabitToggleRow(
                                title = "Show in Today screen",
                                subtitle = "Creates a linked task in your daily routine",
                                leadingIcon = Icons.Outlined.Today,
                                checked = showInToday,
                                onCheckedChange = { showInToday = it },
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = formError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = formError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
            }

            // Sticky footer actions
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                        .weight(0.8f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Cancel", maxLines = 1)
                }
                Button(
                    onClick = {
                        val input = CustomHabitInput(
                            id = existing?.id,
                            name = name,
                            note = note,
                            category = category,
                            iconName = icon,
                            timeBlock = timeBlock,
                            frequency = frequency,
                            selectedWeekdays = selectedDays,
                            weeklyTarget = if (frequency == HabitFrequency.TIMES_PER_WEEK) weeklyTarget else 0,
                            trackingType = trackingType,
                            targetValue = if (trackingType == HabitTrackingType.NUMERIC_TARGET) targetValueText.toDoubleOrNull() else null,
                            targetUnit = if (trackingType == HabitTrackingType.NUMERIC_TARGET) targetUnit.trim() else "",
                            startTimeMinutes = startTimeMinutes,
                            reminderEnabled = if (showInToday) false else reminderEnabled,
                            reminderTimeMinutes = if (showInToday) null else reminderTimeMinutes,
                            isMandatory = isMandatory,
                            showInToday = showInToday
                        )
                        val validation = input.validationError()
                        formError = validation
                        if (validation == null) {
                            onSave(input)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (existing == null) "Save Habit" else "Update Habit",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (showStartPicker) {
        NativeTimePickerDialog(
            title = "Start Time",
            initialMinutes = startTimeMinutes,
            is24Hour = use24Hour,
            allowClear = true,
            onDismiss = { showStartPicker = false },
            onConfirm = { picked ->
                startTimeMinutes = picked
                showStartPicker = false
            }
        )
    }

    if (showReminderPicker) {
        NativeTimePickerDialog(
            title = "Reminder Time",
            initialMinutes = reminderTimeMinutes ?: startTimeMinutes ?: 480,
            is24Hour = use24Hour,
            allowClear = true,
            onDismiss = { showReminderPicker = false },
            onConfirm = { picked ->
                reminderTimeMinutes = picked
                if (picked == null) reminderEnabled = false
                showReminderPicker = false
            }
        )
    }
}

@Composable
private fun SectionBlock(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )
        content()
    }
}

@Composable
private fun HabitToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
