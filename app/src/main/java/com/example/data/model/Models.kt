package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.roundToInt

enum class CourseStatus(val label: String) {
  DRAFT("Draft"),
  COMPILED("Compiled"),
  PUBLISHED("Published");

  companion object {
    fun fromRaw(raw: String?): CourseStatus =
      entries.firstOrNull { it.name == raw } ?: DRAFT
  }
}

enum class LectureType(val label: String) {
  LECTURE("Lecture"),
  LAB("Lab"),
  TUTORIAL("Tutorial"),
  EXAM("Exam");

  companion object {
    fun fromRaw(raw: String?): LectureType =
      entries.firstOrNull { it.name == raw } ?: LECTURE
  }
}

enum class SessionStatus(val label: String) {
  UPCOMING("Upcoming"),
  IN_PROGRESS("In Progress"),
  COMPLETED("Completed"),
  CANCELLED("Cancelled");

  companion object {
    fun fromRaw(raw: String?): SessionStatus =
      entries.firstOrNull { it.name == raw } ?: UPCOMING
  }
}

enum class GradeStatus(val label: String) {
  DRAFT("Draft"),
  COMPILED("Compiled"),
  PUBLISHED("Published");

  companion object {
    fun fromRaw(raw: String?): GradeStatus =
      entries.firstOrNull { it.name == raw } ?: DRAFT
  }
}

