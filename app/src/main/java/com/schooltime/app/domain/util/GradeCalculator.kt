package com.schooltime.app.domain.util

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.ceil

data class GradeScaleEntry(
    val letter: String,
    val scale4: Double,
    val min10: Double,
    val max10: Double,
    val isPassed: Boolean
)

data class GradeTargetRequirement(
    val letter: String,
    val scale4: Double,
    val targetMin10: Double,
    val requiredExamScore: Double?, // null if impossible (> 10.0)
    val alreadyGuaranteed: Boolean,
    val impossible: Boolean
)

/**
 * Quy chế Điều 15 (TNUT):
 * - Điểm bộ phận & điểm thi làm tròn đến 1 chữ số thập phân (thang 10).
 * - Điểm học phần = round1(TP * wTP + Thi * wThi), mặc định wTP = 0.4, wThi = 0.6.
 * - Quy đổi thang 10 -> thang 4 / điểm chữ theo Bảng 1.
 */
object GradeCalculator {

    const val DEFAULT_COMPONENT_WEIGHT = 0.4
    const val DEFAULT_EXAM_WEIGHT = 0.6

    val scaleTable: List<GradeScaleEntry> = listOf(
        GradeScaleEntry("A+", 4.0, 9.0, 10.0, true),
        GradeScaleEntry("A", 3.7, 8.5, 8.9, true),
        GradeScaleEntry("B+", 3.5, 8.0, 8.4, true),
        GradeScaleEntry("B", 3.0, 7.0, 7.9, true),
        GradeScaleEntry("C+", 2.5, 6.5, 6.9, true),
        GradeScaleEntry("C", 2.0, 5.5, 6.4, true),
        GradeScaleEntry("D+", 1.5, 5.0, 5.4, true),
        GradeScaleEntry("D", 1.0, 4.0, 4.9, true),
        GradeScaleEntry("F", 0.0, 0.0, 3.9, false)
    )

    val targetEntries: List<GradeScaleEntry> = listOf(
        GradeScaleEntry("D", 1.0, 4.0, 4.9, true),
        GradeScaleEntry("D+", 1.5, 5.0, 5.4, true),
        GradeScaleEntry("C", 2.0, 5.5, 6.4, true),
        GradeScaleEntry("C+", 2.5, 6.5, 6.9, true),
        GradeScaleEntry("B", 3.0, 7.0, 7.9, true),
        GradeScaleEntry("B+", 3.5, 8.0, 8.4, true),
        GradeScaleEntry("A", 3.7, 8.5, 8.9, true),
        GradeScaleEntry("A+", 4.0, 9.0, 10.0, true)
    )

    fun round1(value: Double): Double {
        return BigDecimal.valueOf(value)
            .setScale(1, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun calculateFinalScore10(
        componentScore: Double,
        examScore: Double,
        componentWeight: Double = DEFAULT_COMPONENT_WEIGHT,
        examWeight: Double = DEFAULT_EXAM_WEIGHT
    ): Double {
        val raw = round1(componentScore) * componentWeight + round1(examScore) * examWeight
        return round1(raw)
    }

    fun convertToScale4(score10: Double): GradeScaleEntry {
        val rounded = round1(score10)
        return scaleTable.firstOrNull { rounded >= it.min10 } ?: scaleTable.last()
    }

    /**
     * Tính điểm thi cuối kỳ tối thiểu (bước 0.1) để đạt từng mức điểm chữ theo Điều 15 TNUT.
     * Được kiểm chứng lại bằng hàm round1() để tránh sai số dấu phẩy động.
     */
    fun calculateRequiredExamScores(
        componentScore: Double,
        componentWeight: Double = DEFAULT_COMPONENT_WEIGHT,
        examWeight: Double = DEFAULT_EXAM_WEIGHT
    ): List<GradeTargetRequirement> {
        val tp = round1(componentScore.coerceIn(0.0, 10.0))
        if (examWeight <= 0.0) return emptyList()

        return targetEntries.map { entry ->
            // Vì điểm TK làm tròn 1 chữ số thập phân (HALF_UP), ngưỡng thô tối thiểu là targetMin10 - 0.05
            val minRawNeeded = entry.min10 - 0.05
            val theoretical = (minRawNeeded - tp * componentWeight) / examWeight

            if (round1(tp * componentWeight) >= entry.min10) {
                GradeTargetRequirement(
                    letter = entry.letter,
                    scale4 = entry.scale4,
                    targetMin10 = entry.min10,
                    requiredExamScore = 0.0,
                    alreadyGuaranteed = true,
                    impossible = false
                )
            } else {
                var candidate = (ceil(theoretical * 10.0) / 10.0).coerceAtLeast(0.0)
                // Tinh chỉnh lên/xuống để đảm bảo chính xác tuyệt đối với round1()
                while (candidate > 0.0 && round1(tp * componentWeight + round1(candidate - 0.1) * examWeight) >= entry.min10) {
                    candidate = round1(candidate - 0.1)
                }
                while (candidate <= 10.0 && round1(tp * componentWeight + candidate * examWeight) < entry.min10) {
                    candidate = round1(candidate + 0.1)
                }
                val verified = round1(candidate)
                if (verified > 10.0 || round1(tp * componentWeight + 10.0 * examWeight) < entry.min10) {
                    GradeTargetRequirement(
                        letter = entry.letter,
                        scale4 = entry.scale4,
                        targetMin10 = entry.min10,
                        requiredExamScore = null,
                        alreadyGuaranteed = false,
                        impossible = true
                    )
                } else {
                    GradeTargetRequirement(
                        letter = entry.letter,
                        scale4 = entry.scale4,
                        targetMin10 = entry.min10,
                        requiredExamScore = verified,
                        alreadyGuaranteed = verified <= 0.0,
                        impossible = false
                    )
                }
            }
        }
    }
}
