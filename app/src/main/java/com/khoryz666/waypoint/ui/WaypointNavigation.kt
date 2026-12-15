package com.khoryz666.waypoint.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.PendingRoute
import com.khoryz666.waypoint.data.Settings
import com.khoryz666.waypoint.timer.Destination
import com.khoryz666.waypoint.ui.backup.BackupScreen
import com.khoryz666.waypoint.ui.care.DataManageScreen
import com.khoryz666.waypoint.ui.care.HardDayScreen
import com.khoryz666.waypoint.ui.care.NudgesScreen
import com.khoryz666.waypoint.ui.care.PauseScreen
import com.khoryz666.waypoint.ui.care.PrivacyScreen
import com.khoryz666.waypoint.ui.coach.CoachScreen
import com.khoryz666.waypoint.ui.coach.CoachViewModel
import com.khoryz666.waypoint.ui.design.BackIcon
import com.khoryz666.waypoint.ui.design.NavCoachIcon
import com.khoryz666.waypoint.ui.design.NavLifeIcon
import com.khoryz666.waypoint.ui.design.NavLogIcon
import com.khoryz666.waypoint.ui.design.NavRouteIcon
import com.khoryz666.waypoint.ui.design.NavTodayIcon
import com.khoryz666.waypoint.ui.focus.FocusScreen
import com.khoryz666.waypoint.ui.focus.FocusViewModel
import com.khoryz666.waypoint.ui.goals.FindGoalScreen
import com.khoryz666.waypoint.ui.goals.FirstStepsScreen
import com.khoryz666.waypoint.ui.goals.ProofScreen
import com.khoryz666.waypoint.ui.goals.RouteScreen
import com.khoryz666.waypoint.ui.goals.WelcomeScreen
import com.khoryz666.waypoint.ui.life.LifeScreen
import com.khoryz666.waypoint.ui.life.LifeViewModel
import com.khoryz666.waypoint.ui.life.SleepHistoryScreen
import com.khoryz666.waypoint.ui.life.SleepHistoryViewModel
import com.khoryz666.waypoint.ui.life.SpendingHistoryScreen
import com.khoryz666.waypoint.ui.life.SpendingHistoryViewModel
import com.khoryz666.waypoint.ui.log.LogScreen
import com.khoryz666.waypoint.ui.log.LogViewModel
import com.khoryz666.waypoint.ui.recall.RecallScreen
import com.khoryz666.waypoint.ui.review.ReviewV4Screen
import com.khoryz666.waypoint.ui.review.ReviewV4ViewModel
import com.khoryz666.waypoint.ui.settings.AiSettingsScreen
import com.khoryz666.waypoint.ui.theme.Ink
import com.khoryz666.waypoint.ui.theme.Line
import com.khoryz666.waypoint.ui.theme.Muted
import com.khoryz666.waypoint.ui.today.TodayHomeScreen
import com.khoryz666.waypoint.ui.today.TodayHomeViewModel
import com.khoryz666.waypoint.work.CheckInActions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/** The five bottom-nav screens (approved wireframes win over the old four). */
enum class Tab(val route: String, @StringRes val label: Int, val icon: ImageVector) {
    TODAY(Routes.TODAY, R.string.nav_today, NavTodayIcon),
    ROUTE(Routes.ROUTE, R.string.nav_route, NavRouteIcon),
    LOG(Routes.LOG, R.string.nav_log, NavLogIcon),
    COACH(Routes.COACH, R.string.nav_coach, NavCoachIcon),
    LIFE(Routes.LIFE, R.string.nav_foundation, NavLifeIcon),
}

private data class GoalDraft(val title: String, val finish: String, val date: LocalDate?)

@Composable
fun WaypointNavigation(c: AppContainer, destination: MutableStateFlow<Destination?>) {
    val settings by c.settings.settings.collectAsState(initial = null as Settings?)
    val s = settings ?: return
    var draft by remember { mutableStateOf<GoalDraft?>(null) }
    if (!s.onboarded) {
        OnboardingNav(c, draft, onDraft = { draft = it })
    } else {
        MainNav(c, destination, draft, onDraft = { draft = it })
    }
}

@Composable
private fun OnboardingNav(c: AppContainer, draft: GoalDraft?, onDraft: (GoalDraft?) -> Unit) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = Routes.WELCOME) {
        composable(Routes.WELCOME) {
            WelcomeScreen(
                onChooseGoal = { nav.navigate(Routes.FIND_GOAL) },
                onRestore = { nav.navigate(Routes.BACKUP) },
            )
        }
        composable(Routes.FIND_GOAL) {
            FindGoalScreen(
                onBack = { nav.popBackStack() },
                onSteps = { title, finish, date ->
                    onDraft(GoalDraft(title, finish, date))
                    nav.navigate(Routes.FIRST_STEPS)
                },
            )
        }
        composable(Routes.FIRST_STEPS) {
            val d = draft
            if (d == null) {
                LaunchedEffect(Unit) { nav.popBackStack() }
            } else {
                FirstStepsScreen(
                    c = c,
                    goalTitle = d.title,
                    finishLine = d.finish,
                    targetDate = d.date,
                    onBack = { nav.popBackStack() },
                    onCreated = { /* onboarded=true recomposes into MainNav at Today */ },
                )
            }
        }
        composable(Routes.BACKUP) { BackupScreen(c, onBack = { nav.popBackStack() }) }
    }
}

