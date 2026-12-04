package edu.uph.learn.taskreminder.ui.profile

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.uph.learn.taskreminder.data.assignment.ReminderPreferences
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class ReminderSettingsViewModel @Inject constructor(private val preferences: ReminderPreferences) : ViewModel() {
    private val state = MutableStateFlow(preferences.read())
    val uiState = state.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        state.value = state.value.copy(enabled = enabled)
    }

    fun setMinutes(minutes: Long) {
        state.value = state.value.copy(minutes = minutes)
    }

    fun save() {
        preferences.save(state.value)
    }
}
