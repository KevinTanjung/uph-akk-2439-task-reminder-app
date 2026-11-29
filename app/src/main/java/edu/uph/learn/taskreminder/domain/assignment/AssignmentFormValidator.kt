package edu.uph.learn.taskreminder.domain.assignment

object AssignmentValidator {

    fun validateCreate(
        title: String,
        course: String,
        dueDate: Long,
        description: String = ""
    ): Map<AssignmentField, String> {
        val errors = mutableMapOf<AssignmentField, String>()

        if (title.isBlank()) {
            errors[AssignmentField.TITLE] = "Assignment name is required."
        }

        if (course.isBlank()) {
            errors[AssignmentField.COURSE] = "Course or subject is required."
        }

        if (title.trim().length > 200) errors[AssignmentField.TITLE] = "Use 200 characters or fewer."
        if (course.trim().length > 120) errors[AssignmentField.COURSE] = "Use 120 characters or fewer."
        if (description.trim().length > 5000) errors[AssignmentField.DESCRIPTION] = "Use 5000 characters or fewer."

        if (dueDate <= System.currentTimeMillis() || dueDate > 253402300799999L) {
            errors[AssignmentField.DUE_DATE] = "Due date and time must be in the future."
        }

        return errors
    }
}
