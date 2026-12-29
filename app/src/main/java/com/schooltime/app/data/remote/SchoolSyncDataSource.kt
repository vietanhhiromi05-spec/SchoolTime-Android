package com.schooltime.app.data.remote

import com.schooltime.app.domain.model.BackupPayload

sealed class SyncResult {
    data class Success(val payload: BackupPayload, val syncedAt: Long) : SyncResult()
    data class NotConfigured(val message: String) : SyncResult()
    data class Error(val message: String) : SyncResult()
}

/**
 * Kiến trúc trừu tượng sẵn sàng tích hợp REST API của nhà trường trong tương lai.
 * Không giả lập đồng bộ thành công khi chưa có máy chủ thực tế.
 */
interface SchoolSyncDataSource {
    suspend fun fetchLatestTimetable(schoolCode: String, classCode: String): SyncResult
}

class UnconfiguredSchoolSyncDataSource : SchoolSyncDataSource {
    override suspend fun fetchLatestTimetable(schoolCode: String, classCode: String): SyncResult {
        return SyncResult.NotConfigured(
            "Chưa kết nối máy chủ API của nhà trường. Ứng dụng đang hoạt động ở chế độ ngoại tuyến với dữ liệu lưu trên thiết bị."
        )
    }
}
