package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.FoodLog
import com.example.data.model.HabitItem
import com.example.data.model.HealthDailyLog
import com.example.data.model.PlannerTask
import com.example.data.model.ScannedDocument
import com.example.data.model.UserProfile
import com.example.data.model.WalkSession
import com.example.data.model.WorkoutLog
import com.example.data.model.WorkoutPlan
import com.example.data.model.todayDateKey
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class DayFlowRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> observeUserSubcollection(
        userId: String,
        subcollection: String,
        clazz: Class<T>,
        orderByField: String? = null,
        descending: Boolean = true
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch while observing $subcollection" }
        val path = "users/$uid/$subcollection"
        val baseRef = db.collection("users").document(uid).collection(subcollection)
        val query: Query = if (orderByField != null) {
            baseRef.orderBy(
                orderByField,
                if (descending) Query.Direction.DESCENDING else Query.Direction.ASCENDING
            )
        } else {
            baseRef
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- User Profile ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch while observing profile" }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        photoUrl: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "Friend" }.take(100)
            val safeEmail = email?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
            val safePhoto = photoUrl?.trim()?.take(500)?.takeIf { it.isNotEmpty() }

            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "photoUrl" to safePhoto,
                    "language" to "en",
                    "themeMode" to "light",
                    "dailyStepGoal" to 8000L,
                    "dailyWaterGoalMl" to 2500L,
                    "aiMemoryNotes" to emptyList<String>(),
                    "aiMemoryEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeEmail != null) updates["email"] = safeEmail
                if (safePhoto != null) updates["photoUrl"] = safePhoto
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        language: String? = null,
        themeMode: String? = null,
        dailyStepGoal: Long? = null,
        dailyWaterGoalMl: Long? = null,
        aiMemoryNotes: List<String>? = null,
        aiMemoryEnabled: Boolean? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid)
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            language?.let { updates["language"] = it }
            themeMode?.let { updates["themeMode"] = it }
            dailyStepGoal?.let { updates["dailyStepGoal"] = it.coerceIn(1000L, 100000L) }
            dailyWaterGoalMl?.let { updates["dailyWaterGoalMl"] = it.coerceIn(500L, 10000L) }
            aiMemoryNotes?.let { notes ->
                updates["aiMemoryNotes"] = notes.map { it.trim().take(200) }.filter { it.isNotEmpty() }.take(20)
            }
            aiMemoryEnabled?.let { updates["aiMemoryEnabled"] = it }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Tasks ---
    fun observeTasks(userId: String): Flow<List<PlannerTask>> =
        observeUserSubcollection(userId, "tasks", PlannerTask::class.java, "createdAt", descending = true)

    suspend fun addTask(
        title: String,
        notes: String?,
        category: String,
        dateKey: String,
        timeLabel: String?,
        aiSuggested: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("tasks").document()
        return try {
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Task title cannot be empty" }
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "notes" to notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "category" to category,
                "dateKey" to dateKey,
                "timeLabel" to timeLabel?.trim()?.take(20)?.takeIf { it.isNotEmpty() },
                "completed" to false,
                "aiSuggested" to aiSuggested,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        taskId: String,
        title: String,
        notes: String?,
        category: String,
        dateKey: String,
        timeLabel: String?,
        completed: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
        return try {
            require(taskId.isNotBlank())
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Task title cannot be empty" }
            val updates = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "category" to category,
                "dateKey" to dateKey,
                "completed" to completed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            notes?.trim()?.take(500)?.let { updates["notes"] = it }
            timeLabel?.trim()?.take(20)?.let { updates["timeLabel"] = it }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(taskId: String, completed: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
        return try {
            docRef.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Habits ---
    fun observeHabits(userId: String): Flow<List<HabitItem>> =
        observeUserSubcollection(userId, "habits", HabitItem::class.java, "createdAt", descending = false)

    suspend fun addHabit(title: String, cue: String?, frequency: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("habits").document()
        return try {
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty())
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "cue" to cue?.trim()?.take(160)?.takeIf { it.isNotEmpty() },
                "frequency" to frequency,
                "currentStreak" to 0L,
                "bestStreak" to 0L,
                "completedDates" to emptyList<String>(),
                "graceDaysUsed" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateHabitCompletion(
        habit: HabitItem,
        dateKey: String,
        completed: Boolean,
        useGraceDay: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("habits").document(habit.id)
        return try {
            val updatedDates = habit.completedDates.toMutableSet()
            if (completed) updatedDates.add(dateKey) else updatedDates.remove(dateKey)
            val sortedDates = updatedDates.sorted().takeLast(366)
            val streak = computeHabitStreak(sortedDates)
            val best = maxOf(habit.bestStreak, streak)
            val grace = if (useGraceDay) habit.graceDaysUsed + 1L else habit.graceDaysUsed

            docRef.update(
                mapOf(
                    "completedDates" to sortedDates,
                    "currentStreak" to streak,
                    "bestStreak" to best,
                    "graceDaysUsed" to grace,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteHabit(habitId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("habits").document(habitId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    private fun computeHabitStreak(sortedDateKeys: List<String>): Long {
        if (sortedDateKeys.isEmpty()) return 0L
        val set = sortedDateKeys.toSet()
        var cursor = java.time.LocalDate.now()
        // If not completed today yet, start counting backward from yesterday so streak isn't prematurely zeroed mid-day
        if (!set.contains(cursor.toString())) {
            cursor = cursor.minusDays(1)
        }
        var streak = 0L
        while (set.contains(cursor.toString())) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    // --- Workouts & Plans ---
    fun observeWorkouts(userId: String): Flow<List<WorkoutLog>> =
        observeUserSubcollection(userId, "workouts", WorkoutLog::class.java, "createdAt", descending = true)

    fun observeWorkoutPlans(userId: String): Flow<List<WorkoutPlan>> =
        observeUserSubcollection(userId, "workout_plans", WorkoutPlan::class.java, "createdAt", descending = true)

    suspend fun addWorkoutLog(
        exerciseName: String,
        difficulty: String,
        repsCompleted: Long,
        durationSeconds: Long,
        restSeconds: Long,
        notes: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("workouts").document()
        return try {
            val payload = mapOf(
                "userId" to uid,
                "exerciseName" to exerciseName.trim().take(80),
                "difficulty" to difficulty,
                "repsCompleted" to repsCompleted.coerceIn(0L, 5000L),
                "durationSeconds" to durationSeconds.coerceIn(0L, 36000L),
                "restSeconds" to restSeconds.coerceIn(0L, 600L),
                "notes" to notes?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                "dateKey" to todayDateKey(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addWorkoutPlan(
        title: String,
        dayOfWeek: String,
        exercises: List<String>,
        difficulty: String,
        restSeconds: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("workout_plans").document()
        return try {
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(100),
                "dayOfWeek" to dayOfWeek.trim().take(20),
                "exercises" to exercises.take(15),
                "difficulty" to difficulty,
                "restSeconds" to restSeconds.coerceIn(15L, 300L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkoutPlan(planId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("workout_plans").document(planId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Health Daily Logs (Water, Sleep, Sensor vs Manual Steps, Notes) ---
    fun observeHealthLogs(userId: String): Flow<List<HealthDailyLog>> =
        observeUserSubcollection(userId, "health_logs", HealthDailyLog::class.java, "dateKey", descending = true)

    suspend fun upsertHealthLog(
        dateKey: String = todayDateKey(),
        waterDeltaMl: Long = 0L,
        sleepHours: Double? = null,
        sensorSteps: Long? = null,
        manualStepsDelta: Long = 0L,
        wellnessNote: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("health_logs").document(dateKey)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "dateKey" to dateKey,
                    "waterMl" to waterDeltaMl.coerceIn(0L, 20000L),
                    "sleepHours" to (sleepHours ?: 0.0).coerceIn(0.0, 24.0),
                    "sleepSource" to "MANUAL",
                    "sensorSteps" to (sensorSteps ?: 0L).coerceIn(0L, 200000L),
                    "manualSteps" to manualStepsDelta.coerceIn(0L, 200000L),
                    "wellnessNote" to wellnessNote?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val curWater = snap.getLong("waterMl") ?: 0L
                val curSleep = snap.getDouble("sleepHours") ?: 0.0
                val curSensor = snap.getLong("sensorSteps") ?: 0L
                val curManual = snap.getLong("manualSteps") ?: 0L

                val updates = mutableMapOf<String, Any>(
                    "waterMl" to (curWater + waterDeltaMl).coerceIn(0L, 20000L),
                    "sleepHours" to (sleepHours ?: curSleep).coerceIn(0.0, 24.0),
                    "sleepSource" to "MANUAL",
                    "sensorSteps" to maxOf(curSensor, sensorSteps ?: 0L).coerceIn(0L, 200000L),
                    "manualSteps" to (curManual + manualStepsDelta).coerceIn(0L, 200000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                wellnessNote?.trim()?.take(500)?.let { updates["wellnessNote"] = it }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Food Logs ---
    fun observeFoodLogs(userId: String): Flow<List<FoodLog>> =
        observeUserSubcollection(userId, "food_logs", FoodLog::class.java, "createdAt", descending = true)

    suspend fun addFoodLog(food: FoodLog): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("food_logs").document()
        return try {
            val payload = mapOf(
                "userId" to uid,
                "foodName" to food.foodName.trim().ifBlank { "Meal" }.take(120),
                "confirmedByUser" to food.confirmedByUser,
                "portionSize" to food.portionSize.trim().ifBlank { "1 serving" }.take(60),
                "ingredients" to food.ingredients.take(25),
                "estimatedCalories" to food.estimatedCalories.coerceIn(0L, 10000L),
                "estimatedProteinG" to food.estimatedProteinG.coerceIn(0L, 1000L),
                "estimatedCarbsG" to food.estimatedCarbsG.coerceIn(0L, 1000L),
                "estimatedFatsG" to food.estimatedFatsG.coerceIn(0L, 1000L),
                "notableNutrients" to food.notableNutrients.take(15),
                "benefits" to food.benefits.trim().take(500),
                "mealSuggestion" to food.mealSuggestion.trim().take(500),
                "dateKey" to food.dateKey.ifBlank { todayDateKey() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteFoodLog(foodId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("food_logs").document(foodId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- GPS Walk Sessions ---
    fun observeWalkSessions(userId: String): Flow<List<WalkSession>> =
        observeUserSubcollection(userId, "walk_sessions", WalkSession::class.java, "createdAt", descending = true)

    suspend fun addWalkSession(
        mode: String,
        distanceKm: Double,
        durationSeconds: Long,
        avgSpeedKmh: Double,
        maxSpeedKmh: Double,
        routePoints: List<String>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("walk_sessions").document()
        return try {
            val payload = mapOf(
                "userId" to uid,
                "mode" to if (mode == "RUN") "RUN" else "WALK",
                "distanceKm" to distanceKm.coerceIn(0.0, 500.0),
                "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                "avgSpeedKmh" to avgSpeedKmh.coerceIn(0.0, 60.0),
                "maxSpeedKmh" to maxSpeedKmh.coerceIn(0.0, 80.0),
                "routePoints" to routePoints.take(500),
                "dateKey" to todayDateKey(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Smart Camera & Scanned Docs ---
    fun observeScannedDocs(userId: String): Flow<List<ScannedDocument>> =
        observeUserSubcollection(userId, "scanned_docs", ScannedDocument::class.java, "createdAt", descending = true)

    suspend fun addScannedDocument(
        title: String,
        category: String,
        extractedText: String,
        aiSummary: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("scanned_docs").document()
        return try {
            val safeCategory = if (category in listOf("STUDY", "HEALTH", "RECEIPT", "PERSONAL", "RECOGNITION")) {
                category
            } else "PERSONAL"
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "Scanned Note" }.take(120),
                "category" to safeCategory,
                "extractedText" to extractedText.trim().take(5000),
                "aiSummary" to aiSummary.trim().take(1500),
                "dateKey" to todayDateKey(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteScannedDocument(docId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val docRef = db.collection("users").document(uid).collection("scanned_docs").document(docId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Data Export & Full Account Deletion ---
    suspend fun exportAllUserDataJson(): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        return try {
            val userDoc = db.collection("users").document(uid).get().await()
            val subcollections = listOf(
                "tasks", "habits", "workouts", "workout_plans",
                "health_logs", "food_logs", "walk_sessions", "scanned_docs"
            )
            val root = JSONObject().apply {
                put("exportedAt", todayDateKey())
                put("userId", uid)
                put("profile", JSONObject(userDoc.data ?: emptyMap<String, Any>()))
            }
            for (sub in subcollections) {
                val docs = db.collection("users").document(uid).collection(sub).get().await()
                val arr = JSONArray()
                docs.documents.forEach { d ->
                    arr.put(JSONObject(d.data ?: emptyMap<String, Any>()).apply { put("id", d.id) })
                }
                root.put(sub, arr)
            }
            Result.success(root.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        return try {
            val subcollections = listOf(
                "tasks", "habits", "workouts", "workout_plans",
                "health_logs", "food_logs", "walk_sessions", "scanned_docs"
            )
            for (sub in subcollections) {
                val snap = db.collection("users").document(uid).collection(sub).get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
            }
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}
