package com.schooltime.app.data.remote

data class PortalGradeComponent(
    val code: String,          // e.g. "K1", "T1"
    val name: String,          // e.g. "Kiểm tra", "Điểm thi"
    val weightPercent: Double, // e.g. 40.0, 60.0, 100.0
    val scoreText: String      // e.g. "8.5", "7.0", "V", ""
)

data class PortalSubjectGrade(
    val subjectCode: String,
    val subjectName: String,
    val groupName: String,
    val credits: Double,
    val midtermScoreText: String,
    val examScoreText: String,
    val finalScore10Text: String,
    val finalScore4Text: String,
    val letterGrade: String,
    val resultStatus: Int,         // 1 = Đạt, 0 = Không đạt / không tính, -1 = Chưa có điểm
    val excludedFromGpa: Boolean,
    val excludedReason: String,
    val components: List<PortalGradeComponent>
) {
    val componentWeightPercent: Double
        get() {
            val nonExam = components.filter {
                !it.code.startsWith("T", ignoreCase = true) &&
                    !it.name.contains("thi", ignoreCase = true)
            }
            val sum = nonExam.sumOf { it.weightPercent }
            return if (sum > 0.0) sum else 40.0
        }

    val examWeightPercent: Double
        get() {
            val exam = components.filter {
                it.code.startsWith("T", ignoreCase = true) ||
                    it.name.contains("thi", ignoreCase = true)
            }
            val sum = exam.sumOf { it.weightPercent }
            return if (sum > 0.0) sum else 60.0
        }

    val numericComponentScore: Double?
        get() {
            val direct = midtermScoreText.replace(",", ".").toDoubleOrNull()
            if (direct != null) return direct
            val nonExam = components.filter {
                !it.code.startsWith("T", ignoreCase = true) &&
                    !it.name.contains("thi", ignoreCase = true)
            }
            val valid = nonExam.mapNotNull { comp ->
                val score = comp.scoreText.replace(",", ".").toDoubleOrNull() ?: return@mapNotNull null
                if (comp.weightPercent <= 0.0) return@mapNotNull null
                Pair(score, comp.weightPercent)
            }
            if (valid.isEmpty()) return null
            val totalW = valid.sumOf { it.second }
            if (totalW <= 0.0) return null
            return valid.sumOf { it.first * it.second } / totalW
        }

    val hasFinalExamScore: Boolean
        get() {
            val trimmed = examScoreText.trim()
            return trimmed.isNotEmpty() && trimmed.replace(",", ".").toDoubleOrNull() != null
        }

    val isAbsentExam: Boolean
        get() = examScoreText.trim().equals("V", ignoreCase = true)

    val canPredictExamTarget: Boolean
        get() = !hasFinalExamScore && !isAbsentExam && numericComponentScore != null && examWeightPercent > 0.0
}

data class PortalSemesterGrades(
    val semesterCode: Int,
    val semesterLabel: String,
    val gpa10: String,
    val gpa4: String,
    val cumulativeGpa10: String,
    val cumulativeGpa4: String,
    val earnedCreditsSemester: String,
    val earnedCreditsTotal: String,
    val conductScore: String,
    val conductRank: String,
    val academicStanding: String,
    val warningMessage: String,
    val subjects: List<PortalSubjectGrade>
)

data class PortalExamItem(
    val subjectCode: String,
    val subjectName: String,
    val examFormat: String,      // Hình thức thi
    val room: String,            // Phòng thi
    val location: String,        // Địa điểm / cơ sở
    val dateText: String,        // Ngày thi (dd/MM/yyyy)
    val startTime: String,       // Giờ bắt đầu
    val durationMinutes: String, // Số phút thi
    val seatNumber: String,      // Số báo danh
    val periodRange: String,     // Tiết thi (nếu có)
    val batchName: String,       // Đợt thi / kỳ thi
    val note: String             // Ghi chú
)

data class PortalSemesterOption(
    val code: Int,
    val label: String
)

data class PortalTuitionSemester(
    val semesterCode: Int,
    val groupName: String,
    val semesterLabel: String,
    val rawTuition: Long,
    val exemption: Long,
    val supportAmount: Long,
    val scholarship: Long,
    val payable: Long,
    val paid: Long,
    val balance: Long,       // > 0: còn nợ, == 0: đủ, < 0: dư / khấu trừ
    val unitPricePerCredit: Long,
    val note: String
)

data class PortalTuitionSummary(
    val semesters: List<PortalTuitionSemester>,
    val totalRawTuition: Long,
    val totalExemption: Long,
    val totalPayable: Long,
    val totalPaid: Long,
    val totalBalance: Long,
    val extensionNote: String,
    val extensionDate: String
)

data class PortalAcademicOutcome(
    val studentName: String,
    val studentCode: String,
    val semesters: List<PortalSemesterOption>,
    val gradesBySemester: List<PortalSemesterGrades>,
    val selectedExamSemesterCode: Int,
    val exams: List<PortalExamItem>,
    val examNote: String,
    val tuitionSummary: PortalTuitionSummary? = null
)

sealed class TnutAcademicResult {
    data class Success(val outcome: PortalAcademicOutcome, val ephemeralToken: String) : TnutAcademicResult()
    data class Error(val message: String) : TnutAcademicResult()
}

sealed class TnutExamResult {
    data class Success(val semesterCode: Int, val exams: List<PortalExamItem>, val note: String) : TnutExamResult()
    data class Error(val message: String, val tokenExpired: Boolean = false) : TnutExamResult()
}
