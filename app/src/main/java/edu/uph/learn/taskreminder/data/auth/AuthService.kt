package edu.uph.learn.taskreminder.data.auth

import javax.inject.Inject
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.tasks.await

class AuthService @Inject constructor(private val auth: FirebaseAuth) {

    // Registration also signs in the new user.
    suspend fun register(
        email: String,
        password: String
    ): FirebaseUser {
        val authResult = auth.createUserWithEmailAndPassword(
            email.trim(),
            password
        ).await()

        return authResult.user
            ?: throw IllegalStateException(
                "Registration succeeded without returning a user."
            )
    }

    suspend fun login(
        email: String,
        password: String
    ): FirebaseUser {
        val authResult = auth.signInWithEmailAndPassword(
            email.trim(),
            password
        ).await()

        return authResult.user
            ?: throw IllegalStateException(
                "Login succeeded without returning a user."
            )
    }

    suspend fun sendPasswordResetEmail(email: String) {
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    // Firebase requires recent authentication before changing a password.
    suspend fun editPassword(
        oldPassword: String,
        newPassword: String
    ): FirebaseUser {
        val user = auth.currentUser ?: throw IllegalStateException("No authenticated user found.")
        val email = user.email ?: throw IllegalStateException("The authenticated user has no email address.")
        val credential = EmailAuthProvider.getCredential(email, oldPassword)

        user.reauthenticate(credential).await()
        user.updatePassword(newPassword).await()
        return user
    }

    fun getCurrentUser(): FirebaseUser? {
        return auth.currentUser
    }

    fun isAuthenticated(): Boolean {
        return auth.currentUser != null
    }

    fun signOut() {
        auth.signOut()
    }

    // Adding a listener immediately delivers the current authentication state.
    fun addAuthStateListener(
        onAuthStateChanged: (FirebaseUser?) -> Unit
    ): FirebaseAuth.AuthStateListener {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            onAuthStateChanged(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        return listener
    }

    fun removeAuthStateListener(
        listener: FirebaseAuth.AuthStateListener
    ) {
        auth.removeAuthStateListener(listener)
    }
}
