package com.schooltime.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.schooltime.app.data.local.dao.LessonDao
import com.schooltime.app.data.local.dao.ScheduleDao
import com.schooltime.app.data.local.dao.SubjectDao
import com.schooltime.app.data.local.entity.LessonEntity
import com.schooltime.app.data.local.entity.ScheduleEntity
import com.schooltime.app.data.local.entity.SubjectEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        ScheduleEntity::class,
        SubjectEntity::class,
        LessonEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scheduleDao(): ScheduleDao
    abstract fun subjectDao(): SubjectDao
    abstract fun lessonDao(): LessonDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Migration bảo toàn dữ liệu người dùng giữa các phiên bản schema (không xóa bảng).
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Schema v1 -> v2 giữ nguyên cấu trúc bảng và toàn bộ dữ liệu người dùng
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Schema v2 -> v3 giữ nguyên cấu trúc bảng và toàn bộ dữ liệu người dùng
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE lessons ADD COLUMN source TEXT NOT NULL DEFAULT 'MANUAL'")
                db.execSQL("ALTER TABLE lessons ADD COLUMN portalLessonId TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "schooltime_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .addCallback(SeedDatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class SeedDatabaseCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    seedInitialData(database)
                }
            }
        }
    }
}

/**
 * Khởi tạo một thời khóa biểu trống khi cài mới app.
 * Tên sinh viên, lớp học và toàn bộ tiết học sẽ được tải động từ tài khoản
 * portal.tnut.edu.vn của chính người dùng đăng nhập (hoặc tự thêm thủ công).
 */
internal suspend fun seedInitialData(database: AppDatabase) {
    val scheduleDao = database.scheduleDao()
    if (scheduleDao.getAll().isNotEmpty()) return

    scheduleDao.insert(
        ScheduleEntity(
            name = "Thời khóa biểu của tôi",
            semester = "Chưa đồng bộ Portal",
            isActive = true
        )
    )
}
