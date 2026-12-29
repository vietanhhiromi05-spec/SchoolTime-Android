package com.schooltime.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "lessons",
    foreignKeys = [
        ForeignKey(
            entity = ScheduleEntity::class,
            parentColumns = ["id"],
            childColumns = ["scheduleId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["scheduleId"]),
        Index(value = ["subjectId"]),
        Index(value = ["dayOfWeek"])
    ]
)
data class LessonEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val scheduleId: Long,
    val subjectId: Long,
    val dayOfWeek: Int,
    val periodNumber: Int,
    val session: String,
    val startTime: String,
    val endTime: String,
    val room: String,
    val teacher: String,
    val note: String = "",
    val weekParity: String = "ALL",
    val isExam: Boolean = false,
    val examNote: String = "",
    val source: String = "MANUAL",
    val portalLessonId: String = ""
)
