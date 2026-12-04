package edu.uph.learn.taskreminder.ui.auth

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.uph.learn.taskreminder.data.auth.AuthService
import edu.uph.learn.taskreminder.domain.auth.AuthField
import edu.uph.learn.taskreminder.domain.auth.AuthFormValidator
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

@HiltViewModel
class EditPasswordViewModel @Inject constructor(private val auth: AuthService) : ViewModel() {
    private val state = MutableStateFlow(AuthRequestState())
    val uiState = state.asStateFlow()

    private val _events = Channel<EditPasswordUiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun editPassword(
        oldPassword: String,
        newPassword: String,
        confirmation: String
    ) {
        if (state.value.busy) {
            return
        }
        val errors = AuthFormValidator.validateEditPassword(oldPassword, newPassword, confirmation)
        state.value = AuthRequestState(fieldErrors = errors, busy = errors.isEmpty())
        if (errors.isNotEmpty()) {
            return
        }

        viewModelScope.launch {
            try {
                auth.editPassword(
                    oldPassword = oldPassword,
                    newPassword = newPassword
                )
                _events.send(EditPasswordUiEvent.PasswordUpdated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseNetworkException) {
                Log.e("EditPasswordScreen", "FirebaseNetworkException on edit password: ${e.message}", e)
                state.value = state.value.copy(errorMessage = "Network error. Please try again.")
            } catch (e: FirebaseAuthException) {
                Log.e("EditPasswordScreen", "FirebaseAuthException on edit password: ${e.message}", e)
                state.value = state.value.copy(errorMessage = "Edit password failed. Please check your current " +
                        "password and try again.")
            } catch (e: Exception) {
                Log.e("EditPasswordScreen", "Exception on edit password: ${e.message}", e)
                state.value = state.value.copy(errorMessage = "Something went wrong. Please try again.")
            } finally {
                state.value = state.value.copy(busy = false)
            }
        }
    }

    fun clearError(field: AuthField) {
        state.value = state.value.copy(fieldErrors = state.value.fieldErrors - field, errorMessage = null)
    }
}
