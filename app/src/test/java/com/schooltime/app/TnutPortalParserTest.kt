package com.schooltime.app

import com.schooltime.app.data.remote.TnutAuthSyncResult
import com.schooltime.app.data.remote.TnutPortalSyncRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TnutPortalParserTest {

    @Test
    fun `empty holiday week still returns Success and preserves exact week`() {
        val repo = TnutPortalSyncRepository(sessionStore = null)
        val sampleJson = """
            {
              "result": true,
              "data": {
                "loai_thoi_gian": { "SoTietSang": 3 },
                "ds_tuan_tkb": [
                  {
                    "tuan_hoc_ky": 10,
                    "thong_tin_tuan": "Tuần 10 [Từ 02/03/2026 đến 08/03/2026]",
                    "ngay_bat_dau": "02/03/2026",
                    "ngay_ket_thuc": "08/03/2026",
                    "ds_thoi_khoa_bieu": []
                  }
                ]
              }
            }
        """.trimIndent()

        val result = repo.parseWeeklyTimetableResponse(
            responseText = sampleJson,
            studentName = "SV Test",
            studentCode = "K200001",
            semesterCode = 20262,
            semesterLabel = "Học kỳ 2 (2026 - 2027)",
            today = LocalDate.of(2026, 3, 4)
        )
        assertTrue(result is TnutAuthSyncResult.Success)
        val ok = (result as TnutAuthSyncResult.Success).outcome
        assertTrue(ok.lessons.isEmpty())
        assertEquals(1, ok.allWeeks.size)
        assertTrue(ok.allWeeks.first().isCurrentWeek)
    }

    @Test
    fun `periods 4 to 6 are parsed as afternoon matching TNUT morningPeriods=3`() {
        val repo = TnutPortalSyncRepository(sessionStore = null)
        val sampleJson = """
            {
              "result": true,
              "data": {
                "loai_thoi_gian": { "SoTietSang": 3 },
                "ds_tuan_tkb": [
                  {
                    "tuan_hoc_ky": 11,
                    "thong_tin_tuan": "Tuần 11",
                    "ngay_bat_dau": "09/03/2026",
                    "ngay_ket_thuc": "15/03/2026",
                    "ds_thoi_khoa_bieu": [
                      {
                        "ten_mon": "Chi tiết máy",
                        "ma_mon": "MEC306",
                        "ten_giang_vien": "GV A",
                        "ma_phong": "A10-301",
                        "thu_kieu_so": 2,
                        "tiet_bat_dau": 4,
                        "so_tiet": 2
                      }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val result = repo.parseWeeklyTimetableResponse(
            responseText = sampleJson,
            studentName = "SV Test",
            studentCode = "K200001",
            semesterCode = 20262,
            semesterLabel = "Học kỳ 2 (2026 - 2027)",
            today = LocalDate.of(2026, 3, 10)
        )
        assertTrue(result is TnutAuthSyncResult.Success)
        val ok = (result as TnutAuthSyncResult.Success).outcome
        assertEquals(1, ok.lessons.size)
        assertFalse(ok.lessons.first().isMorning)
        assertFalse(ok.allWeeks.first().lessons.first().isMorning)
    }

    @Test
    fun `lessons missing day or period are skipped instead of fabricated`() {
        val repo = TnutPortalSyncRepository(sessionStore = null)
        val sampleJson = """
            {
              "result": true,
              "data": {
                "loai_thoi_gian": { "SoTietSang": 3 },
                "ds_tuan_tkb": [
                  {
                    "tuan_hoc_ky": 11,
                    "thong_tin_tuan": "Tuần 11",
                    "ngay_bat_dau": "09/03/2026",
                    "ngay_ket_thuc": "15/03/2026",
                    "ds_thoi_khoa_bieu": [
                      { "ten_mon": "Thiếu thứ", "tiet_bat_dau": 1, "so_tiet": 2 },
                      { "ten_mon": "Thiếu tiết", "thu_kieu_so": 2, "so_tiet": 2 },
                      { "ten_mon": "Thiếu số tiết", "thu_kieu_so": 2, "tiet_bat_dau": 1 }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val result = repo.parseWeeklyTimetableResponse(
            responseText = sampleJson,
            studentName = "SV Test",
            studentCode = "K200001",
            semesterCode = 20262,
            semesterLabel = "Học kỳ 2 (2026 - 2027)",
            today = LocalDate.of(2026, 3, 10)
        )
        assertTrue(result is TnutAuthSyncResult.Success)
        assertTrue((result as TnutAuthSyncResult.Success).outcome.lessons.isEmpty())
    }

    @Test
    fun `schema error returns Error instead of empty success`() {
        val repo = TnutPortalSyncRepository(sessionStore = null)
        val errJson = """{ "result": false, "code": 500, "message": "Server error" }"""
        val result = repo.parseWeeklyTimetableResponse(
            responseText = errJson,
            studentName = "SV Test",
            studentCode = "K200001",
            semesterCode = 20262,
            semesterLabel = "Học kỳ 2",
            today = LocalDate.of(2026, 3, 10)
        )
        assertTrue(result is TnutAuthSyncResult.Error)
    }

    @Test
    fun `tuition parser returns null when amount is malformed`() {
        val repo = TnutPortalSyncRepository(sessionStore = null)
        val badJson = """
            {
              "result": true,
              "data": {
                "ds_hoc_phi_hoc_ky": [
                  {
                    "nhhk": 20262,
                    "ten_hoc_ky": "HK2",
                    "hoc_phi": "abc_corrupted",
                    "mien_giam": "0",
                    "duoc_ho_tro": "0",
                    "tong_hoc_bong": "0",
                    "phai_thu": "0",
                    "da_thu": "0",
                    "con_no": "0",
                    "don_gia": "0"
                  }
                ]
              }
            }
        """.trimIndent()
        assertNull(repo.parseTuitionResponse(badJson))
    }

    @Test
    fun `fresh repository has no active session`() {
        val repo = TnutPortalSyncRepository(sessionStore = null)
        assertFalse(repo.hasActiveSession())
    }
}
