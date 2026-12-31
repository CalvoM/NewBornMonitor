package com.bazeengatech.newbornmonitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BottleFeedingRecordTest {
    @Test
    fun amountMustBePositiveAndFinite() {
        assertTrue(isValidBottleAmount(120.0))
        assertTrue(isValidBottleAmount(2.5))
        assertFalse(isValidBottleAmount(0.0))
        assertFalse(isValidBottleAmount(-1.0))
        assertFalse(isValidBottleAmount(Double.NaN))
        assertFalse(isValidBottleAmount(Double.POSITIVE_INFINITY))
    }

    @Test
    fun notesAreTrimmedAndBlankNotesBecomeNull() {
        assertEquals("Took a little break", normalizeActivityNotes("  Took a little break  "))
        assertNull(normalizeActivityNotes("  \n "))
        assertNull(normalizeActivityNotes(null))
    }

    @Test
    fun bottleAmountFormattingRemovesOnlyUnneededDecimalZeros() {
        assertEquals("120", formatBottleAmount(120.0))
        assertEquals("2.5", formatBottleAmount(2.5))
    }

    @Test
    fun pumpedMilkAndFormulaRemainDistinctBottleTypes() {
        assertEquals(BottleContent.FORMULA, BottleContent.valueOf("FORMULA"))
        assertEquals(BottleContent.PUMPED_MILK, BottleContent.valueOf("PUMPED_MILK"))
        assertEquals(BottleAmountUnit.ML, BottleAmountUnit.valueOf("ML"))
        assertEquals(BottleAmountUnit.OZ, BottleAmountUnit.valueOf("OZ"))
    }
}
