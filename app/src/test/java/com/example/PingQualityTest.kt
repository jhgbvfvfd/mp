package com.example

import com.example.model.PingQuality
import org.junit.Assert.assertEquals
import org.junit.Test

class PingQualityTest {

    @Test
    fun pingQuality_classifiesGreenYellowRedCorrectly() {
        assertEquals(PingQuality.GOOD, PingQuality.fromLatency(12))
        assertEquals(PingQuality.GOOD, PingQuality.fromLatency(70))
        assertEquals(PingQuality.MODERATE, PingQuality.fromLatency(71))
        assertEquals(PingQuality.MODERATE, PingQuality.fromLatency(150))
        assertEquals(PingQuality.POOR, PingQuality.fromLatency(151))
        assertEquals(PingQuality.UNKNOWN, PingQuality.fromLatency(null))
    }
}
