package com.schooltime.app

import com.schooltime.app.domain.util.GradeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GradeCalculatorTest {

    @Test
    fun round1_halfUp_matchesTnutRegulation() {
        assertEquals(5.5, GradeCalculator.round1(5.45), 0.0001)
        assertEquals(5.4, GradeCalculator.round1(5.44), 0.0001)
        assertEquals(9.0, GradeCalculator.round1(8.95), 0.0001)
        assertEquals(4.0, GradeCalculator.round1(3.95), 0.0001)
        assertEquals(3.9, GradeCalculator.round1(3.94), 0.0001)
    }

    @Test
    fun convertToScale4_matchesTable1() {
        assertEquals("A+" to 4.0, GradeCalculator.convertToScale4(9.0).let { it.letter to it.scale4 })
        assertEquals("A" to 3.7, GradeCalculator.convertToScale4(8.5).let { it.letter to it.scale4 })
        assertEquals("B+" to 3.5, GradeCalculator.convertToScale4(8.0).let { it.letter to it.scale4 })
        assertEquals("B" to 3.0, GradeCalculator.convertToScale4(7.0).let { it.letter to it.scale4 })
        assertEquals("C+" to 2.5, GradeCalculator.convertToScale4(6.5).let { it.letter to it.scale4 })
        assertEquals("C" to 2.0, GradeCalculator.convertToScale4(5.5).let { it.letter to it.scale4 })
        assertEquals("D+" to 1.5, GradeCalculator.convertToScale4(5.0).let { it.letter to it.scale4 })
        assertEquals("D" to 1.0, GradeCalculator.convertToScale4(4.0).let { it.letter to it.scale4 })
        assertEquals("F" to 0.0, GradeCalculator.convertToScale4(3.9).let { it.letter to it.scale4 })
    }

    @Test
    fun calculateRequiredExamScores_withTp70_matchesExactFormula() {
        val reqs = GradeCalculator.calculateRequiredExamScores(7.0, 0.4, 0.6)
        val reqD = reqs.first { it.letter == "D" }
        val reqB = reqs.first { it.letter == "B" }
        val reqAPlus = reqs.first { it.letter == "A+" }

        assertNotNull(reqD.requiredExamScore)
        assertTrue(GradeCalculator.calculateFinalScore10(7.0, reqD.requiredExamScore!!) >= 4.0)
        assertFalse(reqD.impossible)

        assertNotNull(reqB.requiredExamScore)
        assertTrue(GradeCalculator.calculateFinalScore10(7.0, reqB.requiredExamScore!!) >= 7.0)

        assertTrue(reqAPlus.impossible)
    }
}
