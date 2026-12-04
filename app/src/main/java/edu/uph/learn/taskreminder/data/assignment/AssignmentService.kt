package edu.uph.learn.taskreminder.data.assignment

import javax.inject.Inject
import com.google.firebase.auth.FirebaseAuth
import edu.uph.learn.taskreminder.domain.assignment.AssignmentField
import edu.uph.learn.taskreminder.domain.assignment.AssignmentValidator
import edu.uph.learn.taskreminder.domain.assignment.ReminderPolicy
import java.util.UUID
import kotlinx.coroutines.flow.Flow

class AssignmentService @Inject constructor(
    private val repository: AssignmentRepository,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    suspend fun createAssignment(
        title: String,
        course: String,
        description: String,
        dueDate: Long,
        reminderMinutes: Long? = null
    ) {
        val userId = auth.currentUser?.uid
            ?: throw IllegalStateException("You must be signed in.")

        require(AssignmentValidator.validateCreate(title, course, dueDate, description).isEmpty()) { "Enter a title, course and future deadline." }
        val reminderTime = ReminderPolicy.time(dueDate, reminderMinutes)
        val now = System.currentTimeMillis()

        val assignment = Assignment(
            id = UUID.randomUUID().toString(),
            userId = userId,
            title = title.trim(),
            course = course.trim(),
            description = description.trim(),
            dueDate = dueDate,
            updatedAt = now,
            reminderTime = reminderTime,
            reminderEnabled = reminderTime != null
        )

        repository.insert(assignment)
    }

    private fun userId() = auth.currentUser?.uid ?: error("You must be signed in.")

    suspend fun update(id: String, title: String, course: String, description: String, dueDate: Long, reminderMinutes: Long?) {
        require(AssignmentValidator.validateCreate(title, course, dueDate, description)
            .minus(AssignmentField.DUE_DATE).isEmpty()) { "Enter a title (up to 200 characters), course (up to 120), and notes (up to 5000)." }
        repository.change(userId(), id) { old ->
            require(dueDate == old.dueDate || dueDate > System.currentTimeMillis()) { "Choose a future deadline." }
            val time = if (old.reminderEnabled && old.dueDate == dueDate && old.reminderTime != null &&
                (dueDate - old.reminderTime) / 60_000 == reminderMinutes) old.reminderTime
            else ReminderPolicy.time(dueDate, reminderMinutes)
            old.copy(title = title.trim(), course = course.trim(), description = description.trim(),
                dueDate = dueDate, reminderTime = time, reminderEnabled = time != null)
        }
    }

    suspend fun complete(id: String, completed: Boolean) = repository.change(userId(), id) { it.copy(isCompleted = completed) }
    suspend fun delete(id: String) = repository.change(userId(), id) { it.copy(isDeleted = true) }

    fun observeAssignmentsForCurrentUser(): Flow<List<Assignment>> {
        val userId = auth.currentUser?.uid
            ?: throw IllegalStateException("You must be signed in.")

        return repository.observeAssignmentByUser(userId)
    }
}
