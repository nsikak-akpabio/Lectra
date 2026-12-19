package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.LectraRepository
import com.example.data.model.Course
import com.example.data.model.GradePublication
import com.example.data.model.GradingEngine
import com.example.data.model.LectureSession
import com.example.data.model.LectureType
import com.example.data.model.LecturerProfile
import com.example.data.model.SessionStatus
import com.example.data.model.StudentGrade
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.concurrent.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

data class FeedbackMessage(
  val text: String,
  val isError: Boolean = false
)

class LectraViewModel(
  private val repository: LectraRepository,
  val currentUserId: String,
  private val userDisplayName: String,
  private val userEmail: String?
) : ViewModel() {

  val profileState: StateFlow<UiState<LecturerProfile?>> =
    repository.observeProfile(currentUserId).toUiState("profile")

  val coursesState: StateFlow<UiState<List<Course>>> =
    repository.observeCourses(currentUserId).toUiState("courses")

  val lecturesState: StateFlow<UiState<List<LectureSession>>> =
    repository.observeLectures(currentUserId).toUiState("lectures")

  val gradesState: StateFlow<UiState<List<StudentGrade>>> =
    repository.observeGrades(currentUserId).toUiState("grades")

  val publicationsState: StateFlow<UiState<List<GradePublication>>> =
    repository.observePublications(currentUserId).toUiState("publications")

  private val _selectedCourseId = MutableStateFlow<String?>(null)
  val selectedCourseId: StateFlow<String?> = _selectedCourseId.asStateFlow()

  private val _selectedDayFilter = MutableStateFlow<Long?>(null)
  val selectedDayFilter: StateFlow<Long?> = _selectedDayFilter.asStateFlow()

  private val _gradeSearchQuery = MutableStateFlow("")
  val gradeSearchQuery: StateFlow<String> = _gradeSearchQuery.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _feedback = MutableStateFlow<FeedbackMessage?>(null)
  val feedback: StateFlow<FeedbackMessage?> = _feedback.asStateFlow()

  init {
    viewModelScope.launch {
      repository.ensureProfile(userDisplayName, userEmail)
    }
  }

  fun selectCourse(courseId: String?) {
    _selectedCourseId.value = courseId
  }

  fun setDayFilter(dayOfWeek: Long?) {
    _selectedDayFilter.value = dayOfWeek
  }

  fun setGradeSearchQuery(query: String) {
    _gradeSearchQuery.value = query
  }

  fun clearFeedback() {
    _feedback.value = null
  }

  fun saveProfile(
    displayName: String,
    title: String,
    department: String,
    institution: String,
    onSuccess: () -> Unit = {}
  ) {
    runAction("Profile updated") {
      repository.saveProfile(displayName, title, department, institution, userEmail)
        .also { if (it.isSuccess) onSuccess() }
    }
  }

  fun saveCourse(
    courseId: String?,
    courseCode: String,
    courseTitle: String,
    semester: String,
    department: String,
    creditUnits: Long,
    caWeight: Long,
    examWeight: Long,
    onSuccess: () -> Unit = {}
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.saveCourse(
        courseId, courseCode, courseTitle, semester, department, creditUnits, caWeight, examWeight
      )
      _isBusy.value = false
      res.onSuccess { savedId ->
        _selectedCourseId.value = savedId
        _feedback.value = FeedbackMessage(
          if (courseId == null) "Course created" else "Course updated"
        )
        onSuccess()
      }.onFailure { err ->
        _feedback.value = FeedbackMessage(err.localizedMessage ?: "Failed to save course", isError = true)
      }
    }
  }

  fun deleteCourse(courseId: String, onSuccess: () -> Unit = {}) {
    runAction("Course deleted") {
      repository.deleteCourse(courseId).also {
        if (it.isSuccess && _selectedCourseId.value == courseId) {
          _selectedCourseId.value = null
        }
        if (it.isSuccess) onSuccess()
      }
    }
  }

  fun saveLecture(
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
    onSuccess: () -> Unit = {}
  ) {
    runAction(if (lectureId == null) "Lecture scheduled" else "Lecture updated") {
      repository.saveLecture(
        lectureId, course, topic, venue, dayOfWeek, startTimeMinutes, durationMinutes,
        lectureType, sessionStatus, notes
      ).also { if (it.isSuccess) onSuccess() }
    }
  }

  fun updateLectureStatus(lectureId: String, status: SessionStatus) {
    runAction("Session marked ${status.label.lowercase()}") {
      repository.updateLectureStatus(lectureId, status)
    }
  }

  fun deleteLecture(lectureId: String) {
    runAction("Lecture removed") {
      repository.deleteLecture(lectureId)
    }
  }

  fun saveGrade(
    gradeId: String?,
    course: Course,
    matricNumber: String,
    studentName: String,
    caScore: Double,
    examScore: Double,
    feedbackNote: String?,
    onSuccess: () -> Unit = {}
  ) {
    runAction(if (gradeId == null) "Student grade added" else "Student grade updated") {
      repository.saveGrade(
        gradeId, course, matricNumber, studentName, caScore, examScore, feedbackNote
      ).also { if (it.isSuccess) onSuccess() }
    }
  }

  fun bulkImportGrades(
    course: Course,
    rows: List<GradingEngine.ParsedCsvGradeRow>,
    onSuccess: () -> Unit = {}
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.bulkImportGrades(course, rows)
      _isBusy.value = false
      res.onSuccess { count ->
        _feedback.value = FeedbackMessage("Imported $count student grades")
        onSuccess()
      }.onFailure { err ->
        _feedback.value = FeedbackMessage(err.localizedMessage ?: "Import failed", isError = true)
      }
    }
  }

  fun deleteGrade(gradeId: String) {
    runAction("Grade record deleted") {
      repository.deleteGrade(gradeId)
    }
  }

  fun compileCourseGrades(course: Course, courseGrades: List<StudentGrade>) {
    runAction("Results compiled for ${course.courseCode}") {
      repository.compileCourseGrades(course, courseGrades)
    }
  }

  fun publishCourseGrades(
    course: Course,
    courseGrades: List<StudentGrade>,
    lecturerName: String,
    onPublished: (String) -> Unit = {}
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.publishCourseGrades(course, courseGrades, lecturerName)
      _isBusy.value = false
      res.onSuccess { pubRef ->
        _feedback.value = FeedbackMessage("Published ${course.courseCode} ($pubRef)")
        onPublished(pubRef)
      }.onFailure { err ->
        _feedback.value = FeedbackMessage(err.localizedMessage ?: "Publishing failed", isError = true)
      }
    }
  }

  private fun runAction(successMessage: String, block: suspend () -> Result<Unit>) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = block()
      _isBusy.value = false
      res.onSuccess {
        _feedback.value = FeedbackMessage(successMessage)
      }.onFailure { err ->
        _feedback.value = FeedbackMessage(err.localizedMessage ?: "Operation failed", isError = true)
      }
    }
  }

  private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $label", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
      )

  companion object {
    private const val TAG = "LectraVM"
    private const val STOP_TIMEOUT_MILLIS = 5000L

    fun findScheduleConflicts(lectures: List<LectureSession>): Set<String> {
      val conflicts = mutableSetOf<String>()
      val active = lectures.filter { it.statusEnum != SessionStatus.CANCELLED }
      val byDay = active.groupBy { it.dayOfWeek }
      for ((_, dayLectures) in byDay) {
        val sorted = dayLectures.sortedBy { it.startTimeMinutes }
        for (i in sorted.indices) {
          for (j in i + 1 until sorted.size) {
            val a = sorted[i]
            val b = sorted[j]
            if (b.startTimeMinutes < a.endTimeMinutes) {
              conflicts.add(a.id)
              conflicts.add(b.id)
            }
          }
        }
      }
      return conflicts
    }
  }
}
