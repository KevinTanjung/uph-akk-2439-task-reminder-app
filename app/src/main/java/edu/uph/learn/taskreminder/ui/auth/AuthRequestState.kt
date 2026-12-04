package edu.uph.learn.taskreminder.ui.auth

import edu.uph.learn.taskreminder.domain.auth.AuthField

data class AuthRequestState(
    val fieldErrors: Map<AuthField, String> = emptyMap(),
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val busy: Boolean = false,
)
