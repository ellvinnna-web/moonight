package com.example

import com.example.alarm.AlarmScheduler
import com.example.alarm.SleepCycleCalculator
import com.example.sleep.BedtimeReminderScheduler
import com.example.sleep.SleepTrackingService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {

    @Test
    fun sleepCycleRecommendations_countBack90MinPlus15Min() {
        val recs = SleepCycleCalculator.computeBedtimeRecommendations(targetHour = 6, targetMinute = 30)
        assertEquals(3, recs.size)

        // 6 cycles = 9h + 15m = 21:15
        assertEquals(21, recs[0].bedtimeHour)
        assertEquals(15, recs[0].bedtimeMinute)
        assertEquals(6, recs[0].cyclesCount)

        // 5 cycles = 7h30m + 15m = 22:45
        assertEquals(22, recs[1].bedtimeHour)
        assertEquals(45, recs[1].bedtimeMinute)
        assertEquals(5, recs[1].cyclesCount)
        assertTrue(recs[1].isRecommendedBest)

        // 4 cycles = 6h + 15m = 00:15
        assertEquals(0, recs[2].bedtimeHour)
        assertEquals(15, recs[2].bedtimeMinute)
        assertEquals(4, recs[2].cyclesCount)
    }

    @Test
    fun wakeWindowStart_handlesMidnightWrap() {
        val (h, m) = SleepCycleCalculator.computeWakeWindowStart(0, 10, 20)
        assertEquals(23, h)
        assertEquals(50, m)
    }

    @Test
    fun computeNextTriggerMillis_firesAtStartOfWakeWindow() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 9, 5, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val triggerMillis = AlarmScheduler.computeNextTriggerMillis(
            hour = 6,
            minute = 30,
            repeatDaysMask = 0,
            wakeWindowMinutes = 20,
            nowMillis = nowCal.timeInMillis
        )
        val triggerCal = Calendar.getInstance().apply { timeInMillis = triggerMillis }
        assertEquals(6, triggerCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(10, triggerCal.get(Calendar.MINUTE))
    }

    @Test
    fun bedtimeReminder_computes30MinutesBeforeBedtime() {
        val (h1, m1) = BedtimeReminderScheduler.computeReminderClock(22, 30)
        assertEquals(22, h1)
        assertEquals(0, m1)

        val (h2, m2) = BedtimeReminderScheduler.computeReminderClock(0, 15)
        assertEquals(23, h2)
        assertEquals(45, m2)
    }

    @Test
    fun sleepAutoQuality_scoresDurationAndMovement() {
        assertEquals(5, SleepTrackingService.computeAutoQuality(480, 480, 10))
        assertEquals(4, SleepTrackingService.computeAutoQuality(480, 480, 60))
        assertEquals(3, SleepTrackingService.computeAutoQuality(300, 480, 15))
    }

    @Test
    fun localeHelper_resolvesIndonesianAndEnglish() {
        assertEquals("en", com.example.util.LocaleHelper.normalizeLanguage("en"))
        assertEquals("id", com.example.util.LocaleHelper.normalizeLanguage("id"))
        assertEquals("id", com.example.util.LocaleHelper.normalizeLanguage("unknown"))
        assertEquals("en", com.example.util.LocaleHelper.resolveLocale("en").language)
    }

    @Test
    fun soundEngine_timerCoordinatesNatureAndYouTubePlayback() {
        val engine = com.example.audio.AmbientSoundEngine()
        engine.setTimerMinutes(20)
        assertEquals(20, engine.state.value.timerMinutes)

        engine.selectYouTubeVideo(
            com.example.audio.ActiveYouTubeTrack(
                videoId = "abc123",
                title = "Rain 1 Hour",
                channelTitle = "Nature Channel"
            )
        )
        assertTrue(engine.state.value.isYouTubePlaying)
        assertEquals(1200, engine.state.value.remainingSeconds)

        val beforeStopNonce = engine.state.value.stopAllNonce
        engine.stop(expiredByTimer = true)
        assertEquals(false, engine.state.value.isYouTubePlaying)
        assertEquals(false, engine.state.value.isPlaying)
        assertEquals(beforeStopNonce + 1, engine.state.value.stopAllNonce)
        assertEquals(1, engine.state.value.timerExpiredNonce)
    }

    @Test
    fun geminiAdvisor_formatsLast7DaysAndParsesJsonRecommendations() {
        val now = 1_765_324_800_000L
        val dayMs = 24L * 60L * 60L * 1000L
        val sessions = listOf(
            com.example.data.local.SleepSessionEntity(
                id = 1,
                startTimeMillis = now - 2 * dayMs,
                endTimeMillis = now - dayMs,
                durationMinutes = 435,
                qualityScore = 4,
                targetMinutes = 480,
                dateKey = "2026-12-08"
            ),
            com.example.data.local.SleepSessionEntity(
                id = 2,
                startTimeMillis = now - 12 * dayMs,
                endTimeMillis = now - 11 * dayMs,
                durationMinutes = 360,
                qualityScore = 3,
                targetMinutes = 480,
                dateKey = "2026-11-28"
            )
        )

        val history = com.example.alarm.GeminiBedtimeAdvisor.buildSevenDayHistoryLines(sessions, now)
        assertEquals(1, history.size)
        assertTrue(history[0].contains("2026-12-08"))
        assertTrue(history[0].contains("7 jam 15 menit"))

        val prompt = com.example.alarm.GeminiBedtimeAdvisor.buildPrompt(
            targetHour = 6,
            targetMinute = 30,
            wakeWindowMinutes = 20,
            historyLines = history
        )
        assertTrue(prompt.contains("06:30"))
        assertTrue(prompt.contains("20 menit"))
        assertTrue(prompt.contains("06:10"))
        assertTrue(prompt.contains("7 jam 15 menit"))

        val json = """
            {
              "recommendations": [
                {"bedtime":"21:15","cyclesSummary":"6 siklus • 9j","reason":"Tidur lebih awal membantu memulihkan fokus kuliah pagi.","isIdeal":false},
                {"bedtime":"22:45","cyclesSummary":"5 siklus • 7j 30m","reason":"Lima siklus penuh memberi energi seimbang tanpa rasa pening.","isIdeal":true},
                {"bedtime":"00:15","cyclesSummary":"4 siklus • 6j","reason":"Pilihan darurat saat tugas padat agar tetap bangun di fase ringan.","isIdeal":false}
              ]
            }
        """.trimIndent()
        val parsed = com.example.alarm.GeminiBedtimeAdvisor.parseBedtimeJson(json)
        assertEquals(3, parsed.size)
        assertEquals("22:45", parsed[1].bedtimeClock)
        assertTrue(parsed[1].isIdeal)
    }

    @Test
    fun snoreWavWriter_computesDecibelAndWritesValidRiffWav() {
        val quiet = ShortArray(1600) { 10 }
        val loud = ShortArray(1600) { 8000 }
        val quietDb = com.example.audio.SnoreWavWriter.computeFrameDecibel(quiet, quiet.size)
        val loudDb = com.example.audio.SnoreWavWriter.computeFrameDecibel(loud, loud.size)
        assertTrue(quietDb < com.example.audio.SnoreWavWriter.LOUD_TRIGGER_DB)
        assertTrue(loudDb >= com.example.audio.SnoreWavWriter.LOUD_TRIGGER_DB)

        val baos = java.io.ByteArrayOutputStream()
        com.example.audio.SnoreWavWriter.writePcm16MonoWav(baos, listOf(loud))
        val bytes = baos.toByteArray()
        assertEquals(44 + 1600 * 2, bytes.size)
        assertEquals('R'.code.toByte(), bytes[0])
        assertEquals('I'.code.toByte(), bytes[1])
        assertEquals('F'.code.toByte(), bytes[2])
        assertEquals('F'.code.toByte(), bytes[3])
        assertEquals('W'.code.toByte(), bytes[8])
        assertEquals('A'.code.toByte(), bytes[9])
        assertEquals('V'.code.toByte(), bytes[10])
        assertEquals('E'.code.toByte(), bytes[11])
    }
}
