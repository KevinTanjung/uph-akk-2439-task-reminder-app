package edu.uph.learn.taskreminder.data.assignment

import android.content.Context
import android.util.Log
import androidx.work.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import edu.uph.learn.taskreminder.TaskReminderApplication
import kotlinx.coroutines.CancellationException

class AssignmentSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val userId = inputData.getString("user_id") ?: return Result.failure()
        if (FirebaseAuth.getInstance().currentUser?.uid != userId) return Result.success()
        val repository = (applicationContext as TaskReminderApplication).repository
        return try {
            repository.sync(userId)
            Result.success()
        } catch (e: CancellationException) { throw e
        } catch (e: Exception) {
            if (FirebaseAuth.getInstance().currentUser?.uid != userId) return Result.success()
            Log.e("AssignmentSync", "Cloud sync failed", e)
            repository.reportSyncError(if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED)
                "Cloud access was denied. Your changes are saved on this device."
                else "Cloud sync is unavailable. Your changes are saved on this device. Check your connection and retry.")
            if (e is FirebaseFirestoreException && e.code in setOf(FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    FirebaseFirestoreException.Code.UNAUTHENTICATED, FirebaseFirestoreException.Code.INVALID_ARGUMENT)) Result.failure()
            else Result.retry()
        }
    }

    companion object {
        fun enqueue(context: Context, userId: String) {
            val request = OneTimeWorkRequestBuilder<AssignmentSyncWorker>()
                .setInputData(workDataOf("user_id" to userId))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("sync-$userId", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }
    }
}
