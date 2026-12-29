package com.schooltime.app.data.remote

import com.schooltime.app.data.preferences.SecureSessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class PortalLessonItem(
    val subjectName: String,
    val subjectCode: String,
    val teacher: String,
    val room: String,
    val dayOfWeek: Int, // 1 = Mon .. 7 = Sun
    val startPeriod: Int,
    val periodCount: Int,
    val startTime: String,
    val endTime: String,
    val className: String = "",
    val note: String = "",
    val isDayBu: Boolean = false,
    val isNghiDay: Boolean = false,
    val isMorning: Boolean = true
)

data class PortalWeekSchedule(
    val weekLabel: String,
    val lessons: List<PortalLessonItem>,
    val isCurrentWeek: Boolean = false,
    val startDateText: String = "",
    val endDateText: String = ""
)

data class PortalSyncOutcome(
    val studentName: String,
    val studentCode: String,
    val className: String,
    val semesterLabel: String,
    val weekLabel: String,
    val lessons: List<PortalLessonItem>,
    val allWeeks: List<PortalWeekSchedule> = emptyList()
)

sealed class TnutAuthSyncResult {
    data class Success(val outcome: PortalSyncOutcome) : TnutAuthSyncResult()
    data class Error(val message: String, val suggestWebFallback: Boolean = false) : TnutAuthSyncResult()
}

private data class PeriodTime(
    val period: Int,
    val start: String,
    val end: String
)

/**
 * Kết nối trực tiếp tới cổng sinh viên TNUT (nền tảng AQTech - portal.tnut.edu.vn).
 * - TKB: POST /api/sch/w-locdstkbtuanusertheohocky
 * - Điểm: POST /api/srm/w-locdsdiemsinhvien?hien_thi_mon_theo_hkdk=false
 * - Lịch thi: POST /api/epm/w-locdslichthisvtheohocky
 *
 * Bảo mật: Mật khẩu không bao giờ được lưu; access_token được mã hóa bằng Android Keystore (AES-256-GCM) và tự xóa khi đăng xuất hoặc HTTP 401.
 */
