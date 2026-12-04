package edu.uph.learn.taskreminder.ui.auth

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.uph.learn.taskreminder.domain.auth.AuthField
import edu.uph.learn.taskreminder.ui.component.ExternalHeader
import edu.uph.learn.taskreminder.ui.component.FormField
import edu.uph.learn.taskreminder.ui.component.PasswordField
import edu.uph.learn.taskreminder.ui.component.PrimaryButton
import edu.uph.learn.taskreminder.ui.component.SubtextButton
import edu.uph.learn.taskreminder.ui.theme.ColdBackground
import edu.uph.learn.taskreminder.ui.theme.Danger
import edu.uph.learn.taskreminder.ui.theme.Ink
import edu.uph.learn.taskreminder.ui.theme.MutedText
import edu.uph.learn.taskreminder.ui.theme.interFamily

@Composable
fun RegisterScreen(
    onRegisterSuccess: () -> Unit,
    onBackToLogin: () -> Unit,
    viewModel: RegisterViewModel = hiltViewModel()
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordConfirmation by remember { mutableStateOf("") }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val fieldErrors = state.fieldErrors
    val errorMessage = state.errorMessage
    val isRegistering = state.busy

    Column (
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .background(ColdBackground)
            .padding(24.dp)
    ) {
        ExternalHeader()

        Text(
            text = "Create Your Account",
            color = Ink,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 27.sp,
            fontFamily = interFamily
        )
        Spacer(Modifier.height(16.dp))
        Text(
            color = MutedText,
            text = "Start organising your assignments today.",
            fontSize = 14.sp,
            fontFamily = interFamily
        )

        Spacer(Modifier.height(24.dp))

        FormField(
            label = "Email Address",
            value = email,
            onValueChange = {
                email = it
                viewModel.clearError(AuthField.EMAIL)
            },
            placeholder = "you@example.com",
            errorMessage = fieldErrors[AuthField.EMAIL],
            keyboardType = KeyboardType.Email
        )

        Spacer(Modifier.height(24.dp))

        PasswordField(
            label = "Password",
            value = password,
            onValueChange = {
                password = it
                viewModel.clearError(AuthField.PASSWORD)
            },
            placeholder = "Enter your password",
            errorMessage = fieldErrors[AuthField.PASSWORD]
        )

        Spacer(Modifier.height(24.dp))

        PasswordField(
            label = "Confirm Password",
            value = passwordConfirmation,
            onValueChange = {
                passwordConfirmation = it
                viewModel.clearError(AuthField.PASSWORD_CONFIRMATION)
            },
            placeholder = "Re-enter your password",
            hint = "Both password fields must match.",
            errorMessage = fieldErrors[AuthField.PASSWORD_CONFIRMATION]
        )

        Spacer(Modifier.height(16.dp))

        errorMessage?.let { message ->
            Text(
                text = message,
                color = Danger,
                fontSize = 14.sp,
                fontFamily = interFamily
            )

            Spacer(Modifier.height(12.dp))
        }

        PrimaryButton(
            enabled = !isRegistering,
            label = if (isRegistering) "Creating Account..." else "Create Account",
            onClick = {
                viewModel.submit(email, password, passwordConfirmation, onRegisterSuccess)
            }
        )

        Spacer(Modifier.height(16.dp))

        SubtextButton("Log In", onBackToLogin, "Already have an account?")
    }
}
