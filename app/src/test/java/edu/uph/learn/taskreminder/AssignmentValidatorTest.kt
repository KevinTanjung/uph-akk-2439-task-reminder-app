package edu.uph.learn.taskreminder

import edu.uph.learn.taskreminder.domain.assignment.AssignmentField
import edu.uph.learn.taskreminder.domain.assignment.AssignmentValidator
import org.junit.Assert.*
import org.junit.Test

class AssignmentValidatorTest {
    @Test fun `reject empty fields past deadlines and cloud size limits`() {
        val errors = AssignmentValidator.validateCreate("", " ", 0)
        assertTrue(errors.keys.containsAll(listOf(AssignmentField.TITLE, AssignmentField.COURSE, AssignmentField.DUE_DATE)))
        val future = System.currentTimeMillis() + 60_000
        val oversized = AssignmentValidator.validateCreate("t".repeat(201), "c".repeat(121), future, "n".repeat(5001))
        assertEquals(setOf(AssignmentField.TITLE, AssignmentField.COURSE, AssignmentField.DESCRIPTION), oversized.keys)
        assertTrue(AssignmentValidator.validateCreate("Report", "Mobile", future, "Notes").isEmpty())
    }
}
