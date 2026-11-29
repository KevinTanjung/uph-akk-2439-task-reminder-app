package edu.uph.learn.taskreminder.data.assignment

object AssignmentDocument {
    fun encode(task: Assignment): Map<String, Any?> = mapOf(
        "user_id" to task.userId, "title" to task.title, "course" to task.course,
        "description" to task.description, "due_date" to task.dueDate,
        "is_completed" to task.isCompleted, "reminder_time" to task.reminderTime,
        "reminder_enabled" to task.reminderEnabled, "updated_at" to task.updatedAt,
        "is_deleted" to task.isDeleted
    )

    fun decode(id: String, userId: String, data: Map<String, Any?>): Assignment {
        require(data["user_id"] == userId) { "Invalid assignment owner." }
        val title = data["title"] as? String ?: error("Missing title.")
        val course = data["course"] as? String ?: error("Missing course.")
        val description = data["description"] as? String ?: error("Invalid description.")
        val dueDate = data["due_date"] as? Long ?: error("Invalid due date.")
        val updatedAt = data["updated_at"] as? Long ?: error("Invalid update time.")
        val enabled = data["reminder_enabled"] as? Boolean ?: error("Invalid reminder setting.")
        val reminderTime = data["reminder_time"] as? Long
        require(title.isNotBlank() && title.length <= 200 && course.isNotBlank() && course.length <= 120 &&
            description.length <= 5000 && dueDate in 1..253402300799999L && updatedAt in 1..253402300799999L)
        require(data["reminder_time"] == null || data["reminder_time"] is Long)
        require(reminderTime == null || (reminderTime > 0 && reminderTime < dueDate))
        require(!enabled || (reminderTime != null && reminderTime > 0 && reminderTime < dueDate))
        return Assignment(id, userId, title, course,
            description, dueDate,
            data["is_completed"] as? Boolean ?: error("Invalid completion status."),
            reminderTime, enabled, updatedAt, "SYNCED",
            data["is_deleted"] as? Boolean ?: error("Invalid deletion status."))
    }
}
