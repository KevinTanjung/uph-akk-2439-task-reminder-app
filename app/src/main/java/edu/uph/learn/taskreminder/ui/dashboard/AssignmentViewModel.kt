package edu.uph.learn.taskreminder.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.uph.learn.taskreminder.data.assignment.AssignmentService
import edu.uph.learn.taskreminder.data.assignment.ReminderPreferences
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class AssignmentViewModel @Inject constructor(
    private val service: AssignmentService,
    preferences: ReminderPreferences
) : ViewModel() {

    val reminderDefaults = preferences.read()

    private val _isCreating = MutableStateFlow(false)
    val isCreating = _isCreating.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage = _errorMessage.asStateFlow()

    fun createAssignment(
        title: String,
        course: String,
        description: String,
        dueDate: Long,
        reminderMinutes: Long? = null,
        assignmentId: String? = null,
        onSaved: () -> Unit
    ) {
        if (_isCreating.value) return

        _isCreating.value = true
        _errorMessage.value = null

        viewModelScope.launch {
            try {
                if (assignmentId != null) service.update(assignmentId, title, course, description, dueDate, reminderMinutes)
                else service.createAssignment(
                    title = title,
                    course = course,
                    description = description,
                    dueDate = dueDate,
                    reminderMinutes = reminderMinutes
                )
                onSaved()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Failed to save assignment."
            } finally {
                _isCreating.value = false
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }
}
