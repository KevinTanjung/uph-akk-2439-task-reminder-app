package edu.uph.learn.taskreminder.ui.auth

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class ResetPasswordViewModel @Inject constructor(private val auth: AuthService) : ViewModel() {
    private val state = MutableStateFlow(AuthRequestState())
    val uiState = state.asStateFlow()

    fun clearError(field: AuthField) {
        state.value = state.value.copy(fieldErrors = state.value.fieldErrors - field, errorMessage = null, successMessage = null)
    }

    fun submit(email: String) {
        if (state.value.busy) {
            return
        }

        state.value = state.value.copy(fieldErrors = AuthFormValidator.validateResetPassword(email))
        state.value = state.value.copy(errorMessage = null)
        if (state.value.fieldErrors.isNotEmpty()) {
            return
        }

        viewModelScope.launch {
            state.value = state.value.copy(busy = true)
            state.value = state.value.copy(errorMessage = null)
            state.value = state.value.copy(successMessage = null)

            try {
                auth.sendPasswordResetEmail(email)
                state.value = state.value.copy(successMessage = "If an account exists for this email, password-reset " +
                        "instructions may be sent. Check your inbox and spam folder.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseNetworkException) {
                state.value = state.value.copy(errorMessage = "Network error. Please try again.")
            } catch (e: FirebaseAuthException) {
                state.value = state.value.copy(errorMessage = "Unable to process the request. Please check the email " +
                        "and try again.")
            } catch (e: Exception) {
                state.value = state.value.copy(errorMessage = "Something went wrong. Please try again.")
            } finally {
                state.value = state.value.copy(busy = false)
            }
        }
    }
}
