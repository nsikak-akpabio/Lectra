package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Course
import com.example.data.model.GradingEngine
import com.example.data.model.LectureSession
import com.example.data.model.LectureType
import com.example.data.model.SessionStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SessionStatusBadge
import com.example.ui.state.LectraViewModel
import com.example.ui.state.UiState
import com.example.ui.theme.AmberWarning

@Composable
fun ScheduleScreen(
  coursesState: UiState<List<Course>>,
  lecturesState: UiState<List<LectureSession>>,
  selectedDayFilter: Long?,
  onSelectDayFilter: (Long?) -> Unit,
  onSaveLecture: (
    lectureId: String?,
    course: Course,
    topic: String,
    venue: String,
    dayOfWeek: Long,
    startTimeMinutes: Long,
    durationMinutes: Long,
    lectureType: LectureType,
    sessionStatus: SessionStatus,
    notes: String?,
    onDone: () -> Unit
  ) -> Unit,
  onUpdateStatus: (String, SessionStatus) -> Unit,
  onDeleteLecture: (String) -> Unit,
  onOpenNewCourse: () -> Unit,
  modifier: Modifier = Modifier
) {
  val courses = (coursesState as? UiState.Success)?.data ?: emptyList()
  val lectures = (lecturesState as? UiState.Success)?.data ?: emptyList()
  val conflicts = remember(lectures) { LectraViewModel.findScheduleConflicts(lectures) }

  val filteredLectures = remember(lectures, selectedDayFilter) {
    if (selectedDayFilter == null) lectures else lectures.filter { it.dayOfWeek == selectedDayFilter }
  }

  var showEditor by remember { mutableStateOf(false) }
  var editingLecture by remember { mutableStateOf<LectureSession?>(null) }

  Box(modifier = modifier.fillMaxSize()) {
    Column(
      modifier = Modifier
        .widthIn(max = 840.dp)
        .align(Alignment.TopCenter)
        .fillMaxSize()
    ) {
      // Day Filter Ribbon
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        item {
          FilterChip(
            selected = selectedDayFilter == null,
            onClick = { onSelectDayFilter(null) },
            label = { Text("All (${lectures.size})") },
            modifier = Modifier.testTag("day_filter_all")
          )
        }
        items((1L..7L).toList()) { day ->
          val count = lectures.count { it.dayOfWeek == day }
          FilterChip(
            selected = selectedDayFilter == day,
            onClick = { onSelectDayFilter(day) },
            label = {
              Text(if (count > 0) "${GradingEngine.dayNameShort(day)} ($count)" else GradingEngine.dayNameShort(day))
            },
            modifier = Modifier.testTag("day_filter_$day")
          )
        }
      }

      if (conflicts.isNotEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.tertiaryContainer,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            Text(
              text = "Overlapping lecture times highlighted below. Adjust start time or duration to resolve.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer
            )
          }
        }
      }

      if (filteredLectures.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
          contentAlignment = Alignment.TopCenter
        ) {
          if (courses.isEmpty()) {
            EmptyStateCard(
              icon = Icons.Default.CalendarMonth,
              title = "Create a course to schedule lectures",
              subtitle = "Once you add a course, you can assign weekly lecture slots, labs, and venues.",
              actionLabel = "Create First Course",
              actionTag = "schedule_create_course_btn",
              onAction = onOpenNewCourse
            )
          } else {
            EmptyStateCard(
              icon = Icons.Default.CalendarMonth,
              title = if (selectedDayFilter == null) "No lectures scheduled" else "No lectures on ${GradingEngine.dayNameFull(selectedDayFilter)}",
              subtitle = "Tap below to add a lecture, lab, tutorial, or exam session.",
              actionLabel = "Schedule Lecture",
              actionTag = "schedule_empty_add_btn",
              onAction = {
                editingLecture = null
                showEditor = true
              }
            )
          }
        }
      } else {
        LazyColumn(
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          items(filteredLectures, key = { it.id }) { session ->
            val hasConflict = session.id in conflicts
            LectureCard(
              session = session,
              hasConflict = hasConflict,
              onEdit = {
                editingLecture = session
                showEditor = true
              },
              onUpdateStatus = { status -> onUpdateStatus(session.id, status) },
              onDelete = { onDeleteLecture(session.id) }
            )
          }
        }
      }
    }

    if (courses.isNotEmpty()) {
      FloatingActionButton(
        onClick = {
          editingLecture = null
          showEditor = true
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(20.dp)
          .testTag("add_lecture_fab")
      ) {
        Icon(Icons.Default.Add, contentDescription = "Schedule Lecture")
      }
    }
  }

  if (showEditor && courses.isNotEmpty()) {
    LectureEditorDialog(
      initialLecture = editingLecture,
      courses = courses,
      defaultDay = selectedDayFilter ?: 1L,
      onDismiss = { showEditor = false },
      onSave = { course, topic, venue, day, startMin, duration, type, status, notes ->
        onSaveLecture(
          editingLecture?.id,
          course,
          topic,
          venue,
          day,
          startMin,
          duration,
          type,
          status,
          notes
        ) {
          showEditor = false
        }
      }
    )
  }
}

