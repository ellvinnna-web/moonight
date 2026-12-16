package com.example.alarm

data class BedtimeRecommendation(
    val bedtimeHour: Int,
    val bedtimeMinute: Int,
    val cyclesCount: Int,
    val totalSleepMinutes: Int,
    val isRecommendedBest: Boolean = false
)

object SleepCycleCalculator {
    const val FALL_ASLEEP_MINUTES = 15
    const val CYCLE_MINUTES = 90

    /**
     * Computes 3 bedtime recommendations counting backward from the target wake-up time,
     * assuming 15 minutes to fall asleep and 90-minute sleep cycles (6, 5, and 4 cycles).
     */
    fun computeBedtimeRecommendations(
        targetHour: Int,
        targetMinute: Int
    ): List<BedtimeRecommendation> {
        val targetTotalMinutes = targetHour * 60 + targetMinute
        val cyclesOptions = listOf(6, 5, 4)
        return cyclesOptions.map { cycles ->
            val sleepDuration = cycles * CYCLE_MINUTES
            val offsetMinutes = sleepDuration + FALL_ASLEEP_MINUTES
            val bedtimeTotal = (((targetTotalMinutes - offsetMinutes) % 1440) + 1440) % 1440
            BedtimeRecommendation(
                bedtimeHour = bedtimeTotal / 60,
                bedtimeMinute = bedtimeTotal % 60,
                cyclesCount = cycles,
                totalSleepMinutes = sleepDuration,
                isRecommendedBest = cycles == 5
            )
        }
    }

    /**
     * Computes the start clock time of the Wake Window (target minus wakeWindowMinutes).
     */
    fun computeWakeWindowStart(
        targetHour: Int,
        targetMinute: Int,
        wakeWindowMinutes: Int
    ): Pair<Int, Int> {
        val targetTotal = targetHour * 60 + targetMinute
        val startTotal = (((targetTotal - wakeWindowMinutes) % 1440) + 1440) % 1440
        return Pair(startTotal / 60, startTotal % 60)
    }
}
