package com.schooltime.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.schooltime.app.data.local.entity.LessonEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LessonDao {
    @Query("SELECT * FROM lessons WHERE scheduleId = :scheduleId ORDER BY dayOfWeek ASC, session ASC, periodNumber ASC")
    fun observeBySchedule(scheduleId: Long): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE scheduleId = :scheduleId ORDER BY dayOfWeek ASC, session ASC, periodNumber ASC")
    suspend fun getBySchedule(scheduleId: Long): List<LessonEntity>

    @Query("SELECT * FROM lessons ORDER BY scheduleId ASC, dayOfWeek ASC, periodNumber ASC")
    suspend fun getAll(): List<LessonEntity>

    @Query("SELECT * FROM lessons WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LessonEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(lesson: LessonEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(lessons: List<LessonEntity>)

    @Update
    suspend fun update(lesson: LessonEntity)

    @Delete
    suspend fun delete(lesson: LessonEntity)

    @Query("DELETE FROM lessons WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM lessons")
    suspend fun deleteAll()
}