@Composable
private fun MainNav(c: AppContainer, destination: MutableStateFlow<Destination?>, draft: GoalDraft?, onDraft: (GoalDraft?) -> Unit) {
    val nav = rememberNavController()
    val pending by destination.collectAsState()
    val pendingRoute by c.pendingRoute.collectAsState()
    LaunchedEffect(pending) {
        when (pending) {
            Destination.TODAY -> nav.switchTab(Routes.TODAY)
            Destination.INPUT, Destination.SLEEP_INPUT -> nav.navigate(Routes.LOG)
            Destination.REVIEW -> nav.navigate(Routes.REVIEW)
            Destination.SETTINGS -> nav.navigate(Routes.PRIVACY)
            Destination.DAILY_CLOSE -> nav.navigate("dailyClose")
            null -> Unit
        }
        destination.value = null
    }
    LaunchedEffect(pendingRoute) {
        val p = pendingRoute ?: return@LaunchedEffect
        when (p.route) {
            Routes.PAUSE -> nav.navigate("pause?stepId=${p.arg ?: -1L}")
            Routes.TODAY -> nav.switchTab(Routes.TODAY)
            else -> nav.navigate(p.route)
        }
        c.pendingRoute.value = null
    }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showTabs = Tab.entries.any { it.route == route }
    Scaffold(
        bottomBar = {
            if (showTabs) WpBottomBar(route) { tab -> nav.switchTab(tab) }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
                .imePadding(),
        ) {
            NavHost(nav, startDestination = Routes.TODAY) {
                composable(Tab.TODAY.route) {
                    TodayHomeScreen(
                        vm = viewModel { TodayHomeViewModel(c) },
                        onFocus = { nav.navigate(Routes.focus(it)) },
                        onLog = { nav.navigate(Routes.LOG) },
                        onSettings = { nav.navigate(Routes.PRIVACY) },
                        onChooseGoal = { nav.navigate(Routes.FIND_GOAL) },
                        onAddFirstStep = { nav.switchTab(Routes.ROUTE) },
                    )
                }
                composable(Tab.ROUTE.route) {
                    RouteScreen(
                        c = c,
                        goalId = null,
                        onToday = { nav.switchTab(Routes.TODAY) },
                        onOpenFocus = { nav.navigate(Routes.focus(it)) },
                        onOpenProof = { nav.navigate(Routes.proof(it)) },
                        onRecall = { nav.navigate(Routes.RECALLS) },
                        onAddGoal = { onDraft(null); nav.navigate(Routes.FIND_GOAL) },
                    )
                }
                composable(Tab.LOG.route) {
                    LogScreen(viewModel { LogViewModel(c) }, onBack = null, onHardDay = { nav.navigate(Routes.HARD_DAY) })
                }
                composable(Tab.COACH.route) {
                    CoachScreen(
                        vm = viewModel { CoachViewModel(c) },
                        onAiSettings = { nav.navigate(Routes.AI_SETTINGS) },
                        onHardDay = { nav.navigate(Routes.HARD_DAY) },
                        onOpenReview = { nav.navigate(Routes.REVIEW) },
                    )
                }
                composable(Tab.LIFE.route) {
                    LifeScreen(
                        vm = viewModel { LifeViewModel(c) },
                        onLog = { nav.navigate(Routes.LOG) },
                        onSleepHistory = { nav.navigate(Routes.SLEEP_HISTORY) },
                        onSpendingHistory = { nav.navigate(Routes.SPENDING_HISTORY) },
                    )
                }
                composable(Routes.FIND_GOAL) {
                    FindGoalScreen(
                        onBack = { nav.popBackStack() },
                        onSteps = { title, finish, date ->
                            onDraft(GoalDraft(title, finish, date))
                            nav.navigate(Routes.FIRST_STEPS)
                        },
                    )
                }
                composable(Routes.FIRST_STEPS) {
                    val d = draft
                    if (d == null) {
                        LaunchedEffect(Unit) { nav.popBackStack() }
                    } else {
                        FirstStepsScreen(
                            c = c,
                            goalTitle = d.title,
                            finishLine = d.finish,
                            targetDate = d.date,
                            onBack = { nav.popBackStack() },
                            onCreated = {
                                onDraft(null)
                                nav.switchTab(Routes.TODAY)
                            },
                        )
                    }
                }
                composable(
                    Routes.FOCUS,
                    arguments = listOf(navArgument("stepId") { type = NavType.LongType }),
                ) { entry ->
                    val stepId = entry.arguments!!.getLong("stepId")
                    FocusScreen(
                        vm = viewModel(key = "focus-$stepId") { FocusViewModel(c, stepId) },
                        onBack = { nav.popBackStack() },
                        onFinished = { nav.navigate(Routes.proof(it)) },
                    )
                }
                composable(
                    Routes.PROOF,
                    arguments = listOf(navArgument("stepId") { type = NavType.LongType }),
                ) { entry ->
                    val stepId = entry.arguments!!.getLong("stepId")
                    ProofScreen(
                        c = c,
                        stepId = stepId,
                        onBack = { nav.popBackStack() },
                        onDone = { nav.popBackStack(Routes.TODAY, false) },
                    )
                }
                composable(Routes.REVIEW) {
                    ReviewV4Screen(
                        vm = viewModel { ReviewV4ViewModel(c) },
                        onBack = { nav.popBackStack() },
                        onDone = { nav.popBackStack(Routes.TODAY, false) },
                    )
                }
                composable(
                    "pause?stepId={stepId}",
                    arguments = listOf(navArgument("stepId") { type = NavType.LongType; defaultValue = -1L }),
                ) { entry ->
                    val stepId = entry.arguments?.getLong("stepId")?.takeIf { it >= 0 }
                    PauseScreen(
                        c = c,
                        stepId = stepId,
                        onClose = { nav.popBackStack() },
                        onStart = { id ->
                            nav.navigate(Routes.focus(id))
                        },
                        onNudges = { nav.navigate(Routes.NUDGES) },
                        onTomorrow = { id ->
                            c.scope.launch { CheckInActions.moveToTomorrow(c, id) }
                            nav.switchTab(Routes.TODAY)
                        },
                    )
                }
                composable(Routes.HARD_DAY) {
                    HardDayScreen(
                        c = c,
                        message = null,
                        onBack = { nav.popBackStack() },
                        onRest = { nav.switchTab(Routes.TODAY) },
                    )
                }
                composable(Routes.NUDGES) { NudgesScreen(c, onBack = { nav.popBackStack() }) }
                composable(Routes.PRIVACY) {
                    PrivacyScreen(
                        c = c,
                        onBack = { nav.popBackStack() },
                        onAiSettings = { nav.navigate(Routes.AI_SETTINGS) },
                        onBackup = { nav.navigate(Routes.BACKUP) },
                        onNudges = { nav.navigate(Routes.NUDGES) },
                        onDataManage = { nav.navigate(Routes.DATA_MANAGE) },
                        onMoreSettings = { nav.navigate(Routes.LEGACY_SETTINGS) },
                        onDailyClose = { nav.navigate("dailyClose") },
                    )
                }
                composable(Routes.DATA_MANAGE) {
                    DataManageScreen(c, onBack = { nav.popBackStack() }, onDeleted = { /* Welcome recomposes */ })
                }
                composable(Routes.AI_SETTINGS) { AiSettingsScreen(c, onBack = { nav.popBackStack() }) }
                composable(Routes.BACKUP) { BackupScreen(c, onBack = { nav.popBackStack() }) }
                composable(Routes.RECALLS) { RecallScreen(c, onBack = { nav.popBackStack() }) }
                composable(Routes.SLEEP_HISTORY) {
                    SleepHistoryScreen(viewModel { SleepHistoryViewModel(c) }, onBack = { nav.popBackStack() })
                }
                composable(Routes.SPENDING_HISTORY) {
                    SpendingHistoryScreen(viewModel { SpendingHistoryViewModel(c) }, onBack = { nav.popBackStack() })
                }
                composable("dailyClose") { DailyCloseScreen(c, onBack = { nav.popBackStack() }) }
                composable(Routes.LEGACY_SETTINGS) {
                    com.khoryz666.waypoint.ui.settings.SettingsScreen(
                        viewModel { com.khoryz666.waypoint.ui.settings.SettingsViewModel(c) },
                        c,
                        onBack = { nav.popBackStack() },
                        onDailyTarget = { nav.navigate(Routes.LEGACY_DAILY_TARGET) },
                    )
                }
                composable(Routes.LEGACY_DAILY_TARGET) {
                    com.khoryz666.waypoint.ui.settings.DailyTargetScreen(c, onBack = { nav.popBackStack() })
                }
            }
        }
    }
}

@Composable
private fun WpBottomBar(current: String?, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEach { tab ->
                val selected = current == tab.route
                val color = if (selected) MaterialTheme.colorScheme.onSurface else Muted
                Column(
                    Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Tab) { onSelect(tab.route) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    Icon(tab.icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                    Text(
                        stringResource(tab.label),
                        color = color,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

private fun NavHostController.switchTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

