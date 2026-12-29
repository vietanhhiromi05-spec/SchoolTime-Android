package com.schooltime.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val defaultTeacher: String = "",
    val defaultRoom: String = "",
    val colorHex: Long = 0xFF4F46E5,
    val note: String = "",
    val suppliesNote: String = ""
)
