package com.example

import com.example.data.model.Course
import com.example.data.model.GradingEngine
import com.example.data.model.LectureSession
import com.example.data.model.SessionStatus
import com.example.data.model.StudentGrade
import com.example.ui.state.LectraViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GradingEngineTest {

  @Test
  fun compute_assignsCorrectLetterAndGradePoint() {
    val aGrade = GradingEngine.compute(caScore = 26.0, examScore = 54.0, caWeight = 30, examWeight = 70)
    assertEquals(80.0, aGrade.totalScore, 0.01)
    assertEquals("A", aGrade.letterGrade)
    assertEquals(5.0, aGrade.gradePoint, 0.01)

    val cGrade = GradingEngine.compute(caScore = 18.0, examScore = 36.0, caWeight = 30, examWeight = 70)
    assertEquals(54.0, cGrade.totalScore, 0.01)
    assertEquals("C", cGrade.letterGrade)
    assertEquals(3.0, cGrade.gradePoint, 0.01)

    val fGrade = GradingEngine.compute(caScore = 10.0, examScore = 22.0, caWeight = 30, examWeight = 70)
    assertEquals(32.0, fGrade.totalScore, 0.01)
    assertEquals("F", fGrade.letterGrade)
    assertEquals(0.0, fGrade.gradePoint, 0.01)
  }

  @Test
  fun parseCsvRows_parsesValidLinesAndClampsToWeights() {
    val raw = """
      CSC/2023/001, Adaeze Okafor, 25, 60
      CSC/2023/002, Musa Ibrahim, 35, 80
      invalid line
    """.trimIndent()

    val rows = GradingEngine.parseCsvRows(raw, caWeight = 30, examWeight = 70)
    assertEquals(2, rows.size)
    assertEquals(25.0, rows[0].caScore, 0.01)
    assertEquals(30.0, rows[1].caScore, 0.01)
    assertEquals(70.0, rows[1].examScore, 0.01)
  }

  @Test
  fun computeStats_calculatesMeanPassRateAndDistribution() {
    val grades = listOf(
      StudentGrade(id = "1", totalScore = 82.0, letterGrade = "A"),
      StudentGrade(id = "2", totalScore = 55.0, letterGrade = "C"),
      StudentGrade(id = "3", totalScore = 30.0, letterGrade = "F")
    )
    val stats = GradingEngine.computeStats(grades)
    assertEquals(3, stats.studentCount)
    assertEquals(55.67, stats.averageScore, 0.01)
    assertEquals(82.0, stats.highestScore, 0.01)
    assertEquals(30.0, stats.lowestScore, 0.01)
    assertEquals(66.7, stats.passRate, 0.1)
    assertEquals(1, stats.distribution["A"])
    assertEquals(1, stats.distribution["C"])
    assertEquals(1, stats.distribution["F"])
  }

  @Test
  fun findScheduleConflicts_detectsOverlappingSessions() {
    val lectures = listOf(
      LectureSession(id = "l1", dayOfWeek = 1, startTimeMinutes = 540, durationMinutes = 120, sessionStatus = SessionStatus.UPCOMING.name),
      LectureSession(id = "l2", dayOfWeek = 1, startTimeMinutes = 600, durationMinutes = 60, sessionStatus = SessionStatus.UPCOMING.name),
      LectureSession(id = "l3", dayOfWeek = 2, startTimeMinutes = 540, durationMinutes = 120, sessionStatus = SessionStatus.UPCOMING.name)
    )
    val conflicts = LectraViewModel.findScheduleConflicts(lectures)
    assertTrue("l1" in conflicts)
    assertTrue("l2" in conflicts)
    assertTrue("l3" !in conflicts)
  }

  @Test
  fun formatBroadsheetCsv_containsCourseHeaderAndRows() {
    val course = Course(courseCode = "CSC 301", courseTitle = "Algorithms", semester = "Harmattan", caWeight = 30, examWeight = 70)
    val grades = listOf(
      StudentGrade(matricNumber = "CSC/01", studentName = "Ada", caScore = 24.0, examScore = 56.0, totalScore = 80.0, letterGrade = "A", gradePoint = 5.0, gradeStatus = "PUBLISHED", remark = "Distinction")
    )
    val csv = GradingEngine.formatBroadsheetCsv(course, grades)
    assertTrue(csv.contains("CSC 301 - Algorithms"))
    assertTrue(csv.contains("CSC/01,Ada,24.0,56.0,80.0,A,5.0,PUBLISHED,Distinction"))
  }
}
