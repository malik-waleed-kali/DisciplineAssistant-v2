package com.example

import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.navigation.BottomTab
import com.example.ui.navigation.Routes
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.GymScreen
import com.example.ui.screens.HabitsScreen
import com.example.ui.screens.habits.HabitDesignerScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.onboarding.OnboardingNavGraph
import com.example.ui.screens.PlanningScreen
import com.example.ui.screens.PrayersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.DisciplineTheme
import com.example.ui.viewmodel.DisciplineViewModel
import com.example.ui.viewmodel.FitnessViewModel
import com.example.ui.viewmodel.FocusViewModel
import com.example.ui.viewmodel.GymOnboardingViewModel
import com.example.ui.viewmodel.HabitDesignerViewModel
import com.example.ui.viewmodel.OnboardingViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val navTarget = intent?.getStringExtra("nav_target")
        val app = application as DisciplineApplication

        setContent {
            val mainVm: DisciplineViewModel = viewModel(factory = DisciplineViewModel.factory(app.repository))
            val fitnessVm: FitnessViewModel = viewModel(factory = FitnessViewModel.factory(app.repository))
            val focusVm: FocusViewModel = viewModel(factory = FocusViewModel.factory(app.repository))
            val habitDesignerVm: HabitDesignerViewModel = viewModel(
                factory = HabitDesignerViewModel.factory(app.habitDesignerRepository)
            )
            val onboardingVm: OnboardingViewModel = viewModel(
                factory = OnboardingViewModel.factory(
                    app.onboardingApplyRepository,
                    app.routineGeneratorService
                )
            )
            val gymOnboardingVm: GymOnboardingViewModel = viewModel(
                factory = GymOnboardingViewModel.factory(
                    app.gymOnboardingRepository,
                    app.workoutPlanGeneratorService
                )
            )
            val settings by mainVm.settings.collectAsState()

            DisciplineTheme(themeMode = settings.themeMode) {
                var unlocked by remember { mutableStateOf(false) }
                val context = LocalContext.current
                val km = remember { context.getSystemService(KeyguardManager::class.java) }
                val lockLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { res ->
                    if (res.resultCode == RESULT_OK) unlocked = true
                }

                val needsLock = settings.appLockEnabled && !unlocked && km?.isKeyguardSecure == true
                if (needsLock) {
                    LaunchedEffect(Unit) {
                        @Suppress("DEPRECATION")
                        val authIntent: Intent? = km?.createConfirmDeviceCredentialIntent(
                            "Personal Discipline Assistant",
                            "Unlock to view your routine and reflections"
                        )
                        if (authIntent != null) lockLauncher.launch(authIntent) else unlocked = true
                    }
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Button(onClick = {
                            @Suppress("DEPRECATION")
                            val authIntent = km?.createConfirmDeviceCredentialIntent(
                                "Personal Discipline Assistant",
                                "Unlock to view your routine"
                            )
                            if (authIntent != null) lockLauncher.launch(authIntent) else unlocked = true
                        }) {
                            Text("Unlock App")
                        }
                    }
                } else {
                    DisciplineAppRoot(
                        mainVm = mainVm,
                        fitnessVm = fitnessVm,
                        focusVm = focusVm,
                        habitDesignerVm = habitDesignerVm,
                        onboardingVm = onboardingVm,
                        gymOnboardingVm = gymOnboardingVm,
                        initialNavTarget = navTarget
                    )
                }
            }
        }
    }
}

