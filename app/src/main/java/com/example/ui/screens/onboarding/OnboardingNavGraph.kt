package com.example.ui.screens.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.viewmodel.OnboardingViewModel

object OnboardingRoutes {
    const val CHOICE = "onboarding_choice"
    const val AI_INTAKE = "onboarding_ai_intake"
    const val VERIFICATION = "onboarding_verification"
}

@Composable
fun OnboardingNavGraph(
    viewModel: OnboardingViewModel,
    use24Hour: Boolean = false
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsState()

    NavHost(
        navController = navController,
        startDestination = OnboardingRoutes.CHOICE,
        modifier = Modifier.fillMaxSize()
    ) {
        composable(OnboardingRoutes.CHOICE) {
            OnboardingChoiceScreen(
                userName = uiState.userName,
                isRemoteAiConfigured = uiState.isRemoteAiConfigured,
                onNameChange = viewModel::updateUserName,
                onUseDefault = {
                    viewModel.loadDefault26Draft()
                    navController.navigate(OnboardingRoutes.VERIFICATION)
                },
                onBuildWithAi = {
                    navController.navigate(OnboardingRoutes.AI_INTAKE)
                },
                onStartLight = {
                    viewModel.loadStarterLightDraft()
                    navController.navigate(OnboardingRoutes.VERIFICATION)
                }
            )
        }

        composable(OnboardingRoutes.AI_INTAKE) {
            AiRoutineIntakeScreen(
                uiState = uiState,
                use24Hour = use24Hour,
                onBack = { navController.popBackStack() },
                onUpdateIntake = viewModel::updateIntake,
                onGenerate = {
                    viewModel.generateAiDraft {
                        navController.navigate(OnboardingRoutes.VERIFICATION)
                    }
                }
            )
        }

        composable(OnboardingRoutes.VERIFICATION) {
            RoutineVerificationScreen(
                uiState = uiState,
                use24Hour = use24Hour,
                onBack = { navController.popBackStack() },
                onToggleTask = viewModel::toggleTaskEnabled,
                onUpdateTime = viewModel::updateTaskTime,
                onUpdateSection = viewModel::updateTaskSection,
                onUpdateReminderLead = viewModel::updateTaskReminderLead,
                onEditTask = viewModel::updateTaskTitleAndDuration,
                onAddTask = viewModel::addCustomDraftTask,
                onClearError = viewModel::clearError,
                onApply = { viewModel.applyCurrentDraft() }
            )
        }
    }
}

@Composable
fun OnboardingChoiceScreen(
    userName: String,
    isRemoteAiConfigured: Boolean,
    onNameChange: (String) -> Unit,
    onUseDefault: () -> Unit,
    onBuildWithAi: () -> Unit,
    onStartLight: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 210.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.hero_dawn_banner_1798045653918),
                contentDescription = "Calm dawn horizon banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x330B1424), Color(0xDD0F1F38))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = Color(0x332BB3A9),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "OFFLINE-FIRST • PRIVATE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFBFF0EA),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        maxLines = 1
                    )
                }
                Text(
                    text = "Personal Discipline Assistant",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = "Choose how you'd like to set up your daily routine. You review every task before anything is saved.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD6E4F0)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = userName,
                onValueChange = { onNameChange(it.take(50)) },
                label = { Text("Your name (optional)") },
                placeholder = { Text("e.g., Waleed") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_name_input")
            )

            Text(
                text = "Choose your starting setup",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )

            ChoiceOptionCard(
                icon = Icons.Outlined.Checklist,
                badge = "Recommended",
                title = "Use Default Routine",
                subtitle = "Preview the full 26-task 4-section routine with prayers and gym sync. Edit times or reminders before applying.",
                highlighted = true,
                testTag = "onboarding_choice_default",
                onClick = onUseDefault
            )

            ChoiceOptionCard(
                icon = Icons.Outlined.AutoAwesome,
                badge = if (isRemoteAiConfigured) "AI + Verification" else "Offline Draft Available",
                title = "Build with AI",
                subtitle = "Answer a few quick questions to generate a structured routine draft, then review and edit every task before saving.",
                highlighted = false,
                testTag = "onboarding_choice_ai",
                onClick = onBuildWithAi
            )

            ChoiceOptionCard(
                icon = Icons.Outlined.Spa,
                badge = "5 Essentials",
                title = "Start Custom / Light",
                subtitle = "Begin with a calm 5-task starter (Wake Up, Fajr, Hydration, 15m Focus, Sleep) and expand anytime.",
                highlighted = false,
                testTag = "onboarding_choice_light",
                onClick = onStartLight
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Nothing is written to your database until you confirm on the review screen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChoiceOptionCard(
    icon: ImageVector,
    badge: String,
    title: String,
    subtitle: String,
    highlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
        tonalElevation = if (highlighted) 2.dp else 1.dp,
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (highlighted) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Surface(
                    color = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (highlighted) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
