package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Grading
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Course
import com.example.data.model.CourseStatus
import com.example.data.model.GradePublication
import com.example.data.model.GradingEngine
import com.example.data.model.LecturerProfile
import com.example.data.model.StudentGrade
import com.example.ui.components.CourseStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradeDistributionChart
import com.example.ui.components.LetterGradePill
import com.example.ui.state.UiState
import com.example.ui.theme.EmeraldSuccess
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun GradesScreen(
  profileState: UiState<LecturerProfile?>,
  coursesState: UiState<List<Course>>,
  gradesState: UiState<List<StudentGrade>>,
  publicationsState: UiState<List<GradePublication>>,
  selectedCourseId: String?,
  searchQuery: String,
  onSelectCourse: (String) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onOpenNewCourse: () -> Unit,
  onEditCourse: (Course) -> Unit,
  onDeleteCourse: (String) -> Unit,
  onSaveGrade: (
    gradeId: String?,
    course: Course,
    matricNumber: String,
    studentName: String,
    caScore: Double,
    examScore: Double,
    feedback: String?,
    onDone: () -> Unit
  ) -> Unit,
  onBulkImport: (
    course: Course,
    rows: List<GradingEngine.ParsedCsvGradeRow>,
    onDone: () -> Unit
  ) -> Unit,
  onDeleteGrade: (String) -> Unit,
  onCompileGrades: (Course, List<StudentGrade>) -> Unit,
  onPublishGrades: (Course, List<StudentGrade>, String) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val profile = (profileState as? UiState.Success)?.data
  val courses = (coursesState as? UiState.Success)?.data ?: emptyList()
  val allGrades = (gradesState as? UiState.Success)?.data ?: emptyList()
  val publications = (publicationsState as? UiState.Success)?.data ?: emptyList()

  val activeCourse = remember(courses, selectedCourseId) {
    courses.firstOrNull { it.id == selectedCourseId } ?: courses.firstOrNull()
  }
  val courseGrades = remember(allGrades, activeCourse) {
    if (activeCourse == null) emptyList() else allGrades.filter { it.courseId == activeCourse.id }
  }
  val filteredGrades = remember(courseGrades, searchQuery) {
    val q = searchQuery.trim().lowercase()
    if (q.isEmpty()) courseGrades
    else courseGrades.filter {
      it.studentName.lowercase().contains(q) || it.matricNumber.lowercase().contains(q)
    }
  }
  val stats = remember(courseGrades) { GradingEngine.computeStats(courseGrades) }
  val coursePublications = remember(publications, activeCourse) {
    if (activeCourse == null) emptyList() else publications.filter { it.courseId == activeCourse.id }
  }

  var activeTab by remember { mutableIntStateOf(0) }
  var showGradeDialog by remember { mutableStateOf(false) }
  var editingGrade by remember { mutableStateOf<StudentGrade?>(null) }
  var showBulkImportDialog by remember { mutableStateOf(false) }
  var showPublishConfirm by remember { mutableStateOf(false) }
  var showDeleteCourseConfirm by remember { mutableStateOf(false) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    if (courses.isEmpty()) {
      Box(
        modifier = Modifier
          .widthIn(max = 600.dp)
          .padding(16.dp)
      ) {
        EmptyStateCard(
          icon = Icons.Default.Grading,
          title = "No courses available for grading",
          subtitle = "Create a course with your preferred CA and Exam weightings to start inputting student scores.",
          actionLabel = "Create Course",
          actionTag = "grades_empty_course_btn",
          onAction = onOpenNewCourse
        )
      }
      return
    }

    val course = activeCourse ?: return

    Column(
      modifier = Modifier
        .widthIn(max = 840.dp)
        .fillMaxSize()
    ) {
      // Course Picker Strip
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        items(courses, key = { it.id }) { item ->
          FilterChip(
            selected = item.id == course.id,
            onClick = { onSelectCourse(item.id) },
            label = { Text(item.courseCode) },
            modifier = Modifier.testTag("course_chip_${item.courseCode}")
          )
        }
        item {
          FilledTonalButton(
            onClick = onOpenNewCourse,
            modifier = Modifier
              .heightIn(min = 40.dp)
              .testTag("grades_new_course_chip")
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(4.dp))
            Text("Course")
          }
        }
      }

      // Active Course Summary Header
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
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
            verticalArrangement = Arrangement.spacedBy(3.dp)
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "${course.courseCode} • ${course.creditUnits} Units",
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
              text = "${course.semester} • CA ${course.caWeight}% / Exam ${course.examWeight}%",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Row {
            IconButton(onClick = { onEditCourse(course) }, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Default.Edit, contentDescription = "Edit course")
            }
            IconButton(onClick = { showDeleteCourseConfirm = true }, modifier = Modifier.size(48.dp)) {
              Icon(
                Icons.Default.Delete,
                contentDescription = "Delete course",
                tint = MaterialTheme.colorScheme.error
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // 3-Stage Workflow Tabs: Input -> Compile -> Publish
      TabRow(
        selectedTabIndex = activeTab,
        containerColor = MaterialTheme.colorScheme.surface
      ) {
        Tab(
          selected = activeTab == 0,
          onClick = { activeTab = 0 },
          text = { Text("Input (${courseGrades.size})") },
          modifier = Modifier.testTag("grades_tab_input")
        )
        Tab(
          selected = activeTab == 1,
          onClick = { activeTab = 1 },
          text = { Text("Compile") },
          modifier = Modifier.testTag("grades_tab_compile")
        )
        Tab(
          selected = activeTab == 2,
          onClick = { activeTab = 2 },
          text = { Text("Publish") },
          modifier = Modifier.testTag("grades_tab_publish")
        )
      }

      when (activeTab) {
        // TAB 0: INPUT GRADES
        0 -> {
          LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            item {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Button(
                  onClick = {
                    editingGrade = null
                    showGradeDialog = true
                  },
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("add_student_grade_btn")
                ) {
                  Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(6.dp))
                  Text("Add Score")
                }
                OutlinedButton(
                  onClick = { showBulkImportDialog = true },
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("bulk_import_grades_btn")
                ) {
                  Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(6.dp))
                  Text("Bulk CSV")
                }
              }
            }

            if (courseGrades.isNotEmpty()) {
              item {
                OutlinedTextField(
                  value = searchQuery,
                  onValueChange = onSearchQueryChange,
                  leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                  label = { Text("Search matric number or student name") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth()
                )
              }
            }

            if (filteredGrades.isEmpty()) {
              item {
                EmptyStateCard(
                  icon = Icons.Default.Grading,
                  title = if (courseGrades.isEmpty()) "No student scores entered yet" else "No matching students",
                  subtitle = if (courseGrades.isEmpty()) {
                    "Add student CA (0–${course.caWeight}) and Exam (0–${course.examWeight}) scores individually or import a CSV roster."
                  } else {
                    "Try a different matric number or student name."
                  },
                  actionLabel = if (courseGrades.isEmpty()) "Input First Grade" else null,
                  actionTag = "empty_input_grade_btn",
                  onAction = if (courseGrades.isEmpty()) {
                    {
                      editingGrade = null
                      showGradeDialog = true
                    }
                  } else null
                )
              }
            } else {
              items(filteredGrades, key = { it.id }) { grade ->
                StudentGradeRowCard(
                  grade = grade,
                  course = course,
                  onEdit = {
                    editingGrade = grade
                    showGradeDialog = true
                  },
                  onDelete = { onDeleteGrade(grade.id) }
                )
              }
            }
          }
        }

        // TAB 1: COMPILE & ANALYTICS
        1 -> {
          LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            item {
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(
                  modifier = Modifier.padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text("Class Analytics", style = MaterialTheme.typography.titleLarge)
                    CourseStatusBadge(status = course.courseStatus)
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    MetricPill("Students", stats.studentCount.toString(), Modifier.weight(1f))
                    MetricPill("Mean", "${stats.averageScore}%", Modifier.weight(1f))
                    MetricPill("Pass Rate", "${stats.passRate}%", Modifier.weight(1f))
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    MetricPill("Highest", "${stats.highestScore}", Modifier.weight(1f))
                    MetricPill("Lowest", "${stats.lowestScore}", Modifier.weight(1f))
                  }

                  Text("Grade Distribution", style = MaterialTheme.typography.titleSmall)
                  GradeDistributionChart(distribution = stats.distribution)

                  Button(
                    onClick = { onCompileGrades(course, courseGrades) },
                    enabled = courseGrades.isNotEmpty(),
                    modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(min = 50.dp)
                      .testTag("compile_grades_button")
                  ) {
                    Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Compile All Results (${courseGrades.size})")
                  }
                }
              }
            }

            if (courseGrades.isNotEmpty()) {
              item {
                Text("Compiled Broadsheet Preview", style = MaterialTheme.typography.titleMedium)
              }
              items(courseGrades.sortedByDescending { it.totalScore }, key = { "compile_${it.id}" }) { g ->
                Card(
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  shape = MaterialTheme.shapes.small,
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(g.matricNumber, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                      Text(g.studentName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Text("${g.totalScore}%", style = MaterialTheme.typography.titleSmall)
                      LetterGradePill(letter = g.letterGrade)
                    }
                  }
                }
              }
            }
          }
        }

        // TAB 2: PUBLISH & BROADSHEET EXPORT
        2 -> {
          LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            item {
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(
                  modifier = Modifier.padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Icon(
                      imageVector = Icons.Default.Verified,
                      contentDescription = null,
                      tint = if (course.courseStatus == CourseStatus.PUBLISHED) EmeraldSuccess else MaterialTheme.colorScheme.primary
                    )
                    Column {
                      Text("Publish Official Broadsheet", style = MaterialTheme.typography.titleLarge)
                      Text(
                        text = if (course.courseStatus == CourseStatus.PUBLISHED) {
                          "Latest results are published. Re-publish anytime after score amendments."
                        } else {
                          "Stamp and publish compiled student grades for departmental & student release."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }
                  }

                  ChecklistRow("Students scored", courseGrades.isNotEmpty(), "${courseGrades.size} records")
                  ChecklistRow(
                    "Results compiled",
                    course.courseStatus != CourseStatus.DRAFT,
                    if (course.courseStatus == CourseStatus.DRAFT) "Auto-compiles on publish" else "Verified"
                  )
                  ChecklistRow("Class average / pass rate", courseGrades.isNotEmpty(), "${stats.averageScore}% avg • ${stats.passRate}% pass")

                  Button(
                    onClick = { showPublishConfirm = true },
                    enabled = courseGrades.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                      containerColor = EmeraldSuccess,
                      contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(min = 50.dp)
                      .testTag("publish_grades_button")
                  ) {
                    Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Publish Grades (${courseGrades.size})")
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    OutlinedButton(
                      onClick = {
                        val csv = GradingEngine.formatBroadsheetCsv(course, courseGrades)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                          type = "text/plain"
                          putExtra(Intent.EXTRA_SUBJECT, "${course.courseCode} Official Grade Broadsheet")
                          putExtra(Intent.EXTRA_TEXT, csv)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Grade CSV"))
                      },
                      enabled = courseGrades.isNotEmpty(),
                      modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("share_csv_button")
                    ) {
                      Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.size(6.dp))
                      Text("Share CSV")
                    }
                  }
                }
              }
            }

            item {
              Text("Publication History", style = MaterialTheme.typography.titleMedium)
            }

            if (coursePublications.isEmpty()) {
              item {
                EmptyStateCard(
                  icon = Icons.Default.Publish,
                  title = "Not published yet",
                  subtitle = "When you publish grades for ${course.courseCode}, an immutable release stamp appears here."
                )
              }
            } else {
              items(coursePublications, key = { it.id }) { pub ->
                val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
                val dateLabel = pub.publishedAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now"
                Card(
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  shape = MaterialTheme.shapes.medium,
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Text(
                        text = pub.publicationRef,
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldSuccess
                      )
                      Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }
                    Text(
                      text = "${pub.studentCount} students • Avg ${pub.averageScore}% • Pass ${pub.passRate}%",
                      style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                      text = "Authorized by ${pub.lecturerName}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showGradeDialog && activeCourse != null) {
    GradeEditorDialog(
      course = activeCourse,
      initialGrade = editingGrade,
      onDismiss = { showGradeDialog = false },
      onSave = { matric, name, ca, exam, feedback ->
        onSaveGrade(editingGrade?.id, activeCourse, matric, name, ca, exam, feedback) {
          showGradeDialog = false
        }
      }
    )
  }

  if (showBulkImportDialog && activeCourse != null) {
    BulkCsvImportDialog(
      course = activeCourse,
      onDismiss = { showBulkImportDialog = false },
      onImport = { rows ->
        onBulkImport(activeCourse, rows) {
          showBulkImportDialog = false
        }
      }
    )
  }

  if (showPublishConfirm && activeCourse != null) {
    val lecturerLabel = profile?.let { "${it.title} ${it.displayName}".trim() } ?: "Course Lecturer"
    AlertDialog(
      onDismissRequest = { showPublishConfirm = false },
      title = { Text("Publish ${activeCourse.courseCode} Grades?") },
      text = {
        Text(
          "This will compile and officially publish ${courseGrades.size} student grades (Avg: ${stats.averageScore}%, Pass Rate: ${stats.passRate}%) under $lecturerLabel."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showPublishConfirm = false
            onPublishGrades(activeCourse, courseGrades, lecturerLabel)
          },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Confirm Publish")
        }
      },
      dismissButton = {
        TextButton(onClick = { showPublishConfirm = false }) { Text("Cancel") }
      }
    )
  }

  if (showDeleteCourseConfirm && activeCourse != null) {
    AlertDialog(
      onDismissRequest = { showDeleteCourseConfirm = false },
      title = { Text("Delete ${activeCourse.courseCode}?") },
      text = {
        Text("This permanently removes the course along with its scheduled lectures and entered grade records.")
      },
      confirmButton = {
        Button(
          onClick = {
            showDeleteCourseConfirm = false
            onDeleteCourse(activeCourse.id)
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteCourseConfirm = false }) { Text("Cancel") }
      }
    )
  }
}

