package com.schooltime.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.schooltime.app.data.local.entity.ScheduleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY isActive DESC, createdAt DESC")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules ORDER BY isActive DESC, createdAt DESC")
    suspend fun getAll(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<ScheduleEntity?>

    @Query("SELECT * FROM schedules WHERE isActive = 1 LIMIT 1")
    suspend fun getActive(): ScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schedule: ScheduleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(schedules: List<ScheduleEntity>)

    @Update
    suspend fun update(schedule: ScheduleEntity)

    @Delete
    suspend fun delete(schedule: ScheduleEntity)

    @Query("UPDATE schedules SET isActive = 0")
    suspend fun deactivateAll()

    @Query("UPDATE schedules SET isActive = 1 WHERE id = :id")
    suspend fun activateById(id: Long)

    @Query("DELETE FROM schedules")
    suspend fun deleteAll()
}
