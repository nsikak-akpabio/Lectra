package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Grading
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Course
import com.example.data.model.CourseStatus
import com.example.data.model.GradePublication
import com.example.data.model.GradingEngine
import com.example.data.model.LectureSession
import com.example.data.model.LecturerProfile
import com.example.data.model.SessionStatus
import com.example.data.model.StudentGrade
import com.example.ui.components.CourseStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SessionStatusBadge
import com.example.ui.state.LectraViewModel
import com.example.ui.state.UiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import java.util.Calendar

@Composable
fun DashboardScreen(
  profileState: UiState<LecturerProfile?>,
  coursesState: UiState<List<Course>>,
  lecturesState: UiState<List<LectureSession>>,
  gradesState: UiState<List<StudentGrade>>,
  publicationsState: UiState<List<GradePublication>>,
  onOpenNewCourse: () -> Unit,
  onOpenScheduleTab: () -> Unit,
  onOpenGradesForCourse: (String) -> Unit,
  onMarkLectureCompleted: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val profile = (profileState as? UiState.Success)?.data
  val courses = (coursesState as? UiState.Success)?.data ?: emptyList()
  val lectures = (lecturesState as? UiState.Success)?.data ?: emptyList()
  val grades = (gradesState as? UiState.Success)?.data ?: emptyList()
  val publications = (publicationsState as? UiState.Success)?.data ?: emptyList()

  val isLoading = coursesState is UiState.Loading || lecturesState is UiState.Loading
  val conflicts = remember(lectures) { LectraViewModel.findScheduleConflicts(lectures) }

  // Map Java Calendar.DAY_OF_WEEK (Mon=2..Sun=1) to our 1..7 Mon..Sun
  val todayDayOfWeek = remember {
    when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
      Calendar.MONDAY -> 1L
      Calendar.TUESDAY -> 2L
      Calendar.WEDNESDAY -> 3L
      Calendar.THURSDAY -> 4L
      Calendar.FRIDAY -> 5L
      Calendar.SATURDAY -> 6L
      else -> 7L
    }
  }
  val todaysLectures = remember(lectures, todayDayOfWeek) {
    val today = lectures.filter { it.dayOfWeek == todayDayOfWeek && it.statusEnum != SessionStatus.CANCELLED }
    today.ifEmpty { lectures.filter { it.statusEnum == SessionStatus.UPCOMING || it.statusEnum == SessionStatus.IN_PROGRESS }.take(3) }
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    if (isLoading) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
      return
    }

    LazyColumn(
      modifier = Modifier
        .widthIn(max = 840.dp)
        .fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // Hero Lecturer Banner
      item {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_lecturer_hero_1797076331989),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .matchParentSize()
          )
          Box(
            modifier = Modifier
              .matchParentSize()
              .background(
                Brush.horizontalGradient(
                  colors = listOf(Color(0xE60B1120), Color(0xB31E3A8A))
                )
              )
          )
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            val lecturerTitle = profile?.let { "${it.title} ${it.displayName}".trim() } ?: "Faculty Workspace"
            val deptText = profile?.let { "${it.department} • ${it.institution}" } ?: "Academic Productivity"
            Surface(
              color = Color(0x33FFFFFF),
              shape = RoundedCornerShape(8.dp)
            ) {
              Text(
                text = deptText,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
              )
            }
            Text(
              text = "Welcome, $lecturerTitle",
              style = MaterialTheme.typography.headlineMedium,
              color = Color.White
            )
            Text(
              text = "${courses.size} courses • ${lectures.size} weekly sessions • ${publications.size} published sheets",
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFFDBEAFE)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = onOpenNewCourse,
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.tertiary,
                  contentColor = Color.White
                ),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("dashboard_new_course_button")
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("New Course")
              }
              FilledTonalButton(
                onClick = onOpenScheduleTab,
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("dashboard_schedule_button")
              ) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Timetable")
              }
            }
          }
        }
      }

      // Error notice if any stream failed
      val firstError = listOfNotNull(
        (coursesState as? UiState.Error)?.message,
        (lecturesState as? UiState.Error)?.message,
        (gradesState as? UiState.Error)?.message
      ).firstOrNull()
      if (firstError != null) {
        item {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = firstError,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(14.dp)
            )
          }
        }
      }

      // KPI Summary Grid
      item {
        val publishedCoursesCount = courses.count { it.courseStatus == CourseStatus.PUBLISHED }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            KpiStatCard(
              icon = Icons.Default.Class,
              label = "Courses",
              value = courses.size.toString(),
              accent = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f)
            )
            KpiStatCard(
              icon = Icons.Default.Schedule,
              label = if (conflicts.isNotEmpty()) "Lectures (${conflicts.size / 2} clash)" else "Lectures",
              value = lectures.size.toString(),
              accent = if (conflicts.isNotEmpty()) AmberWarning else MaterialTheme.colorScheme.secondary,
              modifier = Modifier.weight(1f)
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            KpiStatCard(
              icon = Icons.Default.Grading,
              label = "Student Grades",
              value = grades.size.toString(),
              accent = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.weight(1f)
            )
            KpiStatCard(
              icon = Icons.Default.Publish,
              label = "Published Courses",
              value = publishedCoursesCount.toString(),
              accent = EmeraldSuccess,
              modifier = Modifier.weight(1f)
            )
          }
        }
      }

      // Overlap Warning if any
      if (conflicts.isNotEmpty()) {
        item {
          Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .clickable(onClick = onOpenScheduleTab)
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Schedule conflict",
                tint = MaterialTheme.colorScheme.onTertiaryContainer
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Timetable Overlap Detected",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                  text = "Two or more lecture sessions overlap. Tap to inspect and adjust.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onTertiaryContainer
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer
              )
            }
          }
        }
      }

      // Today's / Upcoming Lectures Section
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Lecture Queue (${GradingEngine.dayNameFull(todayDayOfWeek)})",
            style = MaterialTheme.typography.titleLarge
          )
        }
      }

      if (todaysLectures.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Default.CalendarMonth,
            title = "No lectures scheduled yet",
            subtitle = "Add your courses first, then schedule weekly lectures, labs, or tutorials.",
            actionLabel = "Open Schedule",
            actionTag = "dashboard_empty_schedule_btn",
            onAction = onOpenScheduleTab
          )
        }
      } else {
        items(todaysLectures, key = { it.id }) { session ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "${GradingEngine.dayNameShort(session.dayOfWeek)} • ${GradingEngine.formatTimeMinutes(session.startTimeMinutes)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                  )
                  SessionStatusBadge(status = session.statusEnum)
                }
                Text(
                  text = "${session.courseCode}: ${session.topic}",
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = "${session.venue} • ${session.durationMinutes} min",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              if (session.statusEnum != SessionStatus.COMPLETED) {
                FilledTonalButton(
                  onClick = { onMarkLectureCompleted(session.id) },
                  modifier = Modifier.heightIn(min = 48.dp)
                ) {
                  Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.size(6.dp))
                  Text("Done")
                }
              }
            }
          }
        }
      }

      // Course Grading Pipeline
      item {
        Text(
          text = "Course Grading Pipeline",
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.padding(top = 6.dp)
        )
      }

      if (courses.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Default.Class,
            title = "Create your first university course",
            subtitle = "Define course codes, credit units, and CA/Exam weightings to begin grading.",
            actionLabel = "Create Course",
            actionTag = "dashboard_empty_course_btn",
            onAction = onOpenNewCourse
          )
        }
      } else {
        items(courses, key = { it.id }) { course ->
          val courseGrades = grades.filter { it.courseId == course.id }
          val stats = remember(courseGrades) { GradingEngine.computeStats(courseGrades) }
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onOpenGradesForCourse(course.id) }
              .testTag("dashboard_course_card_${course.courseCode}")
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = course.courseCode,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                  )
                  CourseStatusBadge(status = course.courseStatus)
                }
                Text(
                  text = course.courseTitle,
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = if (stats.studentCount > 0) {
                    "${stats.studentCount} students • Avg ${stats.averageScore}% • Pass ${stats.passRate}%"
                  } else {
                    "${course.semester} • ${course.caWeight}/${course.examWeight} split • No grades yet"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open grading sheet",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun KpiStatCard(
  icon: ImageVector,
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    shape = MaterialTheme.shapes.medium,
    modifier = modifier
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(18.dp)
        )
        Text(
          text = label,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      Text(
        text = value,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface
      )
    }
  }
}