@Composable
private fun StudentGradeRowCard(
  grade: StudentGrade,
  course: Course,
  onEdit: () -> Unit,
  onDelete: () -> Unit
) {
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
      Row(
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        LetterGradePill(letter = grade.letterGrade)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = grade.matricNumber,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
          )
          Text(
            text = grade.studentName,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = "CA ${grade.caScore}/${course.caWeight} • Exam ${grade.examScore}/${course.examWeight} • Total ${grade.totalScore} (${grade.gradeStatus})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
      Row {
        IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
          Icon(Icons.Default.Edit, contentDescription = "Edit score")
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
          Icon(
            Icons.Default.Delete,
            contentDescription = "Delete score",
            tint = MaterialTheme.colorScheme.error
          )
        }
      }
    }
  }
}

@Composable
private fun MetricPill(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(12.dp),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
  }
}

@Composable
private fun ChecklistRow(label: String, isDone: Boolean, detail: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        imageVector = Icons.Default.CheckCircle,
        contentDescription = null,
        tint = if (isDone) EmeraldSuccess else MaterialTheme.colorScheme.outline,
        modifier = Modifier.size(18.dp)
      )
      Text(label, style = MaterialTheme.typography.bodyMedium)
    }
    Text(detail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun GradeEditorDialog(
  course: Course,
  initialGrade: StudentGrade?,
  onDismiss: () -> Unit,
  onSave: (
    matricNumber: String,
    studentName: String,
    caScore: Double,
    examScore: Double,
    feedback: String?
  ) -> Unit
) {
  var matric by remember { mutableStateOf(initialGrade?.matricNumber ?: "") }
  var studentName by remember { mutableStateOf(initialGrade?.studentName ?: "") }
  var caText by remember { mutableStateOf(initialGrade?.caScore?.toString() ?: "") }
  var examText by remember { mutableStateOf(initialGrade?.examScore?.toString() ?: "") }
  var feedback by remember { mutableStateOf(initialGrade?.feedback ?: "") }
  var errorText by remember { mutableStateOf<String?>(null) }

  val caVal = caText.toDoubleOrNull() ?: 0.0
  val examVal = examText.toDoubleOrNull() ?: 0.0
  val preview = GradingEngine.compute(caVal, examVal, course.caWeight, course.examWeight)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (initialGrade == null) "Input Student Grade" else "Edit Student Grade",
        style = MaterialTheme.typography.headlineSmall
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedTextField(
          value = matric,
          onValueChange = { matric = it },
          label = { Text("Matric / Student ID") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("grade_matric_input")
        )
        OutlinedTextField(
          value = studentName,
          onValueChange = { studentName = it },
          label = { Text("Student Full Name") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("grade_student_name_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = caText,
            onValueChange = { caText = it },
            label = { Text("CA (0–${course.caWeight})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
              .weight(1f)
              .testTag("grade_ca_input")
          )
          OutlinedTextField(
            value = examText,
            onValueChange = { examText = it },
            label = { Text("Exam (0–${course.examWeight})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
              .weight(1f)
              .testTag("grade_exam_input")
          )
        }

        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column {
              Text("Live Computed Grade", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
              Text(
                text = "Total: ${preview.totalScore}% • GP ${preview.gradePoint} • ${preview.remark}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
              )
            }
            LetterGradePill(letter = preview.letterGrade)
          }
        }

        OutlinedTextField(
          value = feedback,
          onValueChange = { feedback = it },
          label = { Text("Lecturer Remark (optional)") },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth()
        )

        if (errorText != null) {
          Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val ca = caText.toDoubleOrNull()
          val exam = examText.toDoubleOrNull()
          when {
            matric.trim().length < 2 -> errorText = "Enter a valid matric number."
            studentName.trim().length < 2 -> errorText = "Enter student full name."
            ca == null || ca < 0.0 || ca > course.caWeight -> errorText = "CA must be between 0 and ${course.caWeight}."
            exam == null || exam < 0.0 || exam > course.examWeight -> errorText = "Exam must be between 0 and ${course.examWeight}."
            else -> onSave(matric.trim(), studentName.trim(), ca, exam, feedback.trim().takeIf { it.isNotEmpty() })
          }
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("save_grade_button")
      ) {
        Text("Save Grade")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}

@Composable
private fun BulkCsvImportDialog(
  course: Course,
  onDismiss: () -> Unit,
  onImport: (List<GradingEngine.ParsedCsvGradeRow>) -> Unit
) {
  var csvInput by remember { mutableStateOf("") }
  val parsedRows = remember(csvInput, course) {
    GradingEngine.parseCsvRows(csvInput, course.caWeight, course.examWeight)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Bulk CSV Score Import") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          text = "Paste one student per line using:\nMATRIC_NO, STUDENT_NAME, CA_SCORE, EXAM_SCORE",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "Example:\nCSC/2023/001, Adaeze Okafor, 26, 58\nCSC/2023/002, Musa Ibrahim, 21, 49",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(10.dp)
          )
        }
        OutlinedTextField(
          value = csvInput,
          onValueChange = { csvInput = it },
          label = { Text("Paste CSV rows") },
          minLines = 5,
          maxLines = 8,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("bulk_csv_input")
        )
        Text(
          text = "Detected ${parsedRows.size} valid student rows (clamped to ${course.caWeight}/${course.examWeight} max).",
          style = MaterialTheme.typography.labelMedium,
          color = if (parsedRows.isNotEmpty()) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onImport(parsedRows) },
        enabled = parsedRows.isNotEmpty(),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("confirm_bulk_import_button")
      ) {
        Text("Import ${parsedRows.size}")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}
