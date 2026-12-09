package io.github.leonardroepcke.launcher.core

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusTest {
    private val now = LocalDateTime.of(2026, 12, 8, 14, 32)

    @Test fun formatsTimeDateAndBattery() = assertEquals("14:32  Tue 08.12.2026  bat 78%", statusLine(now, 78))

    @Test fun unknownBatteryShowsQuestionMark() = assertEquals("14:32  Tue 08.12.2026  bat ?", statusLine(now, null))
}
