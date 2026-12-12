package com.example

import com.example.scanner.ScannerStabilizer
import com.example.scanner.WattageParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WattageParserTest {

    @Test
    fun extract_parsesStandardWattsAndCommaNumbers() {
        val simple = WattageParser.extract("MODEL: SF-16\nRATED INPUT: 65W 230V~ 60Hz")
        assertNotNull(simple)
        assertEquals(65.0, simple!!.watts, 0.01)
        assertEquals("EXACT_W", simple.source)

        val comma = WattageParser.extract("POWER CONSUMPTION: 1,500 WATTS")
        assertNotNull(comma)
        assertEquals(1500.0, comma!!.watts, 0.01)
        assertEquals("EXACT_W", comma.source)
    }

    @Test
    fun extract_parsesKilowattsToWatts() {
        val kw = WattageParser.extract("HEATING CAPACITY: 1.5kW / 230V")
        assertNotNull(kw)
        assertEquals(1500.0, kw!!.watts, 0.01)
        assertEquals("EXACT_KW", kw.source)
    }

    @Test
    fun extract_fallsBackToVoltsTimesAmpsWithPowerFactor() {
        val va = WattageParser.extract("INPUT: 230V ~ 60Hz  4.0A")
        assertNotNull(va)
        // 230 * 4.0 * 0.85 = 782W
        assertEquals(782.0, va!!.watts, 0.01)
        assertEquals("CALCULATED_VA", va.source)
    }

    @Test
    fun extract_rejectsOutOfRangeOrUnrelatedNoise() {
        assertNull(WattageParser.extract("MADE IN PHILIPPINES SERIAL 9823412 60Hz"))
        assertNull(WattageParser.extract("POWER: 50000W INDUSTRIAL"))
    }

    @Test
    fun parseDoeQr_extractsLabelDetailsWhenPresent() {
        val qr = WattageParser.parseDoeQr("https://pelp.doe.gov.ph/label?type=aircon&power=820W&monthly=112kWh")
        assertNotNull(qr)
        assertEquals("Aircon (1.0HP Inverter)", qr!!.suggestedName)
        assertEquals(820.0, qr.watts!!, 0.01)
        assertEquals(112.0, qr.monthlyKwh!!, 0.01)

        assertNull(WattageParser.parseDoeQr("https://example.com/menu"))
    }

    @Test
    fun scannerStabilizer_locksAfterTwoConsecutiveMatches() {
        val stabilizer = ScannerStabilizer(requiredMatches = 2)

        val (locked1, count1) = stabilizer.submit("OCR:EXACT_W", 700.0)
        assertFalse(locked1)
        assertEquals(1, count1)

        // Different reading resets streak
        val (lockedDiff, countDiff) = stabilizer.submit("OCR:EXACT_W", 750.0)
        assertFalse(lockedDiff)
        assertEquals(1, countDiff)

        // Matching consecutive reading locks
        val (locked2, count2) = stabilizer.submit("OCR:EXACT_W", 750.0)
        assertTrue(locked2)
        assertEquals(2, count2)

        stabilizer.reset()
        val (afterReset, countAfterReset) = stabilizer.submit("OCR:EXACT_W", 750.0)
        assertFalse(afterReset)
        assertEquals(1, countAfterReset)
    }
}