class TnutPortalSyncRepository(
    private val sessionStore: SecureSessionStore? = null
) {

    private val baseUrl = "https://portal.tnut.edu.vn"
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var inMemoryToken: String? = null

    @Volatile
    private var inMemoryStudentName: String = ""

    @Volatile
    private var inMemoryStudentCode: String = ""

    @Volatile
    private var lastActiveTimetableSemesterCode: Int = 0

    init {
        val saved = sessionStore?.loadSession()
        if (saved != null) {
            inMemoryToken = saved.accessToken
            inMemoryStudentName = saved.studentName
            inMemoryStudentCode = saved.studentCode
        }
    }

    fun hasActiveSession(): Boolean = !inMemoryToken.isNullOrBlank()

    fun clearSession() {
        inMemoryToken = null
        inMemoryStudentName = ""
        inMemoryStudentCode = ""
        lastActiveTimetableSemesterCode = 0
        sessionStore?.clearSession()
    }

    suspend fun loginAndFetchTimetable(
        username: String,
        password: String
    ): TnutAuthSyncResult = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.isEmpty()) {
            return@withContext TnutAuthSyncResult.Error("Vui lòng nhập đầy đủ mã sinh viên và mật khẩu.")
        }

        val authResult = postFormLogin(cleanUser, password)
        if (authResult.first == null) {
            return@withContext TnutAuthSyncResult.Error(
                authResult.third ?: "Sai mã sinh viên/mật khẩu hoặc cổng TNUT đang yêu cầu xác thực bổ sung.",
                suggestWebFallback = true
            )
        }
        val accessToken = authResult.first!!
        val studentName = authResult.second.orEmpty()
        val resolvedName = studentName.ifBlank { cleanUser }
        inMemoryToken = accessToken
        inMemoryStudentName = resolvedName
        inMemoryStudentCode = cleanUser
        sessionStore?.saveSession(accessToken, resolvedName, cleanUser)

        val semesters = fetchSemestersDescending(accessToken).take(3)
        if (semesters.isEmpty()) {
            return@withContext TnutAuthSyncResult.Error(
                "Không lấy được danh sách học kỳ từ cổng TNUT. Vui lòng thử lại sau.",
                suggestWebFallback = true
            )
        }

        var lastError: TnutAuthSyncResult.Error? = null
        var firstNonEmptySemester: Pair<Int, TnutAuthSyncResult.Success>? = null
        for (semester in semesters) {
            val payload = "{\"filter\":{\"hoc_ky\":${semester.first},\"ten_hoc_ky\":\"\",\"is_xem_tkb_chung\":false},\"additional\":{\"paging\":{\"limit\":100,\"page\":1},\"ordering\":[{\"name\":null,\"order_type\":null}]}}"

            val responseText = postAuthorizedJson(
                "$baseUrl/api/sch/w-locdstkbtuanusertheohocky",
                accessToken,
                payload
            )
            if (responseText == null) {
                if (inMemoryToken.isNullOrBlank()) {
                    lastError = TnutAuthSyncResult.Error(
                        "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.",
                        suggestWebFallback = true
                    )
                    break
                }
                lastError = TnutAuthSyncResult.Error(
                    "Đăng nhập thành công nhưng không tải được TKB học kỳ ${semester.first}.",
                    suggestWebFallback = true
                )
                continue
            }

            val parsed = parseWeeklyTimetableResponse(
                responseText = responseText,
                studentName = studentName.ifBlank { cleanUser },
                studentCode = cleanUser,
                semesterCode = semester.first,
                semesterLabel = semester.second
            )
            if (parsed is TnutAuthSyncResult.Success) {
                if (outcomeCoversTodayOrTomorrow(parsed.outcome)) {
                    lastActiveTimetableSemesterCode = semester.first
                    return@withContext parsed
                }
                if (firstNonEmptySemester == null && parsed.outcome.allWeeks.isNotEmpty()) {
                    firstNonEmptySemester = Pair(semester.first, parsed)
                }
            }
            if (parsed is TnutAuthSyncResult.Error) {
                lastError = parsed
            }
        }
        if (firstNonEmptySemester != null) {
            lastActiveTimetableSemesterCode = firstNonEmptySemester.first
            return@withContext firstNonEmptySemester.second
        }

        return@withContext lastError ?: TnutAuthSyncResult.Error(
            "Không tìm thấy thời khóa biểu nào trên Portal.",
            suggestWebFallback = true
        )
    }

    suspend fun refreshTimetableWithSession(): TnutAuthSyncResult = withContext(Dispatchers.IO) {
        val accessToken = inMemoryToken
        if (accessToken.isNullOrBlank()) {
            return@withContext TnutAuthSyncResult.Error("Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại để cập nhật.")
        }
        val cleanUser = inMemoryStudentCode
        val studentName = inMemoryStudentName.ifBlank { cleanUser }

        val semesters = fetchSemestersDescending(accessToken).take(3)
        if (semesters.isEmpty()) {
            return@withContext TnutAuthSyncResult.Error(
                "Không lấy được danh sách học kỳ từ cổng TNUT. Vui lòng thử lại sau.",
                suggestWebFallback = true
            )
        }

        var lastError: TnutAuthSyncResult.Error? = null
        var firstNonEmptySemester: Pair<Int, TnutAuthSyncResult.Success>? = null
        for (semester in semesters) {
            val payload = "{\"filter\":{\"hoc_ky\":${semester.first},\"ten_hoc_ky\":\"\",\"is_xem_tkb_chung\":false},\"additional\":{\"paging\":{\"limit\":100,\"page\":1},\"ordering\":[{\"name\":null,\"order_type\":null}]}}"
            val responseText = postAuthorizedJson(
                "$baseUrl/api/sch/w-locdstkbtuanusertheohocky",
                accessToken,
                payload
            )
            if (responseText == null) {
                if (inMemoryToken.isNullOrBlank()) {
                    lastError = TnutAuthSyncResult.Error("Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại để cập nhật.")
                    break
                }
                lastError = TnutAuthSyncResult.Error("Không tải được TKB học kỳ ${semester.first}.")
                continue
            }
            val parsed = parseWeeklyTimetableResponse(
                responseText = responseText,
                studentName = studentName,
                studentCode = cleanUser,
                semesterCode = semester.first,
                semesterLabel = semester.second
            )
            if (parsed is TnutAuthSyncResult.Success) {
                if (outcomeCoversTodayOrTomorrow(parsed.outcome)) {
                    lastActiveTimetableSemesterCode = semester.first
                    return@withContext parsed
                }
                if (firstNonEmptySemester == null && parsed.outcome.allWeeks.isNotEmpty()) {
                    firstNonEmptySemester = Pair(semester.first, parsed)
                }
            }
            if (parsed is TnutAuthSyncResult.Error) {
                lastError = parsed
            }
        }
        if (firstNonEmptySemester != null) {
            lastActiveTimetableSemesterCode = firstNonEmptySemester.first
            return@withContext firstNonEmptySemester.second
        }
        return@withContext lastError ?: TnutAuthSyncResult.Error("Không cập nhật được thời khóa biểu từ Portal.")
    }

    suspend fun fetchAcademicData(
        username: String? = null,
        password: String? = null,
        isMidtermExam: Boolean = false
    ): TnutAcademicResult = withContext(Dispatchers.IO) {
        val tokenToUse: String
        val resolvedName: String
        val resolvedCode: String

        if (!username.isNullOrBlank() && !password.isNullOrEmpty()) {
            val cleanUser = username.trim()
            val authResult = postFormLogin(cleanUser, password)
            if (authResult.first == null) {
                return@withContext TnutAcademicResult.Error(
                    authResult.third ?: "Sai mã sinh viên hoặc mật khẩu cổng TNUT."
                )
            }

            tokenToUse = authResult.first!!
            resolvedName = authResult.second.orEmpty().ifBlank { cleanUser }
            resolvedCode = cleanUser
            inMemoryToken = tokenToUse
            inMemoryStudentName = resolvedName
            inMemoryStudentCode = resolvedCode
            sessionStore?.saveSession(tokenToUse, resolvedName, resolvedCode)
        } else {
            val cached = inMemoryToken
            if (cached.isNullOrBlank()) {
                return@withContext TnutAcademicResult.Error("Vui lòng đăng nhập tài khoản TNUT để đồng bộ điểm và lịch thi.")
            }
            tokenToUse = cached
            resolvedName = inMemoryStudentName
            resolvedCode = inMemoryStudentCode
        }

        val semesterPairs = fetchSemestersDescending(tokenToUse)
        val gradesJson = postAuthorizedJson(
            "$baseUrl/api/srm/w-locdsdiemsinhvien?hien_thi_mon_theo_hkdk=false",
            tokenToUse,
            "{}"
        )
        val parsedGrades = if (gradesJson != null) {
            parseGradesResponse(gradesJson)
        } else {
            emptyList()
        }

        val mergedSemesters = buildList {
            semesterPairs.forEach { (code, label) -> add(PortalSemesterOption(code, label)) }
            parsedGrades.forEach { sg ->
                if (none { it.code == sg.semesterCode }) {
                    add(PortalSemesterOption(sg.semesterCode, sg.semesterLabel))
                }
            }
        }.sortedByDescending { it.code }

        if (gradesJson == null && mergedSemesters.isEmpty()) {
            return@withContext TnutAcademicResult.Error("Phiên đăng nhập đã hết hạn hoặc Portal không phản hồi. Vui lòng đăng nhập lại.")
        }

        val activeFallback = lastActiveTimetableSemesterCode.takeIf { code ->
            code != 0 && mergedSemesters.any { it.code == code }
        } ?: mergedSemesters.firstOrNull { opt -> opt.code % 10 != 3 }?.code
            ?: mergedSemesters.firstOrNull()?.code
            ?: 20262

        val selectedExamCode = activeFallback
        var exams: List<PortalExamItem> = emptyList()
        var examNote = ""

        // Luôn mặc định hiển thị đúng học kỳ đang học (có TKB hiện tại, ví dụ HK2),
        // KHÔNG tự động nhảy lùi về học kỳ cũ đã thi xong (HK1).
        val examResp = fetchExamScheduleRaw(tokenToUse, selectedExamCode, false)
        if (examResp != null) {
            val parsed = parseExamScheduleResponse(examResp)
            exams = parsed.first
            examNote = parsed.second
        }

        val tuitionJson = postAuthorizedJson(
            "$baseUrl/api/rms/w-locdstonghophocphisv",
            tokenToUse,
            "{}"
        )
        val tuitionSummary = if (tuitionJson != null) parseTuitionResponse(tuitionJson) else null

        return@withContext TnutAcademicResult.Success(
            outcome = PortalAcademicOutcome(
                studentName = resolvedName,
                studentCode = resolvedCode,
                semesters = mergedSemesters,
                gradesBySemester = parsedGrades,
                selectedExamSemesterCode = selectedExamCode,
                exams = exams,
                examNote = examNote,
                tuitionSummary = tuitionSummary
            ),
            ephemeralToken = tokenToUse
        )
    }

    suspend fun fetchExamsForSemester(
        semesterCode: Int,
        isMidterm: Boolean
    ): TnutExamResult = withContext(Dispatchers.IO) {
        val token = inMemoryToken
        if (token.isNullOrBlank()) {
            return@withContext TnutExamResult.Error(
                message = "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.",
                tokenExpired = true
            )
        }
        val responseText = fetchExamScheduleRaw(token, semesterCode, isMidterm)
            ?: return@withContext TnutExamResult.Error("Không tải được lịch thi học kỳ $semesterCode từ Portal.")
        val parsed = parseExamScheduleResponse(responseText)
        return@withContext TnutExamResult.Success(
            semesterCode = semesterCode,
            exams = parsed.first,
            note = parsed.second
        )
    }

    private fun fetchExamScheduleRaw(token: String, semesterCode: Int, isMidterm: Boolean): String? {
        val payload = "{\"filter\":{\"hoc_ky\":$semesterCode,\"is_giua_ky\":$isMidterm},\"additional\":{\"paging\":{\"limit\":100,\"page\":1},\"ordering\":[{\"name\":null,\"order_type\":null}]}}"
        return postAuthorizedJson("$baseUrl/api/epm/w-locdslichthisvtheohocky", token, payload)
    }

    internal fun parseGradesResponse(responseText: String): List<PortalSemesterGrades> {
        return try {
            val root = json.parseToJsonElement(responseText) as? JsonObject ?: return emptyList()
            val data = root["data"] as? JsonObject ?: return emptyList()
            val semesterArray = data["ds_diem_hocky"] as? JsonArray ?: return emptyList()

            semesterArray.mapNotNull { semElem ->
                val semObj = semElem as? JsonObject ?: return@mapNotNull null
                val semesterCode = semObj["hoc_ky"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                    ?: semObj["hoc_ky"]?.jsonPrimitive?.intOrNull
                    ?: return@mapNotNull null
                val semesterLabel = semObj["ten_hoc_ky"]?.jsonPrimitive?.contentOrNull?.trim()
                    ?.takeIf { it.isNotBlank() } ?: "Học kỳ $semesterCode"

                val subjectArr = (semObj["ds_diem_mon_hoc"] as? JsonArray).orEmpty()
                val subjects = subjectArr.mapNotNull { subElem ->
                    val obj = subElem as? JsonObject ?: return@mapNotNull null
                    val subjectName = obj["ten_mon"]?.jsonPrimitive?.contentOrNull?.trim()
                        ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val subjectCode = obj["ma_mon"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val groupName = obj["nhom_to"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val credits = obj["so_tin_chi"]?.jsonPrimitive?.contentOrNull?.replace(",", ".")?.toDoubleOrNull()
                        ?: obj["so_tin_chi"]?.jsonPrimitive?.doubleOrNull
                        ?: 0.0

                    val compArr = (obj["ds_diem_thanh_phan"] as? JsonArray).orEmpty()
                    val components = compArr.mapNotNull { compElem ->
                        val cObj = compElem as? JsonObject ?: return@mapNotNull null
                        val code = cObj["ky_hieu"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                        val name = cObj["ten_thanh_phan"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                        val weight = cObj["trong_so"]?.jsonPrimitive?.contentOrNull?.replace(",", ".")?.toDoubleOrNull()
                            ?: cObj["trong_so"]?.jsonPrimitive?.doubleOrNull
                            ?: 0.0
                        val scoreText = cObj["diem_thanh_phan"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                        PortalGradeComponent(
                            code = code,
                            name = name.ifBlank { code.ifBlank { "Thành phần" } },
                            weightPercent = weight,
                            scoreText = scoreText
                        )
                    }

                    PortalSubjectGrade(
                        subjectCode = subjectCode,
                        subjectName = subjectName,
                        groupName = groupName,
                        credits = credits,
                        midtermScoreText = obj["diem_giua_ky"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                        examScoreText = obj["diem_thi"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                        finalScore10Text = obj["diem_tk"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                        finalScore4Text = obj["diem_tk_so"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                        letterGrade = obj["diem_tk_chu"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                        resultStatus = obj["ket_qua"]?.jsonPrimitive?.intOrNull ?: -1,
                        excludedFromGpa = (obj["khong_tinh_diem_tbtl"]?.jsonPrimitive?.intOrNull ?: 0) == 1,
                        excludedReason = obj["ly_do_khong_tinh_diem_tbtl"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                        components = components
                    )
                }

                PortalSemesterGrades(
                    semesterCode = semesterCode,
                    semesterLabel = semesterLabel,
                    gpa10 = semObj["dtb_hk_he10"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    gpa4 = semObj["dtb_hk_he4"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    cumulativeGpa10 = semObj["dtb_tich_luy_he_10"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    cumulativeGpa4 = semObj["dtb_tich_luy_he_4"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    earnedCreditsSemester = semObj["so_tin_chi_dat_hk"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    earnedCreditsTotal = semObj["so_tin_chi_dat_tich_luy"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    conductScore = semObj["diemrl_hk"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    conductRank = semObj["phan_loai_rl_hk"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    academicStanding = semObj["xep_loai_tkb_hk"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    warningMessage = semObj["canh_cao_hoc_tap"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    subjects = subjects
                )
            }.sortedByDescending { it.semesterCode }
        } catch (_: Exception) {
            emptyList()
        }
    }

    internal fun parseExamScheduleResponse(responseText: String): Pair<List<PortalExamItem>, String> {
        return try {
            val root = json.parseToJsonElement(responseText) as? JsonObject ?: return Pair(emptyList(), "")
            val note = root["thong_bao_ghi_chu"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val data = root["data"] as? JsonObject ?: return Pair(emptyList(), note)

            val examArray = (data["ds_lich_thi"] as? JsonArray)
                ?: (data["ds_lichthi"] as? JsonArray)
                ?: (data["ds_lich_thi_sv"] as? JsonArray)
                ?: emptyArrayList()

            val items = examArray.take(200).mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val subjectName = firstNonBlank(obj, listOf("ten_mon", "ten_mh", "subject_name"))
                val subjectCode = firstNonBlank(obj, listOf("ma_mon", "ma_mh", "subject_code"))
                if (subjectName.isBlank() && subjectCode.isBlank()) return@mapNotNull null

                val startPeriod = firstNonBlank(obj, listOf("tiet_bat_dau"))
                val periodCount = firstNonBlank(obj, listOf("so_tiet"))
                val periodRange = if (startPeriod.isNotBlank() && periodCount.isNotBlank()) {
                    val s = startPeriod.toIntOrNull()
                    val c = periodCount.toIntOrNull()
                    if (s != null && c != null && c > 1) "Tiết $s–${s + c - 1}" else "Tiết $startPeriod"
                } else {
                    startPeriod.takeIf { it.isNotBlank() }?.let { "Tiết $it" }.orEmpty()
                }

                PortalExamItem(
                    subjectCode = subjectCode,
                    subjectName = subjectName.ifBlank { subjectCode },
                    examFormat = firstNonBlank(obj, listOf("hinh_thuc_thi", "ten_hinh_thuc_thi", "hinh_thuc", "loai_thi")),
                    room = firstNonBlank(obj, listOf("ma_phong", "phong_thi", "ten_phong", "phong")),
                    location = firstNonBlank(obj, listOf("dia_diem_thi", "dia_diem", "ten_co_so", "ma_co_so")),
                    dateText = firstNonBlank(obj, listOf("ngay_thi", "ngay_bat_dau")),
                    startTime = normalizeTime(firstNonBlank(obj, listOf("gio_bat_dau", "gio_thi", "ca_thi"))),
                    durationMinutes = firstNonBlank(obj, listOf("so_phut", "thoi_gian_thi", "phut_thi")),
                    seatNumber = firstNonBlank(obj, listOf("so_bao_danh", "sbd")),
                    periodRange = periodRange,
                    batchName = firstNonBlank(obj, listOf("dot_thi", "ky_thi", "ten_ky_thi")),
                    note = firstNonBlank(obj, listOf("ghi_chu", "ghi_chu_sv", "ly_do"))
                )
            }
            Pair(items, note)
        } catch (_: Exception) {
            Pair(emptyList(), "")
        }
    }

    internal fun parseTuitionResponse(responseText: String): PortalTuitionSummary? {
        return try {
            val root = json.parseToJsonElement(responseText) as? JsonObject ?: return null
            val data = root["data"] as? JsonObject ?: return null
            val itemsArr = data["ds_hoc_phi_hoc_ky"] as? JsonArray ?: return null

            val list = itemsArr.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val nhhk = obj["nhhk"]?.jsonPrimitive?.intOrNull
                    ?: obj["nhhk"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                    ?: return@mapNotNull null
                val label = obj["ten_hoc_ky"]?.jsonPrimitive?.contentOrNull?.trim()
                    ?.takeIf { it.isNotBlank() } ?: "Học kỳ $nhhk"
                val rawTuition = parseLongAmount(obj, "hoc_phi") ?: return null
                val exemption = parseLongAmount(obj, "mien_giam") ?: return null
                val supportAmount = parseLongAmount(obj, "duoc_ho_tro") ?: return null
                val scholarship = parseLongAmount(obj, "tong_hoc_bong") ?: return null
                val payable = parseLongAmount(obj, "phai_thu") ?: return null
                val paid = parseLongAmount(obj, "da_thu") ?: return null
                val balance = parseLongAmount(obj, "con_no") ?: return null
                val unitPrice = parseLongAmount(obj, "don_gia") ?: return null
                PortalTuitionSemester(
                    semesterCode = nhhk,
                    groupName = obj["ten_nhom_ct"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    semesterLabel = label,
                    rawTuition = rawTuition,
                    exemption = exemption,
                    supportAmount = supportAmount,
                    scholarship = scholarship,
                    payable = payable,
                    paid = paid,
                    balance = balance,
                    unitPricePerCredit = unitPrice,
                    note = obj["ghi_chu"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                )
            }.sortedByDescending { it.semesterCode }

            PortalTuitionSummary(
                semesters = list,
                totalRawTuition = list.sumOf { it.rawTuition },
                totalExemption = list.sumOf { it.exemption },
                totalPayable = list.sumOf { it.payable },
                totalPaid = list.sumOf { it.paid },
                totalBalance = list.sumOf { it.balance },
                extensionNote = data["noi_dung_gia_han"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                extensionDate = data["ngay_gia_han"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            )
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseLongAmount(obj: JsonObject, key: String): Long? {
        val raw = obj[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (raw.isBlank() || raw.equals("null", ignoreCase = true)) return 0L
        val cleaned = raw.replace(",", "").replace(" ", "").substringBefore(".")
        return cleaned.toLongOrNull()
    }

    private fun emptyArrayList(): JsonArray = JsonArray(emptyList())

    private fun firstNonBlank(obj: JsonObject, keys: List<String>): String {
        for (key in keys) {
            val value = obj[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (value.isNotBlank() && value != "null") return value
        }
        return ""
    }

    private fun outcomeCoversTodayOrTomorrow(outcome: PortalSyncOutcome, today: LocalDate = LocalDate.now()): Boolean {
        val tomorrow = today.plusDays(1)
        return outcome.allWeeks.any { wk ->
            val s = parsePortalDate(wk.startDateText) ?: return@any false
            val e = parsePortalDate(wk.endDateText) ?: return@any false
            val coversToday = !today.isBefore(s) && !today.isAfter(e)
            val coversTomorrow = !tomorrow.isBefore(s) && !tomorrow.isAfter(e)
            coversToday || coversTomorrow
        }
    }

    internal fun parseWeeklyTimetableResponse(
        responseText: String,
        studentName: String,
        studentCode: String,
        semesterCode: Int,
        semesterLabel: String,
        today: LocalDate = LocalDate.now()
    ): TnutAuthSyncResult {
        try {
            val root = json.parseToJsonElement(responseText) as? JsonObject
            if (root == null) {
                return TnutAuthSyncResult.Error("Cổng TNUT không trả về JSON hợp lệ.", suggestWebFallback = true)
            }

            val isOk = root["result"]?.jsonPrimitive?.booleanOrNull
            if (isOk == false) {
                val code = root["code"]?.jsonPrimitive?.contentOrNull ?: "?"
                val serverMsg = root["message"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: "Cổng TNUT từ chối yêu cầu (code=$code)."
                return TnutAuthSyncResult.Error(serverMsg, suggestWebFallback = true)
            }

            val data = root["data"] as? JsonObject
            if (data == null) {
                val code = root["code"]?.jsonPrimitive?.contentOrNull ?: "?"
                return TnutAuthSyncResult.Error(
                    "Phản hồi từ TNUT không có dữ liệu TKB (HK=$semesterCode, code=$code).",
                    suggestWebFallback = true
                )
            }

            val morningPeriods = (data["loai_thoi_gian"] as? JsonObject)
                ?.get("SoTietSang")?.jsonPrimitive?.intOrNull ?: 3

            val periodTimes = (data["ds_tiet_trong_ngay"] as? JsonArray)?.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val tiet = obj["tiet"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                val start = normalizeTime(obj["gio_bat_dau"]?.jsonPrimitive?.contentOrNull)
                val end = normalizeTime(obj["gio_ket_thuc"]?.jsonPrimitive?.contentOrNull)
                if (start.isBlank() || end.isBlank()) return@mapNotNull null
                PeriodTime(tiet, start, end)
            }?.associateBy { it.period } ?: defaultTnutPeriodTimes

            val weeks = data["ds_tuan_tkb"] as? JsonArray
            if (weeks == null || weeks.isEmpty()) {
                return TnutAuthSyncResult.Error(
                    "Học kỳ $semesterLabel (HK=$semesterCode) chưa có tuần TKB trên Portal.",
                    suggestWebFallback = true
                )
            }

            val weekObjects = weeks.mapNotNull { it as? JsonObject }

            val currentWeekObj = weekObjects.firstOrNull { week ->
                val startDate = parsePortalDate(week["ngay_bat_dau"]?.jsonPrimitive?.contentOrNull)
                val endDate = parsePortalDate(week["ngay_ket_thuc"]?.jsonPrimitive?.contentOrNull)
                val afterStart = startDate != null && !today.isBefore(startDate)
                val beforeEnd = endDate != null && !today.isAfter(endDate)
                afterStart && beforeEnd
            }
            // Giữ đúng tuần chứa ngày hôm nay (kể cả khi tuần đó nghỉ/trống), không tự nhảy sang tuần khác.
            val selectedWeekObj = currentWeekObj ?: weekObjects.firstOrNull()

            val weekLabel = selectedWeekObj?.get("thong_tin_tuan")?.jsonPrimitive?.contentOrNull
                ?: "Tuần hiện tại"
            val rawLessons = (selectedWeekObj?.get("ds_thoi_khoa_bieu") as? JsonArray).orEmpty()

            val allParsedWeeks = weekObjects.mapNotNull { weekObj ->
                val wStart = weekObj["ngay_bat_dau"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val wEnd = weekObj["ngay_ket_thuc"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val wNum = weekObj["tuan_hoc_ky"]?.jsonPrimitive?.intOrNull
                val wLabel = weekObj["thong_tin_tuan"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    .ifBlank { if (wNum != null) "Tuần $wNum" else "Tuần" }
                val wRaw = (weekObj["ds_thoi_khoa_bieu"] as? JsonArray).orEmpty()
                val wLessons = wRaw.take(500).mapNotNull { elem ->
                    val obj = elem as? JsonObject ?: return@mapNotNull null
                    if (obj["is_nghi_day"]?.jsonPrimitive?.booleanOrNull == true) return@mapNotNull null
                    val sName = obj["ten_mon"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                    val sCode = obj["ma_mon"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val tName = obj["ten_giang_vien"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val rm = obj["ma_phong"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val cls = obj["ten_lop"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val rDay = obj["thu_kieu_so"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                    if (rDay !in 2..8) return@mapNotNull null
                    val dow = rDay - 1
                    val sPeriod = obj["tiet_bat_dau"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                    val pCount = obj["so_tiet"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                    if (sPeriod !in 1..12 || pCount !in 1..12) return@mapNotNull null
                    val ePeriod = sPeriod + pCount - 1
                    val sTime = periodTimes[sPeriod]?.start ?: defaultTnutPeriodTimes[sPeriod]?.start ?: return@mapNotNull null
                    val eTime = periodTimes[ePeriod]?.end ?: defaultTnutPeriodTimes[ePeriod]?.end ?: return@mapNotNull null
                    PortalLessonItem(
                        subjectName = sName,
                        subjectCode = sCode,
                        teacher = tName,
                        room = rm,
                        dayOfWeek = dow,
                        startPeriod = sPeriod,
                        periodCount = pCount,
                        startTime = sTime,
                        endTime = eTime,
                        className = cls,
                        isMorning = sPeriod <= morningPeriods
                    )
                }
                PortalWeekSchedule(
                    weekLabel = wLabel,
                    lessons = wLessons,
                    isCurrentWeek = weekObj === selectedWeekObj,
                    startDateText = wStart,
                    endDateText = wEnd
                )
            }

            var detectedClassName = ""
            var skippedNghiDay = 0
            var skippedNoName = 0

            val lessons = rawLessons.take(500).mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val isNghiDay = obj["is_nghi_day"]?.jsonPrimitive?.booleanOrNull ?: false
                if (isNghiDay) {
                    skippedNghiDay++
                    return@mapNotNull null
                }

                val subjectName = obj["ten_mon"]?.jsonPrimitive?.contentOrNull?.trim()
                    ?.takeIf { it.isNotBlank() }
                if (subjectName == null) {
                    skippedNoName++
                    return@mapNotNull null
                }
                val subjectCode = obj["ma_mon"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val teacher = obj["ten_giang_vien"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val room = obj["ma_phong"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val clsName = obj["ten_lop"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (detectedClassName.isBlank() && clsName.isNotBlank()) detectedClassName = clsName

                val rawDay = obj["thu_kieu_so"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                if (rawDay !in 2..8) return@mapNotNull null
                val dayOfWeek = rawDay - 1

                val startPeriod = obj["tiet_bat_dau"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                val periodCount = obj["so_tiet"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                if (startPeriod !in 1..12 || periodCount !in 1..12) return@mapNotNull null
                val endPeriod = startPeriod + periodCount - 1

                val startTime = periodTimes[startPeriod]?.start ?: defaultTnutPeriodTimes[startPeriod]?.start ?: return@mapNotNull null
                val endTime = periodTimes[endPeriod]?.end ?: defaultTnutPeriodTimes[endPeriod]?.end ?: return@mapNotNull null

                val credits = obj["so_tin_chi"]?.jsonPrimitive?.intOrNull
                val isDayBu = obj["is_day_bu"]?.jsonPrimitive?.booleanOrNull ?: false
                val dayPhong = obj["day_phong_hk"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

                val noteParts = mutableListOf<String>()
                if (subjectCode.isNotBlank()) noteParts.add("Mã môn: $subjectCode")
                if (credits != null) noteParts.add("$credits tín chỉ")
                if (dayPhong.isNotBlank()) noteParts.add("Khu: $dayPhong")
                if (isDayBu) noteParts.add("Buổi dạy bù")

                PortalLessonItem(
                    subjectName = subjectName,
                    subjectCode = subjectCode,
                    teacher = teacher,
                    room = room,
                    dayOfWeek = dayOfWeek,
                    startPeriod = startPeriod,
                    periodCount = periodCount,
                    startTime = startTime,
                    endTime = endTime,
                    className = clsName,
                    note = noteParts.joinToString(" • "),
                    isDayBu = isDayBu,
                    isNghiDay = false,
                    isMorning = startPeriod <= morningPeriods
                )
            }

            // Tuần nghỉ/tuần thi trống vẫn là kết quả hợp lệ để không rơi nhầm về học kỳ cũ.

            return TnutAuthSyncResult.Success(
                PortalSyncOutcome(
                    studentName = studentName,
                    studentCode = studentCode,
                    className = detectedClassName,
                    semesterLabel = semesterLabel,
                    weekLabel = weekLabel,
                    lessons = lessons,
                    allWeeks = allParsedWeeks
                )
            )
        } catch (e: Exception) {
            return TnutAuthSyncResult.Error(
                "Lỗi đọc JSON TKB (HK=$semesterCode): ${e.javaClass.simpleName} - ${e.message}",
                suggestWebFallback = true
            )
        }
    }

    private fun postFormLogin(username: String, password: String): Triple<String?, String?, String?> {
        val formBody = buildString {
            append("username=").append(URLEncoder.encode(username, "UTF-8"))
            append("&password=").append(URLEncoder.encode(password, "UTF-8"))
            append("&grant_type=password")
        }
        val endpoints = listOf(
            "$baseUrl/api/auth/login",
            "$baseUrl/public/api/auth/login"
        )
        var lastError: String? = null
        for (endpoint in endpoints) {
            var conn: HttpURLConnection? = null
            try {
                val urlObj = URL(endpoint)
                if (urlObj.protocol != "https") {
                    return Triple(null, null, "Địa chỉ đăng nhập không dùng HTTPS an toàn.")
                }
                conn = (urlObj.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    instanceFollowRedirects = false
                    connectTimeout = 12_000
                    readTimeout = 12_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    setRequestProperty("Accept", "application/json")
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(formBody) }
                val code = conn.responseCode
                if (code in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val obj = json.parseToJsonElement(body) as? JsonObject
                    val token = obj?.get("access_token")?.jsonPrimitive?.contentOrNull
                        ?: obj?.get("token")?.jsonPrimitive?.contentOrNull
                    val name = obj?.get("name")?.jsonPrimitive?.contentOrNull
                        ?: obj?.get("fullName")?.jsonPrimitive?.contentOrNull
                        ?: obj?.get("userName")?.jsonPrimitive?.contentOrNull
                        ?: ""
                    if (!token.isNullOrBlank()) {
                        return Triple(token, name, null)
                    }
                    lastError = "Phản hồi đăng nhập thiếu access_token (HTTP $code)."
                } else if (code == 400 || code == 401) {
                    return Triple(null, null, "Sai mã sinh viên hoặc mật khẩu.")
                } else if (code == 404) {
                    lastError = "Không tìm thấy đường dẫn đăng nhập TNUT (HTTP 404)."
                    continue
                } else {
                    return Triple(null, null, "Cổng TNUT trả về mã lỗi HTTP $code.")
                }
            } catch (_: UnknownHostException) {
                lastError = "Không tìm thấy máy chủ portal.tnut.edu.vn (kiểm tra kết nối mạng)."
            } catch (_: SocketTimeoutException) {
                lastError = "Kết nối tới portal.tnut.edu.vn bị quá thời gian (Timeout)."
            } catch (e: javax.net.ssl.SSLException) {
                lastError = "Lỗi chứng chỉ bảo mật SSL (${e.javaClass.simpleName}). Kiểm tra ngày giờ hoặc chứng chỉ gốc trên BlueStacks/máy Android."
            } catch (e: Exception) {
                lastError = "Lỗi kết nối khi đăng nhập: ${e.javaClass.simpleName} - ${e.message ?: "không rõ"}"
            } finally {
                conn?.disconnect()
            }
        }
        return Triple(null, null, lastError ?: "Không thể đăng nhập cổng TNUT.")
    }

    private fun fetchSemestersDescending(token: String): List<Pair<Int, String>> {
        val body = "{\"filter\":{\"is_tieng_anh\":null},\"additional\":{\"paging\":{\"limit\":20,\"page\":1},\"ordering\":[{\"name\":\"hoc_ky\",\"order_type\":1}]}}"
        val responseText = postAuthorizedJson("$baseUrl/api/sch/w-locdshockytkbuser", token, body)
            ?: return emptyList()
        return runCatching {
            val root = json.parseToJsonElement(responseText) as? JsonObject ?: return emptyList()
            val data = root["data"] as? JsonObject ?: return emptyList()
            val items = data["ds_hoc_ky"] as? JsonArray ?: return emptyList()
            items.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val code = obj["hoc_ky"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                val label = obj["ten_hoc_ky"]?.jsonPrimitive?.contentOrNull ?: "Học kỳ $code"
                Pair(code, label)
            }.sortedByDescending { it.first }
        }.getOrDefault(emptyList())
    }

    private fun postAuthorizedJson(url: String, token: String, jsonBody: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            val urlObj = URL(url)
            if (urlObj.protocol != "https") return null
            conn = (urlObj.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                instanceFollowRedirects = false
                connectTimeout = 12_000
                readTimeout = 12_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(jsonBody) }
            val status = conn.responseCode
            if (status == HttpURLConnection.HTTP_UNAUTHORIZED) {
                clearSession()
            }
            if (status in 200..299) {
                readBoundedText(conn.inputStream, 4 * 1024 * 1024)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun readBoundedText(input: java.io.InputStream, maxBytes: Int): String? {
        input.use { stream ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val n = stream.read(buf)
                if (n == -1) break
                total += n
                if (total > maxBytes) return null
                out.write(buf, 0, n)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }

    private fun normalizeTime(raw: String?): String {
        val s = raw?.trim().orEmpty()
        if (s.contains(":")) return s.take(5)
        if (s.length == 4 && s.all { it.isDigit() }) {
            return "${s.substring(0, 2)}:${s.substring(2, 4)}"
        }
        return s
    }

    internal fun parsePortalDate(raw: String?): LocalDate? {
        val s = raw?.trim().orEmpty()
        if (s.isBlank()) return null
        val formatters = listOf(
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("ddMMyyyy"),
            DateTimeFormatter.ISO_LOCAL_DATE
        )
        for (fmt in formatters) {
            runCatching { return LocalDate.parse(s.take(10), fmt) }
        }
        return null
    }

    private val defaultTnutPeriodTimes = mapOf(
        1 to PeriodTime(1, "07:15", "08:30"),
        2 to PeriodTime(2, "08:40", "09:55"),
        3 to PeriodTime(3, "10:05", "11:20"),
        4 to PeriodTime(4, "13:00", "14:15"),
        5 to PeriodTime(5, "14:25", "15:40"),
        6 to PeriodTime(6, "15:50", "17:05"),
        7 to PeriodTime(7, "18:15", "19:30"),
        8 to PeriodTime(8, "19:40", "20:55")
    )
}
