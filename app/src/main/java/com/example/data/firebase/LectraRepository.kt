package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.Course
import com.example.data.model.CourseStatus
import com.example.data.model.GradePublication
import com.example.data.model.GradeStatus
import com.example.data.model.GradingEngine
import com.example.data.model.LectureSession
import com.example.data.model.LectureType
import com.example.data.model.LecturerProfile
import com.example.data.model.SessionStatus
import com.example.data.model.StudentGrade
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.util.concurrent.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LectraRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    val uid = auth.currentUser?.uid
    if (uid.isNullOrBlank()) {
      throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }
    return uid
  }

  private fun userDoc(uid: String) = db.collection("users").document(uid)

  fun observeProfile(userId: String): Flow<LecturerProfile?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
    val path = "users/$uid"
    emitAll(
      userDoc(uid).snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(LecturerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error ->
          logFlowError(error, OperationType.GET, path, uid)
          throw error
        }
    )
  }

  fun observeCourses(userId: String): Flow<List<Course>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
    val path = "users/$uid/courses"
    emitAll(
      userDoc(uid).collection("courses").snapshots()
        .map { snapshot ->
          snapshot.toObjects(Course::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.courseCode }
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observeLectures(userId: String): Flow<List<LectureSession>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
    val path = "users/$uid/lectures"
    emitAll(
      userDoc(uid).collection("lectures").snapshots()
        .map { snapshot ->
          snapshot.toObjects(LectureSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedWith(compareBy<LectureSession> { it.dayOfWeek }.thenBy { it.startTimeMinutes })
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observeGrades(userId: String): Flow<List<StudentGrade>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
    val path = "users/$uid/grades"
    emitAll(
      userDoc(uid).collection("grades").snapshots()
        .map { snapshot ->
          snapshot.toObjects(StudentGrade::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.matricNumber }
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observePublications(userId: String): Flow<List<GradePublication>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
    val path = "users/$uid/publications"
    emitAll(
      userDoc(uid).collection("publications").snapshots()
        .map { snapshot ->
          snapshot.toObjects(GradePublication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.publishedAt?.seconds ?: 0L }
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  suspend fun ensureProfile(
    displayName: String,
    email: String?
  ): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val docRef = userDoc(uid)
      path = docRef.path
      val snapshot = docRef.get().await()
      if (!snapshot.exists()) {
        val safeName = displayName.trim().ifBlank { "University Lecturer" }.take(80)
        val payload = mapOf(
          "userId" to uid,
          "displayName" to safeName,
          "title" to "Dr.",
          "department" to "General Studies",
          "institution" to "University Campus",
          "email" to email?.trim()?.take(160)?.takeIf { it.isNotEmpty() },
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        docRef.set(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun saveProfile(
    displayName: String,
    title: String,
    department: String,
    institution: String,
    email: String?
  ): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val cleanName = displayName.trim()
      val cleanTitle = title.trim()
      val cleanDept = department.trim()
      val cleanInst = institution.trim()
      require(cleanName.length in 1..80) { "Display name must be 1–80 characters." }
      require(cleanTitle.length in 1..30) { "Title must be 1–30 characters." }
      require(cleanDept.length in 1..100) { "Department must be 1–100 characters." }
      require(cleanInst.length in 1..120) { "Institution must be 1–120 characters." }

      val docRef = userDoc(uid)
      path = docRef.path
      val existing = docRef.get().await()
      if (existing.exists()) {
        val updates = mapOf(
          "displayName" to cleanName,
          "title" to cleanTitle,
          "department" to cleanDept,
          "institution" to cleanInst,
          "email" to email?.trim()?.take(160)?.takeIf { it.isNotEmpty() },
          "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        docRef.update(updates).await()
      } else {
        val payload = mapOf(
          "userId" to uid,
          "displayName" to cleanName,
          "title" to cleanTitle,
          "department" to cleanDept,
          "institution" to cleanInst,
          "email" to email?.trim()?.take(160)?.takeIf { it.isNotEmpty() },
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        docRef.set(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun saveCourse(
    courseId: String?,
    courseCode: String,
    courseTitle: String,
    semester: String,
    department: String,
    creditUnits: Long,
    caWeight: Long,
    examWeight: Long
  ): Result<String> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/courses"
    return try {
      val uid = requireUserId()
      val code = courseCode.trim().uppercase()
      val title = courseTitle.trim()
      val sem = semester.trim()
      val dept = department.trim()
      require(code.length in 2..20) { "Course code must be 2–20 characters." }
      require(title.length in 2..120) { "Course title must be 2–120 characters." }
      require(sem.length in 2..60) { "Semester must be 2–60 characters." }
      require(dept.length in 2..100) { "Department must be 2–100 characters." }
      require(creditUnits in 1L..12L) { "Credit units must be between 1 and 12." }
      require(caWeight in 0L..100L && examWeight in 0L..100L && caWeight + examWeight == 100L) {
        "CA and Exam weights must sum to 100%."
      }

      val coursesCol = userDoc(uid).collection("courses")
      if (courseId.isNullOrBlank()) {
        val docRef = coursesCol.document()
        path = docRef.path
        val payload = mapOf(
          "userId" to uid,
          "courseCode" to code,
          "courseTitle" to title,
          "semester" to sem,
          "department" to dept,
          "creditUnits" to creditUnits,
          "caWeight" to caWeight,
          "examWeight" to examWeight,
          "status" to CourseStatus.DRAFT.name,
          "studentCount" to 0L,
          "publishedCount" to 0L,
          "averageScore" to 0.0,
          "passRate" to 0.0,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        Result.success(docRef.id)
      } else {
        val docRef = coursesCol.document(courseId)
        path = docRef.path
        docRef.update(
          mapOf(
            "courseCode" to code,
            "courseTitle" to title,
            "semester" to sem,
            "department" to dept,
            "creditUnits" to creditUnits,
            "caWeight" to caWeight,
            "examWeight" to examWeight,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
        Result.success(courseId)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteCourse(courseId: String): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/courses/$courseId"
    return try {
      val uid = requireUserId()
      require(courseId.isNotBlank()) { "Course ID is required." }
      path = "users/$uid/courses/$courseId"
      val lectures = userDoc(uid).collection("lectures").whereEqualTo("courseId", courseId).get().await()
      val grades = userDoc(uid).collection("grades").whereEqualTo("courseId", courseId).get().await()
      val refsToDelete = buildList {
        addAll(lectures.documents.map { it.reference })
        addAll(grades.documents.map { it.reference })
        add(userDoc(uid).collection("courses").document(courseId))
      }
      refsToDelete.chunked(450).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { batch.delete(it) }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun saveLecture(
    lectureId: String?,
    course: Course,
    topic: String,
    venue: String,
    dayOfWeek: Long,
    startTimeMinutes: Long,
    durationMinutes: Long,
    lectureType: LectureType,
    sessionStatus: SessionStatus,
    notes: String?
  ): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lectures"
    return try {
      val uid = requireUserId()
      val cleanTopic = topic.trim()
      val cleanVenue = venue.trim()
      val cleanNotes = notes?.trim()?.take(500)
      require(course.id.isNotBlank()) { "Please select a valid course." }
      require(cleanTopic.length in 1..140) { "Lecture topic must be 1–140 characters." }
      require(cleanVenue.length in 1..80) { "Venue must be 1–80 characters." }
      require(dayOfWeek in 1L..7L) { "Day of week must be Monday–Sunday." }
      require(startTimeMinutes in 0L..1425L) { "Invalid lecture start time." }
      require(durationMinutes in 15L..360L) { "Duration must be 15–360 minutes." }

      val col = userDoc(uid).collection("lectures")
      if (lectureId.isNullOrBlank()) {
        val docRef = col.document()
        path = docRef.path
        val payload = mapOf(
          "userId" to uid,
          "courseId" to course.id,
          "courseCode" to course.courseCode,
          "courseTitle" to course.courseTitle,
          "topic" to cleanTopic,
          "venue" to cleanVenue,
          "dayOfWeek" to dayOfWeek,
          "startTimeMinutes" to startTimeMinutes,
          "durationMinutes" to durationMinutes,
          "lectureType" to lectureType.name,
          "sessionStatus" to sessionStatus.name,
          "notes" to cleanNotes?.takeIf { it.isNotEmpty() },
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        docRef.set(payload).await()
      } else {
        val docRef = col.document(lectureId)
        path = docRef.path
        val updates = mapOf(
          "courseCode" to course.courseCode,
          "courseTitle" to course.courseTitle,
          "topic" to cleanTopic,
          "venue" to cleanVenue,
          "dayOfWeek" to dayOfWeek,
          "startTimeMinutes" to startTimeMinutes,
          "durationMinutes" to durationMinutes,
          "lectureType" to lectureType.name,
          "sessionStatus" to sessionStatus.name,
          "notes" to (cleanNotes ?: ""),
          "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.update(updates).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun updateLectureStatus(lectureId: String, status: SessionStatus): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lectures/$lectureId"
    return try {
      val uid = requireUserId()
      require(lectureId.isNotBlank()) { "Lecture ID must not be blank." }
      val docRef = userDoc(uid).collection("lectures").document(lectureId)
      path = docRef.path
      docRef.update(
        mapOf(
          "sessionStatus" to status.name,
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteLecture(lectureId: String): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lectures/$lectureId"
    return try {
      val uid = requireUserId()
      require(lectureId.isNotBlank()) { "Lecture ID must not be blank." }
      val docRef = userDoc(uid).collection("lectures").document(lectureId)
      path = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun saveGrade(
    gradeId: String?,
    course: Course,
    matricNumber: String,
    studentName: String,
    caScore: Double,
    examScore: Double,
    feedback: String?
  ): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/grades"
    return try {
      val uid = requireUserId()
      val cleanMatric = matricNumber.trim().uppercase()
      val cleanName = studentName.trim()
      val cleanFeedback = feedback?.trim()?.take(300)
      require(course.id.isNotBlank()) { "Course is required." }
      require(cleanMatric.length in 2..30) { "Matric number must be 2–30 characters." }
      require(cleanName.length in 2..100) { "Student name must be 2–100 characters." }
      require(caScore in 0.0..course.caWeight.toDouble()) {
        "CA score must be between 0 and ${course.caWeight}."
      }
      require(examScore in 0.0..course.examWeight.toDouble()) {
        "Exam score must be between 0 and ${course.examWeight}."
      }

      val computed = GradingEngine.compute(caScore, examScore, course.caWeight, course.examWeight)
      val col = userDoc(uid).collection("grades")
      if (gradeId.isNullOrBlank()) {
        val docRef = col.document()
        path = docRef.path
        val payload = mapOf(
          "userId" to uid,
          "courseId" to course.id,
          "matricNumber" to cleanMatric,
          "studentName" to cleanName,
          "caScore" to caScore,
          "examScore" to examScore,
          "totalScore" to computed.totalScore,
          "letterGrade" to computed.letterGrade,
          "gradePoint" to computed.gradePoint,
          "gradeStatus" to GradeStatus.DRAFT.name,
          "remark" to computed.remark,
          "feedback" to cleanFeedback?.takeIf { it.isNotEmpty() },
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        docRef.set(payload).await()
      } else {
        val docRef = col.document(gradeId)
        path = docRef.path
        val updates = mapOf(
          "matricNumber" to cleanMatric,
          "studentName" to cleanName,
          "caScore" to caScore,
          "examScore" to examScore,
          "totalScore" to computed.totalScore,
          "letterGrade" to computed.letterGrade,
          "gradePoint" to computed.gradePoint,
          "gradeStatus" to GradeStatus.DRAFT.name,
          "remark" to computed.remark,
          "feedback" to (cleanFeedback ?: ""),
          "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.update(updates).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun bulkImportGrades(
    course: Course,
    rows: List<GradingEngine.ParsedCsvGradeRow>
  ): Result<Int> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/grades"
    return try {
      val uid = requireUserId()
      require(course.id.isNotBlank()) { "Course is required." }
      require(rows.isNotEmpty()) { "No valid grade rows found to import." }
      val col = userDoc(uid).collection("grades")
      path = col.path
      rows.chunked(450).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { row ->
          val computed = GradingEngine.compute(row.caScore, row.examScore, course.caWeight, course.examWeight)
          val docRef = col.document()
          val payload = mapOf(
            "userId" to uid,
            "courseId" to course.id,
            "matricNumber" to row.matricNumber.uppercase(),
            "studentName" to row.studentName,
            "caScore" to row.caScore,
            "examScore" to row.examScore,
            "totalScore" to computed.totalScore,
            "letterGrade" to computed.letterGrade,
            "gradePoint" to computed.gradePoint,
            "gradeStatus" to GradeStatus.DRAFT.name,
            "remark" to computed.remark,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
          batch.set(docRef, payload)
        }
        batch.commit().await()
      }
      Result.success(rows.size)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteGrade(gradeId: String): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/grades/$gradeId"
    return try {
      val uid = requireUserId()
      require(gradeId.isNotBlank()) { "Grade ID must not be blank." }
      val docRef = userDoc(uid).collection("grades").document(gradeId)
      path = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun compileCourseGrades(course: Course, grades: List<StudentGrade>): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/courses/${course.id}"
    return try {
      val uid = requireUserId()
      require(course.id.isNotBlank()) { "Course is required." }
      require(grades.isNotEmpty()) { "Add at least one student grade before compiling." }

      val recomputedGrades = grades.map { g ->
        val res = GradingEngine.compute(g.caScore, g.examScore, course.caWeight, course.examWeight)
        g.copy(
          totalScore = res.totalScore,
          letterGrade = res.letterGrade,
          gradePoint = res.gradePoint,
          remark = res.remark,
          gradeStatus = GradeStatus.COMPILED.name
        )
      }
      val stats = GradingEngine.computeStats(recomputedGrades)

      val gradeChunks = recomputedGrades.chunked(400)
      gradeChunks.forEachIndexed { index, chunk ->
        val batch = db.batch()
        chunk.forEach { g ->
          val gRef = userDoc(uid).collection("grades").document(g.id)
          batch.update(
            gRef,
            mapOf(
              "totalScore" to g.totalScore,
              "letterGrade" to g.letterGrade,
              "gradePoint" to g.gradePoint,
              "gradeStatus" to GradeStatus.COMPILED.name,
              "remark" to g.remark,
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        }
        if (index == gradeChunks.lastIndex) {
          val courseRef = userDoc(uid).collection("courses").document(course.id)
          path = courseRef.path
          batch.update(
            courseRef,
            mapOf(
              "status" to CourseStatus.COMPILED.name,
              "studentCount" to stats.studentCount.toLong(),
              "publishedCount" to 0L,
              "averageScore" to stats.averageScore,
              "passRate" to stats.passRate,
              "compiledAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun publishCourseGrades(
    course: Course,
    grades: List<StudentGrade>,
    lecturerName: String
  ): Result<String> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/publications"
    return try {
      val uid = requireUserId()
      require(course.id.isNotBlank()) { "Course is required." }
      require(grades.isNotEmpty()) { "Cannot publish an empty grade sheet." }

      val recomputedGrades = grades.map { g ->
        val res = GradingEngine.compute(g.caScore, g.examScore, course.caWeight, course.examWeight)
        g.copy(
          totalScore = res.totalScore,
          letterGrade = res.letterGrade,
          gradePoint = res.gradePoint,
          remark = res.remark,
          gradeStatus = GradeStatus.PUBLISHED.name
        )
      }
      val stats = GradingEngine.computeStats(recomputedGrades)
      val cleanCode = course.courseCode.replace(" ", "").uppercase().take(10)
      val pubRefCode = "PUB-$cleanCode-${(1000..9999).random()}"
      val safeLecturer = lecturerName.trim().ifBlank { "Course Lecturer" }.take(100)

      val gradeChunks = recomputedGrades.chunked(400)
      gradeChunks.forEachIndexed { index, chunk ->
        val batch = db.batch()
        chunk.forEach { g ->
          val gRef = userDoc(uid).collection("grades").document(g.id)
          batch.update(
            gRef,
            mapOf(
              "totalScore" to g.totalScore,
              "letterGrade" to g.letterGrade,
              "gradePoint" to g.gradePoint,
              "gradeStatus" to GradeStatus.PUBLISHED.name,
              "remark" to g.remark,
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        }
        if (index == gradeChunks.lastIndex) {
          val courseRef = userDoc(uid).collection("courses").document(course.id)
          val courseUpdates = mutableMapOf<String, Any>(
            "status" to CourseStatus.PUBLISHED.name,
            "studentCount" to stats.studentCount.toLong(),
            "publishedCount" to stats.studentCount.toLong(),
            "averageScore" to stats.averageScore,
            "passRate" to stats.passRate,
            "publishedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
          if (course.compiledAt == null) {
            courseUpdates["compiledAt"] = FieldValue.serverTimestamp()
          }
          batch.update(courseRef, courseUpdates)

          val pubDoc = userDoc(uid).collection("publications").document()
          path = pubDoc.path
          batch.set(
            pubDoc,
            mapOf(
              "userId" to uid,
              "courseId" to course.id,
              "courseCode" to course.courseCode,
              "courseTitle" to course.courseTitle,
              "semester" to course.semester,
              "publicationRef" to pubRefCode,
              "studentCount" to stats.studentCount.toLong(),
              "averageScore" to stats.averageScore,
              "passRate" to stats.passRate,
              "lecturerName" to safeLecturer,
              "publishedAt" to FieldValue.serverTimestamp()
            )
          )
        }
        batch.commit().await()
      }
      Result.success(pubRefCode)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  private fun logFlowError(
    error: Throwable,
    operationType: OperationType,
    path: String,
    uid: String
  ) {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
      handleFirestoreError(exceptionToLog, operationType, path)
    }
  }
}
