package edu.uph.learn.taskreminder.navigation

import android.net.Uri
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.firebase.auth.FirebaseUser
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.uph.learn.taskreminder.TaskReminderApplication
import edu.uph.learn.taskreminder.data.auth.AuthService
import edu.uph.learn.taskreminder.ui.auth.EditPasswordScreen
import edu.uph.learn.taskreminder.ui.auth.LoginScreen
import edu.uph.learn.taskreminder.ui.auth.RegisterScreen
import edu.uph.learn.taskreminder.ui.auth.ResetPasswordScreen
import edu.uph.learn.taskreminder.ui.calendar.CalendarScreen
import edu.uph.learn.taskreminder.ui.component.Snackbar
import edu.uph.learn.taskreminder.ui.component.SnackbarType
import edu.uph.learn.taskreminder.ui.component.TaskBottomBar
import edu.uph.learn.taskreminder.ui.dashboard.AssignmentDetailScreen
import edu.uph.learn.taskreminder.ui.dashboard.AssignmentDetailViewModel
import edu.uph.learn.taskreminder.ui.dashboard.CreateAssignmentScreen
import edu.uph.learn.taskreminder.ui.dashboard.DashboardScreen
import edu.uph.learn.taskreminder.ui.dashboard.DashboardViewModel
import edu.uph.learn.taskreminder.ui.profile.ProfileScreen
import edu.uph.learn.taskreminder.ui.profile.ReminderSettingsScreen
import edu.uph.learn.taskreminder.ui.splash.SplashScreen
import edu.uph.learn.taskreminder.ui.theme.WarmBackground
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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
    val app = LocalContext.current.applicationContext as TaskReminderApplication
    val dependencies: NavigationViewModel = hiltViewModel()
    val auth = dependencies.auth
    val session by dependencies.uiState.collectAsStateWithLifecycle()
    val currentUserId = session.user?.uid
    val isAuthenticated = session.user != null
    val authStateResolved = session.authResolved
    val splashTimeElapsed = session.splashElapsed
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var snackbarType by remember { mutableStateOf(SnackbarType.SUCCESS) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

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
            isAuthenticated && currentRoute in setOf(Routes.LOGIN, Routes.REGISTER) -> {
                navController.navigate(Routes.DASHBOARD) {
                    popUpTo(Routes.LOGIN) { inclusive = true }
                    launchSingleTop = true
                }
            }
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
            if (notificationTask.first == currentUserId) navController.navigate("view_assignment/${Uri.encode(notificationTask.second)}") { launchSingleTop = true }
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
                val dashboardViewModel: DashboardViewModel = hiltViewModel(key = "dashboard-$currentUserId")
                DashboardScreen(
                    viewModel = dashboardViewModel,
                    onProfileClick = { navController.navigate(Routes.PROFILE) },
                    onAssignmentClick = { assignmentId ->
                        navController.navigate("view_assignment/$assignmentId")
                    }
                )
            }
            composable(Routes.CALENDAR) {
                if (currentUserId == null) return@composable
                val calendarViewModel: DashboardViewModel = hiltViewModel(key = "calendar-$currentUserId")
                val calendarState by calendarViewModel.uiState.collectAsStateWithLifecycle()
                CalendarScreen(
                    state = calendarState,
                    onAssignmentClick = { assignmentId ->
                        navController.navigate("view_assignment/$assignmentId")
                    }
                )
            }
            composable(Routes.PROFILE) {
                ProfileScreen(
                    email = session.user?.email.orEmpty(),
                    onClickEditPassword = {
                        navController.navigate(Routes.EDIT_PASSWORD)
                    },
                    onClickReminderSettings = {
                        navController.navigate(Routes.EDIT_SCHEDULE)
                    },
                    onLogout = {
                        auth.signOut()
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
                ReminderSettingsScreen(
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
                if (currentUserId == null) {
                    return@composable
                }
                AssignmentDestination(entry.arguments?.getString("assignmentId"), false,
                    { navController.popBackStack() }, { id -> navController.navigate("edit_assignment/$id") })
            }
            composable(Routes.EDIT_ASSIGNMENT) { entry ->
                if (currentUserId == null) {
                    return@composable
                }
                AssignmentDestination(entry.arguments?.getString("assignmentId"), true,
                    { navController.popBackStack() }, {})
            }
        }
    }
}

@Composable
private fun AssignmentDestination(id: String?, editing: Boolean, onBack: () -> Unit, onEdit: (String) -> Unit) {
    val model: DashboardViewModel = hiltViewModel()
    val state by model.uiState.collectAsStateWithLifecycle()
    val tasks = state.assignments.takeUnless { state.isLoading }
    val detailViewModel: AssignmentDetailViewModel? = if (editing) {
        null
    } else {
        hiltViewModel()
    }
    val detailState = detailViewModel?.uiState?.collectAsStateWithLifecycle()
    val deleted = detailState?.value?.deleted == true

    LaunchedEffect(deleted) {
        if (deleted) {
            onBack()
        }
    }

    val task = tasks?.find { it.id == id }
    if (tasks == null) {
        CircularProgressIndicator()
    } else if (task == null) {
        Column(Modifier.padding(24.dp)) {
            Text("Assignment not found. It may have been deleted or may still be syncing.")
            TextButton(onClick = onBack) { Text("Back") }
        }
    } else if (editing) {
        CreateAssignmentScreen(onBack = onBack, onCreated = onBack, assignment = task)
    } else {
        AssignmentDetailScreen(task, onBack, { onEdit(task.id) }, requireNotNull(detailViewModel))
    }
}

@HiltViewModel
class NavigationViewModel @Inject constructor(
    val auth: AuthService,
) : ViewModel() {
    private val state = MutableStateFlow(SessionUiState())
    val uiState = state.asStateFlow()

    private val listener = auth.addAuthStateListener { user ->
        state.value = state.value.copy(user = user, authResolved = true)
    }

    init {
        viewModelScope.launch {
            delay(1.seconds)
            state.value = state.value.copy(splashElapsed = true)
        }
    }

    override fun onCleared() {
        auth.removeAuthStateListener(listener)
    }
}

data class SessionUiState(
    val user: FirebaseUser? = null,
    val authResolved: Boolean = false,
    val splashElapsed: Boolean = false,
)
