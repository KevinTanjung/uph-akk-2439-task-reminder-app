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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class RegisterViewModel @Inject constructor(private val auth: AuthService) : ViewModel() {
    private val state = MutableStateFlow(AuthRequestState())
    val uiState = state.asStateFlow()

    fun clearError(field: AuthField) {
        state.value = state.value.copy(fieldErrors = state.value.fieldErrors - field, errorMessage = null, successMessage = null)
    }

    fun submit(email: String, password: String, passwordConfirmation: String, onRegisterSuccess: () -> Unit) {
        if (state.value.busy) {
            return
        }

        state.value = state.value.copy(fieldErrors = AuthFormValidator.validateRegistration(email, password, passwordConfirmation))
        state.value = state.value.copy(errorMessage = null)
        if (state.value.fieldErrors.isNotEmpty()) {
            return
        }

        viewModelScope.launch {
            state.value = state.value.copy(busy = true)
            try {
                val user = auth.register(email, password)
                Log.d("RegisterScreen", "User registered: ${user.uid}")
                onRegisterSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseNetworkException) {
                state.value = state.value.copy(errorMessage = "Network error. Please try again.")
            } catch (e: FirebaseAuthException) {
                state.value = state.value.copy(errorMessage = "Registration failed. Please check your details and try again.")
            } catch (e: Exception) {
                Log.e("LoginScreen", "Exception on register: ${e.message}", e)
                state.value = state.value.copy(errorMessage = "Something went wrong. Please try again.")
            } finally {
                state.value = state.value.copy(busy = false)
            }
        }
    }
}
