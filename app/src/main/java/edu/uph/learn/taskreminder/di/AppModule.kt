package edu.uph.learn.taskreminder.di

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import edu.uph.learn.taskreminder.data.assignment.AssignmentDatabase
import edu.uph.learn.taskreminder.data.assignment.AssignmentRepository
import edu.uph.learn.taskreminder.data.assignment.AssignmentSyncWorker
import edu.uph.learn.taskreminder.reminder.ReminderScheduler
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun auth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun firestore(): FirebaseFirestore = FirebaseFirestore.getInstance()

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AssignmentDatabase =
        AssignmentDatabase.getInstance(context)

    @Provides
    @Singleton
    fun reminders(@ApplicationContext context: Context, auth: FirebaseAuth): ReminderScheduler =
        ReminderScheduler(context) { auth.currentUser?.uid }

    @Provides
    @Singleton
    fun assignments(
        @ApplicationContext context: Context,
        database: AssignmentDatabase,
        scheduler: ReminderScheduler,
        auth: FirebaseAuth,
        firestore: FirebaseFirestore,
    ): AssignmentRepository = AssignmentRepository(
        database, scheduler, { AssignmentSyncWorker.enqueue(context, it) }, auth, firestore
    )
}
