package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Grading
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Grading
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.firebase.LectraRepository
import com.example.data.model.Course
import com.example.data.model.SessionStatus
import com.example.ui.components.CourseEditorDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GradesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.state.LectraViewModel
import com.example.ui.state.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_OVERVIEW = "overview"
const val ROUTE_SCHEDULE = "schedule"
const val ROUTE_GRADES = "grades"
const val ROUTE_PROFILE = "profile"

private data class LectraDestination(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String
)

private val DESTINATIONS = listOf(
  LectraDestination(ROUTE_OVERVIEW, R.string.nav_overview, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_overview"),
  LectraDestination(ROUTE_SCHEDULE, R.string.nav_schedule, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_schedule"),
  LectraDestination(ROUTE_GRADES, R.string.nav_grades, Icons.Filled.Grading, Icons.Outlined.Grading, "nav_grades"),
  LectraDestination(ROUTE_PROFILE, R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
)

@Composable
fun AppContent() {
  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth ->
      currentUser = auth.currentUser
    }
    Firebase.auth.addAuthStateListener(listener)
    onDispose {
      Firebase.auth.removeAuthStateListener(listener)
    }
  }

  val user = currentUser
  if (user == null) {
    AuthScreen(
      onAuthSuccess = { currentUser = Firebase.auth.currentUser }
    )
  } else {
    val uid = user.uid
    key(uid) {
      LectraWorkspace(
        currentUserId = uid,
        userDisplayName = user.displayName ?: "University Lecturer",
        userEmail = user.email
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LectraWorkspace(
  currentUserId: String,
  userDisplayName: String,
  userEmail: String?
) {
  val viewModel: LectraViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val databaseId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        LectraViewModel(
          repository = LectraRepository(db),
          currentUserId = currentUserId,
          userDisplayName = userDisplayName,
          userEmail = userEmail
        )
      }
    }
  )

  val profileState by viewModel.profileState.collectAsStateWithLifecycle()
  val coursesState by viewModel.coursesState.collectAsStateWithLifecycle()
  val lecturesState by viewModel.lecturesState.collectAsStateWithLifecycle()
  val gradesState by viewModel.gradesState.collectAsStateWithLifecycle()
  val publicationsState by viewModel.publicationsState.collectAsStateWithLifecycle()
  val selectedCourseId by viewModel.selectedCourseId.collectAsStateWithLifecycle()
  val selectedDayFilter by viewModel.selectedDayFilter.collectAsStateWithLifecycle()
  val gradeSearchQuery by viewModel.gradeSearchQuery.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
  val feedback by viewModel.feedback.collectAsStateWithLifecycle()

  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_OVERVIEW
  val snackbarHostState = remember { SnackbarHostState() }
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var showCourseEditor by remember { mutableStateOf(false) }
  var editingCourse by remember { mutableStateOf<Course?>(null) }

  LaunchedEffect(feedback) {
    val msg = feedback ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg.text)
    viewModel.clearFeedback()
  }

  fun navigateToTab(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      topBar = {
        CenterAlignedTopAppBar(
          title = {
            val titleText = when (currentRoute) {
              ROUTE_SCHEDULE -> "Lecture Timetable"
              ROUTE_GRADES -> "Grading & Publishing"
              ROUTE_PROFILE -> "Faculty Profile"
              else -> stringResource(R.string.app_name)
            }
            Text(text = titleText, style = MaterialTheme.typography.headlineSmall)
          },
          colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
          )
        )
      },
      bottomBar = {
        if (!useNavRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface
          ) {
            DESTINATIONS.forEach { dest ->
              val selected = currentRoute == dest.route
              val label = stringResource(dest.labelRes)
              NavigationBarItem(
                selected = selected,
                onClick = { navigateToTab(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = label
                  )
                },
                label = { Text(label) },
                modifier = Modifier.testTag(dest.testTag)
              )
            }
          }
        }
      },
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
      ) {
        if (useNavRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight()
          ) {
            DESTINATIONS.forEach { dest ->
              val selected = currentRoute == dest.route
              val label = stringResource(dest.labelRes)
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = label
                  )
                },
                label = { Text(label) },
                modifier = Modifier.testTag(dest.testTag)
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          NavHost(
            navController = navController,
            startDestination = ROUTE_OVERVIEW,
            modifier = Modifier.fillMaxSize()
          ) {
            composable(ROUTE_OVERVIEW) {
              DashboardScreen(
                profileState = profileState,
                coursesState = coursesState,
                lecturesState = lecturesState,
                gradesState = gradesState,
                publicationsState = publicationsState,
                onOpenNewCourse = {
                  editingCourse = null
                  showCourseEditor = true
                },
                onOpenScheduleTab = { navigateToTab(ROUTE_SCHEDULE) },
                onOpenGradesForCourse = { courseId ->
                  viewModel.selectCourse(courseId)
                  navigateToTab(ROUTE_GRADES)
                },
                onMarkLectureCompleted = { lectureId ->
                  viewModel.updateLectureStatus(lectureId, SessionStatus.COMPLETED)
                }
              )
            }
            composable(ROUTE_SCHEDULE) {
              ScheduleScreen(
                coursesState = coursesState,
                lecturesState = lecturesState,
                selectedDayFilter = selectedDayFilter,
                onSelectDayFilter = viewModel::setDayFilter,
                onSaveLecture = { id, course, topic, venue, day, startMin, dur, type, status, notes, onDone ->
                  viewModel.saveLecture(id, course, topic, venue, day, startMin, dur, type, status, notes, onDone)
                },
                onUpdateStatus = viewModel::updateLectureStatus,
                onDeleteLecture = viewModel::deleteLecture,
                onOpenNewCourse = {
                  editingCourse = null
                  showCourseEditor = true
                }
              )
            }
            composable(ROUTE_GRADES) {
              GradesScreen(
                profileState = profileState,
                coursesState = coursesState,
                gradesState = gradesState,
                publicationsState = publicationsState,
                selectedCourseId = selectedCourseId,
                searchQuery = gradeSearchQuery,
                onSelectCourse = viewModel::selectCourse,
                onSearchQueryChange = viewModel::setGradeSearchQuery,
                onOpenNewCourse = {
                  editingCourse = null
                  showCourseEditor = true
                },
                onEditCourse = { course ->
                  editingCourse = course
                  showCourseEditor = true
                },
                onDeleteCourse = { courseId -> viewModel.deleteCourse(courseId) },
                onSaveGrade = { id, course, matric, name, ca, exam, note, onDone ->
                  viewModel.saveGrade(id, course, matric, name, ca, exam, note, onDone)
                },
                onBulkImport = { course, rows, onDone ->
                  viewModel.bulkImportGrades(course, rows, onDone)
                },
                onDeleteGrade = viewModel::deleteGrade,
                onCompileGrades = viewModel::compileCourseGrades,
                onPublishGrades = { course, grades, lecturerName ->
                  viewModel.publishCourseGrades(course, grades, lecturerName)
                }
              )
            }
            composable(ROUTE_PROFILE) {
              ProfileScreen(
                profileState = profileState,
                publicationsState = publicationsState,
                userEmail = userEmail,
                onSaveProfile = { name, title, dept, inst ->
                  viewModel.saveProfile(name, title, dept, inst)
                },
                onSignOut = {
                  signOut(credentialManager = credentialManager, scope = scope)
                }
              )
            }
          }

          if (isBusy) {
            LinearProgressIndicator(
              modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
            )
          }
        }
      }
    }
  }

  if (showCourseEditor) {
    val defaultDept = (profileState as? UiState.Success)?.data?.department ?: "Computer Science"
    CourseEditorDialog(
      initialCourse = editingCourse,
      defaultDepartment = defaultDept,
      onDismiss = { showCourseEditor = false },
      onSave = { code, title, sem, dept, units, caW, examW ->
        viewModel.saveCourse(
          courseId = editingCourse?.id,
          courseCode = code,
          courseTitle = title,
          semester = sem,
          department = dept,
          creditUnits = units,
          caWeight = caW,
          examWeight = examW
        ) {
          showCourseEditor = false
        }
      }
    )
  }
}
