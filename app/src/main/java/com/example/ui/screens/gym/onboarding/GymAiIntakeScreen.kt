package com.example.ui.screens.gym.onboarding

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.EquipmentType
import com.example.data.ai.ExperienceLevel
import com.example.data.ai.WorkoutGoal
import com.example.data.ai.WorkoutIntakeInput
import com.example.ui.viewmodel.GymOnboardingUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GymAiIntakeScreen(
    uiState: GymOnboardingUiState,
    onBack: () -> Unit,
    onUpdateIntake: ((WorkoutIntakeInput) -> WorkoutIntakeInput) -> Unit,
    onGenerate: () -> Unit
) {
    BackHandler(enabled = !uiState.isGenerating, onBack = onBack)
    val intake = uiState.intake
    var heightText by remember(intake.heightCm) { mutableStateOf(intake.heightCm.toString()) }
    var weightText by remember {
        mutableStateOf(
            if (intake.weightKg % 1.0 == 0.0) intake.weightKg.toInt().toString()
            else intake.weightKg.toString()
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = {
                    Column {
                        Text("Build My Plan", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = if (uiState.isRemoteAiConfigured) "AI draft • Review before saving" else "Offline template generator",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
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
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = onGenerate,
                        enabled = !uiState.isGenerating,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("gym_ai_generate_button")
                    ) {
                        if (uiState.isGenerating) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generating Draft...", maxLines = 1)
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (uiState.isRemoteAiConfigured) "Generate 7-Day Draft" else "Generate Offline Draft",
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
                            "AI creates a draft only. You review and edit every day before anything is saved to Room."
                        } else {
                            "No AI proxy configured — uses a deterministic offline template tailored to your goal, schedule, and equipment."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            uiState.errorMessage?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            IntakeGroup("BODY METRICS") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { raw ->
                            heightText = raw.filter(Char::isDigit).take(3)
                            heightText.toIntOrNull()?.let { cm ->
                                onUpdateIntake { it.copy(heightCm = cm) }
                            }
                        },
                        label = { Text("Height (cm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '.' }.take(5)
                            weightText = clean
                            clean.toDoubleOrNull()?.let { kg ->
                                onUpdateIntake { it.copy(weightKg = kg) }
                            }
                        },
                        label = { Text("Weight (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            IntakeGroup("PRIMARY GOAL") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        WorkoutGoal.FAT_LOSS,
                        WorkoutGoal.MUSCLE_GAIN,
                        WorkoutGoal.RECOMPOSITION,
                        WorkoutGoal.MAINTENANCE
                    ).forEach { goal ->
                        FilterChip(
                            selected = intake.goal == goal,
                            onClick = { onUpdateIntake { it.copy(goal = goal) } },
                            label = { Text(goal.displayName, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            IntakeGroup("EXPERIENCE LEVEL") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ExperienceLevel.entries.forEachIndexed { idx, level ->
                        SegmentedButton(
                            selected = intake.experienceLevel == level,
                            onClick = { onUpdateIntake { it.copy(experienceLevel = level) } },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = ExperienceLevel.entries.size),
                            label = { Text(level.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            IntakeGroup("TRAINING DAYS PER WEEK") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val options = listOf(3, 4, 5)
                    options.forEachIndexed { idx, days ->
                        SegmentedButton(
                            selected = intake.daysPerWeek == days,
                            onClick = { onUpdateIntake { it.copy(daysPerWeek = days) } },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size),
                            label = { Text("$days days", maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            IntakeGroup("EQUIPMENT") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EquipmentType.entries.forEach { eq ->
                        FilterChip(
                            selected = intake.equipment == eq,
                            onClick = { onUpdateIntake { it.copy(equipment = eq) } },
                            label = { Text(eq.displayName, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            IntakeGroup("INJURY OR LIMITATION NOTES (OPTIONAL)") {
                OutlinedTextField(
                    value = intake.injuryNotes,
                    onValueChange = { note -> onUpdateIntake { it.copy(injuryNotes = note.take(240)) } },
                    placeholder = { Text("e.g., avoid deep overhead pressing, sensitive lower back") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun IntakeGroup(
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
