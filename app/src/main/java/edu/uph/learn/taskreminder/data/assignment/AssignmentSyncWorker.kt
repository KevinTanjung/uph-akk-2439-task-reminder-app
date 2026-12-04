package edu.uph.learn.taskreminder.data.assignment

import androidx.hilt.work.HiltWorker
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import android.content.Context
import android.util.Log
import androidx.work.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException

@HiltWorker
class AssignmentSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: AssignmentRepository,
    private val auth: FirebaseAuth,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val userId = inputData.getString("user_id") ?: return Result.failure()
        if (auth.currentUser?.uid != userId) return Result.success()
        return try {
            repository.sync(userId)
            Result.success()
        } catch (e: CancellationException) { throw e
        } catch (e: Exception) {
            if (auth.currentUser?.uid != userId) return Result.success()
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