@Composable
private fun LectureCard(
  session: LectureSession,
  hasConflict: Boolean,
  onEdit: () -> Unit,
  onUpdateStatus: (SessionStatus) -> Unit,
  onDelete: () -> Unit
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(8.dp)
          ) {
            Text(
              text = "${GradingEngine.dayNameShort(session.dayOfWeek)} ${GradingEngine.formatTimeMinutes(session.startTimeMinutes)}–${GradingEngine.formatTimeMinutes(session.endTimeMinutes)}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
          }
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(8.dp)
          ) {
            Text(
              text = session.typeEnum.label.uppercase(),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
          }
          if (hasConflict) {
            Icon(
              imageVector = Icons.Default.Warning,
              contentDescription = "Overlapping lecture",
              tint = AmberWarning,
              modifier = Modifier.size(18.dp)
            )
          }
        }
        SessionStatusBadge(status = session.statusEnum)
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "${session.courseCode} • ${session.courseTitle}",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = session.topic,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface
        )
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(
          imageVector = Icons.Default.LocationOn,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp)
        )
        Text(
          text = "${session.venue} • ${session.durationMinutes} mins",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      if (!session.notes.isNullOrBlank()) {
        Text(
          text = session.notes,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (session.statusEnum == SessionStatus.UPCOMING) {
            TextButton(
              onClick = { onUpdateStatus(SessionStatus.IN_PROGRESS) },
              modifier = Modifier.heightIn(min = 48.dp)
            ) {
              Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.size(4.dp))
              Text("Start")
            }
          }
          if (session.statusEnum != SessionStatus.COMPLETED) {
            TextButton(
              onClick = { onUpdateStatus(SessionStatus.COMPLETED) },
              modifier = Modifier.heightIn(min = 48.dp)
            ) {
              Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.size(4.dp))
              Text("Complete")
            }
          }
        }

        Row {
          IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Edit, contentDescription = "Edit lecture")
          }
          IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
            Icon(
              Icons.Default.Delete,
              contentDescription = "Delete lecture",
              tint = MaterialTheme.colorScheme.error
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LectureEditorDialog(
  initialLecture: LectureSession?,
  courses: List<Course>,
  defaultDay: Long,
  onDismiss: () -> Unit,
  onSave: (
    course: Course,
    topic: String,
    venue: String,
    dayOfWeek: Long,
    startTimeMinutes: Long,
    durationMinutes: Long,
    lectureType: LectureType,
    sessionStatus: SessionStatus,
    notes: String?
  ) -> Unit
) {
  var selectedCourse by remember {
    mutableStateOf(
      courses.firstOrNull { it.id == initialLecture?.courseId } ?: courses.first()
    )
  }
  var showCourseDropdown by remember { mutableStateOf(false) }
  var topic by remember { mutableStateOf(initialLecture?.topic ?: "") }
  var venue by remember { mutableStateOf(initialLecture?.venue ?: "") }
  var dayOfWeek by remember { mutableLongStateOf(initialLecture?.dayOfWeek ?: defaultDay) }
  var hourText by remember {
    mutableStateOf(((initialLecture?.startTimeMinutes ?: 540L) / 60).toString().padStart(2, '0'))
  }
  var minuteText by remember {
    mutableStateOf(((initialLecture?.startTimeMinutes ?: 540L) % 60).toString().padStart(2, '0'))
  }
  var durationMinutes by remember { mutableLongStateOf(initialLecture?.durationMinutes ?: 120L) }
  var lectureType by remember { mutableStateOf(initialLecture?.typeEnum ?: LectureType.LECTURE) }
  var sessionStatus by remember { mutableStateOf(initialLecture?.statusEnum ?: SessionStatus.UPCOMING) }
  var notes by remember { mutableStateOf(initialLecture?.notes ?: "") }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (initialLecture == null) "Schedule Lecture" else "Edit Lecture",
        style = MaterialTheme.typography.headlineSmall
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        if (initialLecture == null) {
          Box {
            OutlinedButton(
              onClick = { showCourseDropdown = true },
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
            ) {
              Text("${selectedCourse.courseCode} — ${selectedCourse.courseTitle}", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            DropdownMenu(
              expanded = showCourseDropdown,
              onDismissRequest = { showCourseDropdown = false }
            ) {
              courses.forEach { course ->
                DropdownMenuItem(
                  text = { Text("${course.courseCode} — ${course.courseTitle}") },
                  onClick = {
                    selectedCourse = course
                    showCourseDropdown = false
                  }
                )
              }
            }
          }
        } else {
          Text(
            text = "${selectedCourse.courseCode} — ${selectedCourse.courseTitle}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
          )
        }

        OutlinedTextField(
          value = topic,
          onValueChange = { topic = it },
          label = { Text("Lecture Topic") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("lecture_topic_input")
        )
        OutlinedTextField(
          value = venue,
          onValueChange = { venue = it },
          label = { Text("Venue / Hall (e.g. LT-2)") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("lecture_venue_input")
        )

        Text("Day of Week", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items((1L..7L).toList()) { day ->
            FilterChip(
              selected = dayOfWeek == day,
              onClick = { dayOfWeek = day },
              label = { Text(GradingEngine.dayNameShort(day)) }
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = hourText,
            onValueChange = { hourText = it.filter { c -> c.isDigit() }.take(2) },
            label = { Text("Hour (0–23)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = minuteText,
            onValueChange = { minuteText = it.filter { c -> c.isDigit() }.take(2) },
            label = { Text("Min (0–59)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f)
          )
        }

        Text("Duration", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(60L, 90L, 120L, 180L).forEach { dur ->
            FilterChip(
              selected = durationMinutes == dur,
              onClick = { durationMinutes = dur },
              label = { Text("${dur}m") }
            )
          }
        }

        Text("Session Type", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(LectureType.entries) { type ->
            FilterChip(
              selected = lectureType == type,
              onClick = { lectureType = type },
              label = { Text(type.label) }
            )
          }
        }

        if (initialLecture != null) {
          Text("Status", style = MaterialTheme.typography.labelLarge)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SessionStatus.entries) { st ->
              FilterChip(
                selected = sessionStatus == st,
                onClick = { sessionStatus = st },
                label = { Text(st.label) }
              )
            }
          }
        }

        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Session Notes (optional)") },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth()
        )

        if (errorText != null) {
          Text(
            text = errorText!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val h = hourText.toLongOrNull()
          val m = minuteText.toLongOrNull()
          when {
            topic.trim().isEmpty() -> errorText = "Enter a lecture topic."
            venue.trim().isEmpty() -> errorText = "Enter a lecture venue."
            h == null || h !in 0L..23L -> errorText = "Hour must be between 0 and 23."
            m == null || m !in 0L..59L -> errorText = "Minute must be between 0 and 59."
            else -> {
              val startMinutes = (h * 60L + m).coerceAtMost(1425L)
              onSave(
                selectedCourse,
                topic.trim(),
                venue.trim(),
                dayOfWeek,
                startMinutes,
                durationMinutes,
                lectureType,
                sessionStatus,
                notes.trim().takeIf { it.isNotEmpty() }
              )
            }
          }
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("save_lecture_button")
      ) {
        Text("Save Lecture")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}
