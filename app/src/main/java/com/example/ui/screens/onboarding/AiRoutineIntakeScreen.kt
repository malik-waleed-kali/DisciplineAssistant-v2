package com.example.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.IntakeRole
import com.example.data.ai.RoutineIntakeRequest
import com.example.data.ai.RoutineTimeUtils
import com.example.domain.DateUtil
import com.example.ui.components.NativeTimePickerDialog
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.OnboardingUiState

private enum class IntakeTimeField(val label: String) {
    WAKE("Wake Up Time"),
    SLEEP("Sleep Time"),
    BUSY_START("School / Work Start"),
    BUSY_END("School / Work End"),
    GYM("Preferred Gym Time")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiRoutineIntakeScreen(
    uiState: OnboardingUiState,
    use24Hour: Boolean,
    onBack: () -> Unit,
    onUpdateIntake: ((RoutineIntakeRequest) -> RoutineIntakeRequest) -> Unit,
    onGenerate: () -> Unit
) {
    BackHandler(enabled = !uiState.isGenerating, onBack = onBack)
    val intake = uiState.intake
    var editingTimeField by remember { mutableStateOf<IntakeTimeField?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Column {
                        Text("Build Your Routine", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = if (uiState.isRemoteAiConfigured) "AI draft • Review before applying" else "Offline draft generator active",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !uiState.isGenerating) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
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
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = onGenerate,
                        enabled = !uiState.isGenerating,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("ai_intake_generate_button")
                    ) {
                        if (uiState.isGenerating) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Building Draft...", maxLines = 1)
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (uiState.isRemoteAiConfigured) "Generate Draft Routine" else "Generate Offline Draft",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Mode transparency banner
            Surface(
                color = if (uiState.isRemoteAiConfigured) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.isRemoteAiConfigured) Icons.Outlined.AutoAwesome else Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = if (uiState.isRemoteAiConfigured) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (uiState.isRemoteAiConfigured) {
                            "AI generates a structured draft only. If offline or invalid, the app automatically falls back to its deterministic offline generator."
                        } else {
                            "No AI proxy configured — your routine will be generated deterministically offline. You can review and edit every task next."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Role selector
            IntakeSection("DAILY FOCUS") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IntakeRole.entries.forEach { role ->
                        FilterChip(
                            selected = intake.role == role,
                            onClick = { onUpdateIntake { it.copy(role = role) } },
                            label = { Text(role.displayName, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            // Sleep / Wake Window
            IntakeSection("WAKE & SLEEP WINDOW") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TimePickerCard(
                        label = "Wake Up",
                        hhmm = intake.wakeTime,
                        use24Hour = use24Hour,
                        modifier = Modifier.weight(1f),
                        onClick = { editingTimeField = IntakeTimeField.WAKE }
                    )
                    TimePickerCard(
                        label = "Sleep",
                        hhmm = intake.sleepTime,
                        use24Hour = use24Hour,
                        modifier = Modifier.weight(1f),
                        onClick = { editingTimeField = IntakeTimeField.SLEEP }
                    )
                }
            }

            // Busy block
            IntakeSection("SCHOOL / WORK HOURS (OPTIONAL)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TimePickerCard(
                        label = "Starts",
                        hhmm = intake.scheduleBlockStart,
                        use24Hour = use24Hour,
                        modifier = Modifier.weight(1f),
                        onClick = { editingTimeField = IntakeTimeField.BUSY_START }
                    )
                    TimePickerCard(
                        label = "Ends",
                        hhmm = intake.scheduleBlockEnd,
                        use24Hour = use24Hour,
                        modifier = Modifier.weight(1f),
                        onClick = { editingTimeField = IntakeTimeField.BUSY_END }
                    )
                }
            }

            // Core Habits toggles
            IntakeSection("CORE PILLARS") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        IntakeToggleRow(
                            title = "Include 5 daily prayers",
                            subtitle = "Preserves Fajr, Zuhr, Asr, Maghrib & Isha sync",
                            checked = intake.includeFivePrayers,
                            onChange = { v -> onUpdateIntake { it.copy(includeFivePrayers = v) } }
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        IntakeToggleRow(
                            title = "Include Tahajjud",
                            subtitle = "Optional early morning prayer block",
                            checked = intake.includeTahajjud,
                            onChange = { v -> onUpdateIntake { it.copy(includeTahajjud = v) } }
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        IntakeToggleRow(
                            title = "Include Quran recitation",
                            subtitle = "Morning reflection & recitation block",
                            checked = intake.includeQuran,
                            onChange = { v -> onUpdateIntake { it.copy(includeQuran = v) } }
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        IntakeToggleRow(
                            title = "Include Gym workout",
                            subtitle = "Links directly with your 7-day training split",
                            checked = intake.includeGym,
                            onChange = { v -> onUpdateIntake { it.copy(includeGym = v) } }
                        )
                    }
                }
                AnimatedVisibility(visible = intake.includeGym) {
                    TimePickerCard(
                        label = "Preferred Gym Time",
                        hhmm = intake.gymTime,
                        use24Hour = use24Hour,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { editingTimeField = IntakeTimeField.GYM }
                    )
                }
            }

            // Daily Focus duration
            IntakeSection("DAILY FOCUS / STUDY BLOCK") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(0 to "Skip", 25 to "25m", 45 to "45m", 60 to "60m", 90 to "90m").forEach { (mins, label) ->
                        FilterChip(
                            selected = intake.focusMinutes == mins,
                            onClick = { onUpdateIntake { it.copy(focusMinutes = mins) } },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            // Hydration & Protein targets
            IntakeSection("NUTRITION TARGETS") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = intake.waterTargetMl.toString(),
                        onValueChange = { raw ->
                            val parsed = raw.filter(Char::isDigit).toIntOrNull() ?: 2500
                            onUpdateIntake { it.copy(waterTargetMl = parsed.coerceIn(0, 10000)) }
                        },
                        label = { Text("Water (ml)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = intake.proteinTargetGrams.toString(),
                        onValueChange = { raw ->
                            val parsed = raw.filter(Char::isDigit).toIntOrNull() ?: 120
                            onUpdateIntake { it.copy(proteinTargetGrams = parsed.coerceIn(0, 400)) }
                        },
                        label = { Text("Protein (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Extra goals note
            IntakeSection("GOALS OR PREFERENCES (OPTIONAL)") {
                OutlinedTextField(
                    value = intake.goalsNote,
                    onValueChange = { note -> onUpdateIntake { it.copy(goalsNote = note.take(240)) } },
                    placeholder = { Text("e.g., exam prep, lean bulk, calmer evenings") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    editingTimeField?.let { field ->
        val currentMinutes = when (field) {
            IntakeTimeField.WAKE -> RoutineTimeUtils.parseToMinutes(intake.wakeTime) ?: 300
            IntakeTimeField.SLEEP -> RoutineTimeUtils.parseToMinutes(intake.sleepTime) ?: 1320
            IntakeTimeField.BUSY_START -> RoutineTimeUtils.parseToMinutes(intake.scheduleBlockStart) ?: 480
            IntakeTimeField.BUSY_END -> RoutineTimeUtils.parseToMinutes(intake.scheduleBlockEnd) ?: 810
            IntakeTimeField.GYM -> RoutineTimeUtils.parseToMinutes(intake.gymTime) ?: 1080
        }
        val allowClear = field == IntakeTimeField.BUSY_START || field == IntakeTimeField.BUSY_END
        NativeTimePickerDialog(
            title = field.label,
            initialMinutes = currentMinutes,
            is24Hour = use24Hour,
            allowClear = allowClear,
            onDismiss = { editingTimeField = null },
            onConfirm = { picked ->
                val formatted = RoutineTimeUtils.formatMinutes(picked)
                onUpdateIntake { current ->
                    when (field) {
                        IntakeTimeField.WAKE -> current.copy(wakeTime = formatted ?: current.wakeTime)
                        IntakeTimeField.SLEEP -> current.copy(sleepTime = formatted ?: current.sleepTime)
                        IntakeTimeField.BUSY_START -> current.copy(scheduleBlockStart = formatted)
                        IntakeTimeField.BUSY_END -> current.copy(scheduleBlockEnd = formatted)
                        IntakeTimeField.GYM -> current.copy(gymTime = formatted ?: current.gymTime)
                    }
                }
                editingTimeField = null
            }
        )
    }
}

@Composable
private fun IntakeSection(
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
private fun TimePickerCard(
    label: String,
    hhmm: String?,
    use24Hour: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val minutes = RoutineTimeUtils.parseToMinutes(hhmm)
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (minutes != null) DateUtil.formatTime(minutes, use24Hour) else "Flexible",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun IntakeToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Switch) { onChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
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
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
