package edu.uph.learn.taskreminder.navigation

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import edu.uph.learn.taskreminder.data.assignment.AssignmentService
import edu.uph.learn.taskreminder.data.auth.AuthService
import edu.uph.learn.taskreminder.ui.auth.EditPasswordScreen
import edu.uph.learn.taskreminder.ui.auth.LoginScreen
import edu.uph.learn.taskreminder.ui.auth.RegisterScreen
import edu.uph.learn.taskreminder.ui.auth.ResetPasswordScreen
import edu.uph.learn.taskreminder.ui.component.Snackbar
import edu.uph.learn.taskreminder.ui.component.SnackbarType
import edu.uph.learn.taskreminder.ui.component.TaskBottomBar
import edu.uph.learn.taskreminder.ui.dashboard.CreateAssignmentScreen
import edu.uph.learn.taskreminder.ui.dashboard.DashboardScreen
import edu.uph.learn.taskreminder.ui.dashboard.DashboardViewModel
import edu.uph.learn.taskreminder.ui.dashboard.DashboardViewModelFactory
import edu.uph.learn.taskreminder.ui.profile.ProfileScreen
import edu.uph.learn.taskreminder.ui.splash.SplashScreen
import edu.uph.learn.taskreminder.ui.theme.WarmBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val RESET_PASSWORD = "reset_password"
    const val DASHBOARD = "dashboard"
    const val CALENDAR = "calendar"
    const val PROFILE = "profile"
    const val EDIT_PASSWORD = "edit_password"
    const val EDIT_SCHEDULE = "edit_schedule"
    const val CREATE_ASSIGNMENT = "create_assignment"
    const val VIEW_ASSIGNMENT = "view_assignment/{assignmentId}"
    const val EDIT_ASSIGNMENT = "edit_assignment/{assignmentId}"
}

private val mainRoutes = setOf(Routes.DASHBOARD, Routes.CALENDAR, Routes.PROFILE)
private val protectedRoutes = mainRoutes + setOf(
    Routes.EDIT_PASSWORD,
    Routes.EDIT_SCHEDULE,
    Routes.CREATE_ASSIGNMENT,
    Routes.VIEW_ASSIGNMENT,
    Routes.EDIT_ASSIGNMENT
)