@Keep
@IgnoreExtraProperties
data class LecturerProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val title: String = "Dr.",
  val department: String = "",
  val institution: String = "",
  val email: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Course(
  @DocumentId val id: String = "",
  val userId: String = "",
  val courseCode: String = "",
  val courseTitle: String = "",
  val semester: String = "",
  val department: String = "",
  val creditUnits: Long = 3L,
  val caWeight: Long = 30L,
  val examWeight: Long = 70L,
  val status: String = CourseStatus.DRAFT.name,
  val studentCount: Long = 0L,
  val publishedCount: Long = 0L,
  val averageScore: Double = 0.0,
  val passRate: Double = 0.0,
  @ServerTimestamp val compiledAt: Timestamp? = null,
  @ServerTimestamp val publishedAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  val courseStatus: CourseStatus get() = CourseStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class LectureSession(
  @DocumentId val id: String = "",
  val userId: String = "",
  val courseId: String = "",
  val courseCode: String = "",
  val courseTitle: String = "",
  val topic: String = "",
  val venue: String = "",
  val dayOfWeek: Long = 1L,
  val startTimeMinutes: Long = 540L,
  val durationMinutes: Long = 60L,
  val lectureType: String = LectureType.LECTURE.name,
  val sessionStatus: String = SessionStatus.UPCOMING.name,
  val notes: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  val typeEnum: LectureType get() = LectureType.fromRaw(lectureType)
  val statusEnum: SessionStatus get() = SessionStatus.fromRaw(sessionStatus)
  val endTimeMinutes: Long get() = startTimeMinutes + durationMinutes
}

@Keep
@IgnoreExtraProperties
data class StudentGrade(
  @DocumentId val id: String = "",
  val userId: String = "",
  val courseId: String = "",
  val matricNumber: String = "",
  val studentName: String = "",
  val caScore: Double = 0.0,
  val examScore: Double = 0.0,
  val totalScore: Double = 0.0,
  val letterGrade: String = "F",
  val gradePoint: Double = 0.0,
  val gradeStatus: String = GradeStatus.DRAFT.name,
  val remark: String = "Pending",
  val feedback: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  val statusEnum: GradeStatus get() = GradeStatus.fromRaw(gradeStatus)
}

@Keep
@IgnoreExtraProperties
data class GradePublication(
  @DocumentId val id: String = "",
  val userId: String = "",
  val courseId: String = "",
  val courseCode: String = "",
  val courseTitle: String = "",
  val semester: String = "",
  val publicationRef: String = "",
  val studentCount: Long = 0L,
  val averageScore: Double = 0.0,
  val passRate: Double = 0.0,
  val lecturerName: String = "",
  @ServerTimestamp val publishedAt: Timestamp? = null
)

data class ComputedGradeResult(
  val totalScore: Double,
  val letterGrade: String,
  val gradePoint: Double,
  val remark: String
)

data class CourseGradeStats(
  val studentCount: Int,
  val averageScore: Double,
  val highestScore: Double,
  val lowestScore: Double,
  val passRate: Double,
  val distribution: Map<String, Int>
)

object GradingEngine {
  val letterOrder = listOf("A", "B", "C", "D", "E", "F")

  fun compute(caScore: Double, examScore: Double, caWeight: Long, examWeight: Long): ComputedGradeResult {
    val safeCa = caScore.coerceIn(0.0, caWeight.toDouble().coerceAtLeast(0.0))
    val safeExam = examScore.coerceIn(0.0, examWeight.toDouble().coerceAtLeast(0.0))
    val rawTotal = (safeCa + safeExam).coerceIn(0.0, 100.0)
    val total = (rawTotal * 100.0).roundToInt() / 100.0
    return when {
      total >= 70.0 -> ComputedGradeResult(total, "A", 5.0, "Distinction")
      total >= 60.0 -> ComputedGradeResult(total, "B", 4.0, "Very Good")
      total >= 50.0 -> ComputedGradeResult(total, "C", 3.0, "Credit")
      total >= 45.0 -> ComputedGradeResult(total, "D", 2.0, "Pass")
      total >= 40.0 -> ComputedGradeResult(total, "E", 1.0, "Marginal Pass")
      else -> ComputedGradeResult(total, "F", 0.0, "Carryover")
    }
  }

  fun computeStats(grades: List<StudentGrade>): CourseGradeStats {
    if (grades.isEmpty()) {
      return CourseGradeStats(
        studentCount = 0,
        averageScore = 0.0,
        highestScore = 0.0,
        lowestScore = 0.0,
        passRate = 0.0,
        distribution = letterOrder.associateWith { 0 }
      )
    }
    val totals = grades.map { it.totalScore }
    val avg = (totals.average() * 100.0).roundToInt() / 100.0
    val highest = totals.maxOrNull() ?: 0.0
    val lowest = totals.minOrNull() ?: 0.0
    val passed = grades.count { it.totalScore >= 40.0 }
    val passRate = ((passed * 100.0 / grades.size) * 10.0).roundToInt() / 10.0
    val counts = letterOrder.associateWith { letter -> grades.count { it.letterGrade == letter } }
    return CourseGradeStats(
      studentCount = grades.size,
      averageScore = avg,
      highestScore = highest,
      lowestScore = lowest,
      passRate = passRate,
      distribution = counts
    )
  }

  data class ParsedCsvGradeRow(
    val matricNumber: String,
    val studentName: String,
    val caScore: Double,
    val examScore: Double
  )

  fun parseCsvRows(rawText: String, caWeight: Long, examWeight: Long): List<ParsedCsvGradeRow> {
    val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val results = mutableListOf<ParsedCsvGradeRow>()
    for (line in lines) {
      val parts = line.split(',', ';', '\t').map { it.trim() }
      if (parts.size < 4) continue
      val matric = parts[0]
      val name = parts[1]
      val ca = parts[2].toDoubleOrNull()
      val exam = parts[3].toDoubleOrNull()
      if (matric.length >= 2 && name.length >= 2 && ca != null && exam != null) {
        results.add(
          ParsedCsvGradeRow(
            matricNumber = matric.take(30),
            studentName = name.take(100),
            caScore = ca.coerceIn(0.0, caWeight.toDouble()),
            examScore = exam.coerceIn(0.0, examWeight.toDouble())
          )
        )
      }
    }
    return results
  }

  fun formatBroadsheetCsv(course: Course, grades: List<StudentGrade>): String {
    val sb = StringBuilder()
    sb.appendLine("Course,${course.courseCode} - ${course.courseTitle}")
    sb.appendLine("Semester,${course.semester}")
    sb.appendLine("Weights,CA ${course.caWeight}% | Exam ${course.examWeight}%")
    sb.appendLine("Matric Number,Student Name,CA Score,Exam Score,Total Score,Letter Grade,Grade Point,Status,Remark")
    grades.sortedBy { it.matricNumber }.forEach { g ->
      val safeName = g.studentName.replace(",", " ")
      sb.appendLine("${g.matricNumber},$safeName,${g.caScore},${g.examScore},${g.totalScore},${g.letterGrade},${g.gradePoint},${g.gradeStatus},${g.remark}")
    }
    return sb.toString()
  }

  fun formatTimeMinutes(minutes: Long): String {
    val clamped = minutes.coerceIn(0L, 1439L)
    val hour24 = (clamped / 60).toInt()
    val min = (clamped % 60).toInt()
    return "%02d:%02d".format(hour24, min)
  }

  fun dayNameShort(dayOfWeek: Long): String = when (dayOfWeek.toInt()) {
    1 -> "Mon"
    2 -> "Tue"
    3 -> "Wed"
    4 -> "Thu"
    5 -> "Fri"
    6 -> "Sat"
    else -> "Sun"
  }

  fun dayNameFull(dayOfWeek: Long): String = when (dayOfWeek.toInt()) {
    1 -> "Monday"
    2 -> "Tuesday"
    3 -> "Wednesday"
    4 -> "Thursday"
    5 -> "Friday"
    6 -> "Saturday"
    else -> "Sunday"
  }
}
