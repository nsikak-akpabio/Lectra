package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.Course
import com.example.data.model.CourseStatus
import com.example.data.model.GradingEngine
import com.example.data.model.SessionStatus
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CrimsonErrorContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer

@Composable
fun CourseStatusBadge(status: CourseStatus, modifier: Modifier = Modifier) {
  val (bg, fg) = when (status) {
    CourseStatus.PUBLISHED -> EmeraldSuccessContainer to EmeraldSuccess
    CourseStatus.COMPILED -> AmberWarningContainer to AmberWarning
    CourseStatus.DRAFT -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
  }
  Surface(
    color = bg,
    shape = RoundedCornerShape(8.dp),
    modifier = modifier
  ) {
    Text(
      text = status.label.uppercase(),
      style = MaterialTheme.typography.labelSmall,
      color = fg,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    )
  }
}

@Composable
fun SessionStatusBadge(status: SessionStatus, modifier: Modifier = Modifier) {
  val (bg, fg) = when (status) {
    SessionStatus.COMPLETED -> EmeraldSuccessContainer to EmeraldSuccess
    SessionStatus.IN_PROGRESS -> AmberWarningContainer to AmberWarning
    SessionStatus.CANCELLED -> CrimsonErrorContainer to CrimsonError
    SessionStatus.UPCOMING -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
  }
  Surface(
    color = bg,
    shape = RoundedCornerShape(8.dp),
    modifier = modifier
  ) {
    Text(
      text = status.label.uppercase(),
      style = MaterialTheme.typography.labelSmall,
      color = fg,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    )
  }
}

@Composable
fun LetterGradePill(letter: String, modifier: Modifier = Modifier) {
  val (bg, fg) = when (letter) {
    "A" -> EmeraldSuccessContainer to EmeraldSuccess
    "B" -> Color(0xFFDBEAFE) to Color(0xFF1D4ED8)
    "C" -> Color(0xFFE0F2FE) to Color(0xFF0369A1)
    "D", "E" -> AmberWarningContainer to AmberWarning
    else -> CrimsonErrorContainer to CrimsonError
  }
  Surface(
    color = bg,
    shape = RoundedCornerShape(10.dp),
    modifier = modifier.size(36.dp)
  ) {
    Box(contentAlignment = Alignment.Center) {
      Text(
        text = letter,
        style = MaterialTheme.typography.titleSmall,
        color = fg
      )
    }
  }
}

@Composable
fun GradeDistributionChart(
  distribution: Map<String, Int>,
  modifier: Modifier = Modifier
) {
  val letters = GradingEngine.letterOrder
  val maxCount = (distribution.values.maxOrNull() ?: 1).coerceAtLeast(1)
  val barColors = mapOf(
    "A" to EmeraldSuccess,
    "B" to MaterialTheme.colorScheme.primary,
    "C" to Color(0xFF0284C7),
    "D" to AmberWarning,
    "E" to Color(0xFFEA580C),
    "F" to CrimsonError
  )
  val trackColor = MaterialTheme.colorScheme.surfaceVariant

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(92.dp)
    ) {
      val count = letters.size
      val spacing = 12.dp.toPx()
      val totalSpacing = spacing * (count - 1)
      val barWidth = ((size.width - totalSpacing) / count).coerceAtLeast(10f)
      val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

      letters.forEachIndexed { index, letter ->
        val x = index * (barWidth + spacing)
        drawRoundRect(
          color = trackColor,
          topLeft = Offset(x, 0f),
          size = Size(barWidth, size.height),
          cornerRadius = radius
        )
        val value = distribution[letter] ?: 0
        if (value > 0) {
          val fraction = value.toFloat() / maxCount.toFloat()
          val barHeight = (size.height * fraction).coerceAtLeast(8.dp.toPx())
          drawRoundRect(
            color = barColors[letter] ?: trackColor,
            topLeft = Offset(x, size.height - barHeight),
            size = Size(barWidth, barHeight),
            cornerRadius = radius
          )
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      letters.forEach { letter ->
        val count = distribution[letter] ?: 0
        Column(
          modifier = Modifier.weight(1f),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Text(
            text = letter,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }
  }
}

@Composable
fun EmptyStateCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  actionLabel: String? = null,
  actionTag: String = "empty_state_action",
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    shape = MaterialTheme.shapes.large,
    modifier = modifier.fillMaxWidth()
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.size(60.dp)
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(28.dp)
          )
        }
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
      )
      if (actionLabel != null && onAction != null) {
        Spacer(modifier = Modifier.height(4.dp))
        Button(
          onClick = onAction,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(actionTag)
        ) {
          Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text(actionLabel)
        }
      }
    }
  }
}

@Composable
fun CourseEditorDialog(
  initialCourse: Course?,
  defaultDepartment: String,
  onDismiss: () -> Unit,
  onSave: (
    courseCode: String,
    courseTitle: String,
    semester: String,
    department: String,
    creditUnits: Long,
    caWeight: Long,
    examWeight: Long
  ) -> Unit
) {
  var code by remember { mutableStateOf(initialCourse?.courseCode ?: "") }
  var title by remember { mutableStateOf(initialCourse?.courseTitle ?: "") }
  var semester by remember { mutableStateOf(initialCourse?.semester ?: "2026/2027 First Semester") }
  var department by remember {
    mutableStateOf(initialCourse?.department ?: defaultDepartment.ifBlank { "Computer Science" })
  }
  var unitsText by remember { mutableStateOf((initialCourse?.creditUnits ?: 3L).toString()) }
  var caWeight by remember { mutableLongStateOf(initialCourse?.caWeight ?: 30L) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (initialCourse == null) "Create Course" else "Edit Course",
        style = MaterialTheme.typography.headlineSmall
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        OutlinedTextField(
          value = code,
          onValueChange = { code = it },
          label = { Text("Course Code (e.g. CSC 301)") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("course_code_input")
        )
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Course Title") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("course_title_input")
        )
        OutlinedTextField(
          value = semester,
          onValueChange = { semester = it },
          label = { Text("Semester / Session") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = department,
            onValueChange = { department = it },
            label = { Text("Department") },
            singleLine = true,
            modifier = Modifier.weight(1.6f)
          )
          OutlinedTextField(
            value = unitsText,
            onValueChange = { unitsText = it.filter { ch -> ch.isDigit() }.take(2) },
            label = { Text("Units") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(0.8f)
          )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Assessment Split: $caWeight% CA / ${100 - caWeight}% Exam",
            style = MaterialTheme.typography.labelLarge
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(20L, 30L, 40L).forEach { preset ->
              FilterChip(
                selected = caWeight == preset,
                onClick = { caWeight = preset },
                label = { Text("$preset/${100 - preset}") }
              )
            }
          }
        }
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
          val cleanCode = code.trim()
          val cleanTitle = title.trim()
          val cleanSem = semester.trim()
          val cleanDept = department.trim()
          val units = unitsText.toLongOrNull()
          when {
            cleanCode.length < 2 -> errorText = "Enter a valid course code (min 2 chars)."
            cleanTitle.length < 2 -> errorText = "Enter a course title (min 2 chars)."
            cleanSem.length < 2 -> errorText = "Enter a semester name."
            cleanDept.length < 2 -> errorText = "Enter a department name."
            units == null || units !in 1L..12L -> errorText = "Credit units must be 1–12."
            else -> onSave(cleanCode, cleanTitle, cleanSem, cleanDept, units, caWeight, 100L - caWeight)
          }
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("save_course_button")
      ) {
        Text("Save Course")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}
