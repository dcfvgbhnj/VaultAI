package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_entities ORDER BY isFolder DESC, name ASC")
    fun getAllVaultEntities(): Flow<List<VaultEntity>>

    @Query("SELECT * FROM vault_entities WHERE parentId = :parentId ORDER BY isFolder DESC, name ASC")
    fun getEntitiesInFolder(parentId: Long?): Flow<List<VaultEntity>>

    @Query("SELECT * FROM vault_entities WHERE parentId IS NULL ORDER BY isFolder DESC, name ASC")
    fun getRootEntities(): Flow<List<VaultEntity>>

    @Query("SELECT * FROM vault_entities WHERE id = :id")
    suspend fun getEntityById(id: Long): VaultEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntity(entity: VaultEntity): Long

    @Update
    suspend fun updateEntity(entity: VaultEntity)

    @Delete
    suspend fun deleteEntity(entity: VaultEntity)

    @Query("DELETE FROM vault_entities WHERE id = :id")
    suspend fun deleteEntityById(id: Long)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY dateMillis ASC, timeMillis ASC")
    fun getAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE dateMillis >= :startMillis AND dateMillis < :endMillis ORDER BY timeMillis ASC")
    fun getTasksForDateRange(startMillis: Long, endMillis: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)
}

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activities ORDER BY timestamp DESC")
    fun getAllActivities(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentActivities(limit: Int): Flow<List<ActivityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivity(activity: ActivityEntity): Long

    @Query("DELETE FROM activities")
    suspend fun clearAllActivities()
}