@Composable
fun AppNavigation(notificationTask: Pair<String, String>? = null, onNotificationHandled: () -> Unit = {}) {
    val app = LocalContext.current.applicationContext as edu.uph.learn.taskreminder.TaskReminderApplication
    val service = remember(app) { AssignmentService(app.repository) }
    var currentUserId by remember { mutableStateOf<String?>(null) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var splashTimeElapsed by remember { mutableStateOf(false) }
    var authStateResolved by remember { mutableStateOf(false) }
    var isAuthenticated by remember { mutableStateOf(false) }
    var snackbarType by remember { mutableStateOf(SnackbarType.SUCCESS) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    DisposableEffect(Unit) {
        val listener = AuthService.addAuthStateListener { user ->
            Log.d("AppNavigation", "Current user: ${user?.uid ?: "None"}")
            currentUserId = user?.uid
            isAuthenticated = user != null
            authStateResolved = true
        }
        onDispose {
            AuthService.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        delay(1.seconds)
        splashTimeElapsed = true
    }

    LaunchedEffect(
        authStateResolved,
        splashTimeElapsed,
        isAuthenticated,
        currentRoute
    ) {
        if (!authStateResolved || !splashTimeElapsed) {
            return@LaunchedEffect
        }

        Log.d("AppNavigation", "Current route: $currentRoute, isAuthenticated: $isAuthenticated")

        when {
            // Startup destination.
            currentRoute == Routes.SPLASH -> {
                val destination = if (isAuthenticated) {
                    Routes.DASHBOARD
                } else {
                    Routes.LOGIN
                }
                navController.navigate(destination) {
                    popUpTo(Routes.SPLASH) { inclusive = true }
                    launchSingleTop = true
                }
            }
            // Successful login or registration.
            isAuthenticated && currentRoute in setOf(Routes.LOGIN, Routes.REGISTER) -> {
                navController.navigate(Routes.DASHBOARD) {
                    popUpTo(Routes.LOGIN) { inclusive = true }
                    launchSingleTop = true
                }
            }
            // Logout: return to Login from any protected screen
            !isAuthenticated && currentRoute in protectedRoutes -> {
                navController.navigate(Routes.LOGIN) {
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(notificationTask, isAuthenticated, currentRoute) {
        if (notificationTask != null && isAuthenticated && currentRoute in protectedRoutes) {
            if (notificationTask.first == currentUserId) navController.navigate("view_assignment/${android.net.Uri.encode(notificationTask.second)}") { launchSingleTop = true }
            onNotificationHandled()
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(snackbarHostState) { snackbarData ->
                Snackbar(snackbarData, snackbarType)
            }
        },
        bottomBar = {
            if (currentRoute in mainRoutes) {
                TaskBottomBar(
                    currentRoute = currentRoute,
                    onNavigate = { route ->
                        if (route != currentRoute) {
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    onAddClick = {
                        navController.navigate(Routes.CREATE_ASSIGNMENT)
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.SPLASH,
            modifier = Modifier
                .padding(innerPadding)
                .background(WarmBackground)
        ) {
            composable(Routes.SPLASH) {
                SplashScreen()
            }
            composable(Routes.LOGIN) {
                LoginScreen(
                    onLoginSuccess = {
                        // Navigation is handled by AuthStateListener.
                    },
                    onClickRegister = {
                        navController.navigate(Routes.REGISTER)
                    },
                    onClickResetPassword = {
                        navController.navigate(Routes.RESET_PASSWORD)
                    }
                )
            }
            composable(Routes.REGISTER) {
                RegisterScreen(
                    onRegisterSuccess = {
                        // Navigation is handled by AuthStateListener.
                    },
                    onBackToLogin = {
                        navController.popBackStack()
                    }
                )
            }
            composable(Routes.RESET_PASSWORD) {
                ResetPasswordScreen(
                    onBackToLogin = {
                        navController.popBackStack()
                    }
                )
            }
            composable(Routes.DASHBOARD) {
                if (currentUserId == null) return@composable
                val dashboardViewModel: DashboardViewModel = viewModel(
                    key = "dashboard-$currentUserId",
                    factory = remember(service) { DashboardViewModelFactory(service) }
                )
                DashboardScreen(
                    viewModel = dashboardViewModel,
                    onProfileClick = { navController.navigate(Routes.PROFILE) },
                    onAssignmentClick = { assignmentId ->
                        navController.navigate("view_assignment/$assignmentId")
                    }
                )
            }
            composable(Routes.CALENDAR) {
                PlaceholderScreen("Calendar")
            }
            composable(Routes.PROFILE) {
                ProfileScreen(
                    email = AuthService.getCurrentUser()?.email.orEmpty(),
                    onClickEditPassword = {
                        navController.navigate(Routes.EDIT_PASSWORD)
                    },
                    onClickReminderSettings = {
                        navController.navigate(Routes.EDIT_SCHEDULE)
                    },
                    onLogout = {
                        AuthService.signOut()
                    }
                )
            }
            composable(Routes.EDIT_PASSWORD) {
                EditPasswordScreen(
                    onBackToProfile = {
                        navController.popBackStack()
                    },
                    onPasswordUpdated = {
                        snackbarType = SnackbarType.SUCCESS
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                message = "Password updated successfully."
                            )
                        }
                        navController.popBackStack()
                    }
                )
            }
            composable(Routes.EDIT_SCHEDULE) {
                edu.uph.learn.taskreminder.ui.profile.ReminderSettingsScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(Routes.CREATE_ASSIGNMENT) {
                CreateAssignmentScreen(
                    onBack = {
                        navController.popBackStack()
                    },
                    onCreated = {
                        snackbarType = SnackbarType.SUCCESS
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                message = "Assignment created successfully."
                            )
                        }
                        navController.popBackStack()
                    }
                )
            }
            composable(Routes.VIEW_ASSIGNMENT) { entry ->
                AssignmentDestination(entry.arguments?.getString("assignmentId"), service, false,
                    { navController.popBackStack() }, { id -> navController.navigate("edit_assignment/$id") })
            }
            composable(Routes.EDIT_ASSIGNMENT) { entry ->
                AssignmentDestination(entry.arguments?.getString("assignmentId"), service, true,
                    { navController.popBackStack() }, {})
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .background(WarmBackground)
            .padding(24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            Text("$title Screen")
        }
    }
}

@Composable
private fun AssignmentDestination(id: String?, service: AssignmentService, editing: Boolean, onBack: () -> Unit, onEdit: (String) -> Unit) {
    val uid = AuthService.getCurrentUser()?.uid ?: return
    val flow = remember(uid, service) { service.observeAssignmentsForCurrentUser() }
    val tasks by flow.collectAsState(initial = null)
    val task = tasks?.find { it.id == id }
    if (tasks == null) {
        androidx.compose.material3.CircularProgressIndicator()
    } else if (task == null) {
        Column(Modifier.padding(24.dp)) {
            Text("Assignment not found. It may have been deleted or may still be syncing.")
            androidx.compose.material3.TextButton(onClick = onBack) { Text("Back") }
        }
    } else if (editing) {
        CreateAssignmentScreen(onBack = onBack, onCreated = onBack, assignment = task)
    } else {
        edu.uph.learn.taskreminder.ui.dashboard.AssignmentDetailScreen(task, service, onBack, { onEdit(task.id) })
    }
}
