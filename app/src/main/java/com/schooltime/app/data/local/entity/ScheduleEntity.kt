package com.schooltime.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val semester: String = "",
    val isActive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