@Composable
private fun DisciplineAppRoot(
    mainVm: DisciplineViewModel,
    fitnessVm: FitnessViewModel,
    focusVm: FocusViewModel,
    habitDesignerVm: HabitDesignerViewModel,
    onboardingVm: OnboardingViewModel,
    gymOnboardingVm: GymOnboardingViewModel,
    initialNavTarget: String?
) {
    val settings by mainVm.settings.collectAsState()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        mainVm.undoEvents.collect { event ->
            val res = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                scope.launch { event.undoAction() }
            }
        }
    }

    LaunchedEffect(Unit) {
        mainVm.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    if (!settings.onboardingCompleted) {
        OnboardingNavGraph(
            viewModel = onboardingVm,
            use24Hour = settings.use24HourFormat
        )
        return
    }

    LaunchedEffect(initialNavTarget) {
        when (initialNavTarget) {
            "prayers" -> navController.navigate(BottomTab.PRAYERS.route) { launchSingleTop = true }
            "gym" -> navController.navigate(BottomTab.GYM.route) { launchSingleTop = true }
            "insights" -> navController.navigate(BottomTab.INSIGHTS.route) { launchSingleTop = true }
            "calendar" -> navController.navigate(BottomTab.CALENDAR.route) { launchSingleTop = true }
            "habits" -> navController.navigate(Routes.HABIT_DESIGNER) { launchSingleTop = true }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val bottomRoutes = remember { BottomTab.entries.map { it.route }.toSet() }
    val showBottomBar = currentRoute in bottomRoutes

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    modifier = Modifier.windowInsetsPadding(
                        WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                    ),
                    tonalElevation = 1.dp
                ) {
                    BottomTab.entries.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(tab.route) {
                                        popUpTo(BottomTab.TODAY.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    tab.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("nav_tab_${tab.route}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomTab.TODAY.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(BottomTab.TODAY.route) {
                TodayScreen(
                    viewModel = mainVm,
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenFocus = { occ ->
                        focusVm.selectTask(occ)
                        navController.navigate(Routes.FOCUS)
                    },
                    onOpenPlanning = { navController.navigate(Routes.PLANNING) },
                    onOpenGym = {
                        navController.navigate(BottomTab.GYM.route) {
                            popUpTo(BottomTab.TODAY.route) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                    onOpenPrayers = {
                        navController.navigate(BottomTab.PRAYERS.route) {
                            popUpTo(BottomTab.TODAY.route) { saveState = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(BottomTab.PRAYERS.route) {
                PrayersScreen(viewModel = mainVm)
            }
            composable(BottomTab.GYM.route) {
                GymScreen(
                    fitnessViewModel = fitnessVm,
                    gymOnboardingViewModel = gymOnboardingVm
                )
            }
            composable(BottomTab.INSIGHTS.route) {
                InsightsScreen(
                    viewModel = mainVm,
                    onOpenHabits = { navController.navigate(Routes.HABITS) },
                    onOpenHabitDesigner = { navController.navigate(Routes.HABIT_DESIGNER) },
                    onOpenFocus = {
                        focusVm.selectTask(null)
                        navController.navigate(Routes.FOCUS)
                    }
                )
            }
            composable(BottomTab.CALENDAR.route) {
                CalendarScreen(
                    viewModel = mainVm,
                    onOpenDateInToday = { dateIso ->
                        mainVm.selectDate(dateIso)
                        navController.navigate(BottomTab.TODAY.route) {
                            popUpTo(BottomTab.TODAY.route) { saveState = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    viewModel = mainVm,
                    onBack = { navController.popBackStack() },
                    onOpenHabitDesigner = { navController.navigate(Routes.HABIT_DESIGNER) }
                )
            }
            composable(Routes.FOCUS) {
                FocusScreen(
                    focusViewModel = focusVm,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.HABITS) {
                HabitsScreen(
                    viewModel = mainVm,
                    onBack = { navController.popBackStack() },
                    onOpenHabitDesigner = { navController.navigate(Routes.HABIT_DESIGNER) }
                )
            }
            composable(Routes.HABIT_DESIGNER) {
                HabitDesignerScreen(
                    viewModel = habitDesignerVm,
                    onBack = { navController.popBackStack() },
                    onOpenPrayers = {
                        navController.navigate(BottomTab.PRAYERS.route) {
                            popUpTo(BottomTab.TODAY.route) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                    onOpenGym = {
                        navController.navigate(BottomTab.GYM.route) {
                            popUpTo(BottomTab.TODAY.route) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                    use24Hour = settings.use24HourFormat
                )
            }
            composable(Routes.PLANNING) {
                PlanningScreen(
                    viewModel = mainVm,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
