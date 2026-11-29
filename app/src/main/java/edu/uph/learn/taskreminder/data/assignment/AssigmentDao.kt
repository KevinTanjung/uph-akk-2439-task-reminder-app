package edu.uph.learn.taskreminder.data.assignment

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AssignmentDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(assignment: Assignment)

    @Upsert
    suspend fun upsert(assignment: Assignment)

    @Query("SELECT * FROM assignments WHERE user_id = :userId ORDER BY due_date ASC")
    fun observeAll(userId: String): Flow<List<Assignment>>

    @Query("SELECT * FROM assignments WHERE user_id = :userId AND is_deleted = 0 ORDER BY due_date ASC")
    fun observeAssignmentByUser(userId: String): Flow<List<Assignment>>

    @Query("SELECT * FROM assignments WHERE user_id = :userId AND id = :id")
    suspend fun get(userId: String, id: String): Assignment?

    @Query("SELECT * FROM assignments WHERE user_id = :userId")
    suspend fun getAll(userId: String): List<Assignment>

    @Query("SELECT * FROM assignments WHERE user_id = :userId AND sync_status = 'PENDING'")
    suspend fun pending(userId: String): List<Assignment>
}
