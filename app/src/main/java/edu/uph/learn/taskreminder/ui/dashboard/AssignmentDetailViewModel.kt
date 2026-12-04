package edu.uph.learn.taskreminder.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.uph.learn.taskreminder.data.assignment.Assignment
import edu.uph.learn.taskreminder.data.assignment.AssignmentService
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AssignmentDetailUiState(
    val saving: Boolean = false,
    val error: String? = null,
    val deleted: Boolean = false,
)

@HiltViewModel
class AssignmentDetailViewModel @Inject constructor(private val service: AssignmentService) : ViewModel() {
    private val state = MutableStateFlow(AssignmentDetailUiState())
    val uiState = state.asStateFlow()

    fun change(task: Assignment, delete: Boolean) {
        if (state.value.saving || state.value.deleted) {
            return
        }
        state.value = AssignmentDetailUiState(saving = true)
        viewModelScope.launch {
            try {
                if (delete) {
                    service.delete(task.id)
                } else {
                    service.complete(task.id, !task.isCompleted)
                }
                state.value = AssignmentDetailUiState(deleted = delete)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.value = AssignmentDetailUiState(error = e.message ?: "Unable to save assignment.")
            } finally {
                state.value = state.value.copy(saving = false)
            }
        }
    }
}
