package edu.uph.learn.taskreminder.ui.auth

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.uph.learn.taskreminder.domain.auth.AuthField
import edu.uph.learn.taskreminder.ui.component.InternalHeader
import edu.uph.learn.taskreminder.ui.component.PasswordField
import edu.uph.learn.taskreminder.ui.component.PrimaryButton
import edu.uph.learn.taskreminder.ui.theme.ColdBackground
import edu.uph.learn.taskreminder.ui.theme.Danger
import edu.uph.learn.taskreminder.ui.theme.interFamily

@Composable
fun EditPasswordScreen(
    onBackToProfile: () -> Unit,
    onPasswordUpdated: () -> Unit,
    viewModel: EditPasswordViewModel = hiltViewModel()
) {
    var oldPassword by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordConfirmation by remember { mutableStateOf("") }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val fieldErrors = state.fieldErrors
    val errorMessage = state.errorMessage
    val isEditingPassword = state.busy

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                EditPasswordUiEvent.PasswordUpdated -> { onPasswordUpdated() }
            }
        }
    }

    Column (
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .background(ColdBackground)
            .padding(24.dp)
    ) {
        InternalHeader(
            title = "Edit Password",
            subtitle = "Choose a strong password to protect your account.",
            onBackClick = onBackToProfile
        )

        Spacer(Modifier.height(24.dp))

        PasswordField(
            label = "Current Password",
            value = oldPassword,
            onValueChange = {
                oldPassword = it
                viewModel.clearError(AuthField.PASSWORD_OLD)
            },
            placeholder = "Enter current password",
            errorMessage = fieldErrors[AuthField.PASSWORD_OLD]
        )

        Spacer(Modifier.height(8.dp))

        PasswordField(
            label = "New Password",
            value = password,
            onValueChange = {
                password = it
                viewModel.clearError(AuthField.PASSWORD)
            },
            placeholder = "Enter new password",
            errorMessage = fieldErrors[AuthField.PASSWORD]
        )

        Spacer(Modifier.height(8.dp))

        PasswordField(
            label = "Confirm New Password",
            value = passwordConfirmation,
            onValueChange = {
                passwordConfirmation = it
                viewModel.clearError(AuthField.PASSWORD_CONFIRMATION)
            },
            placeholder = "Re-enter new password",
            hint = "Your new passwords must match.",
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
            enabled = !isEditingPassword,
            label = if (isEditingPassword) "Saving Password..." else "Save Password",
            onClick = {
                viewModel.editPassword(oldPassword, password, passwordConfirmation)
            }
        )
    }
}
