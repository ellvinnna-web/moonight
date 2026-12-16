package com.example.alarm

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.R
import com.example.data.local.SleepSessionEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class GeminiBedtimeJsonItem(
    val bedtime: String = "",
    val cyclesSummary: String = "",
    val reason: String = "",
    val isIdeal: Boolean = false
)

private data class GeminiBedtimeJsonResponse(
    val recommendations: List<GeminiBedtimeJsonItem> = emptyList()
)

data class AiBedtimeItem(
    val bedtimeHour: Int,
    val bedtimeMinute: Int,
    val bedtimeClock: String,
    val cyclesSummary: String,
    val reason: String,
    val isIdeal: Boolean
)

enum class BedtimeRecommendationSource {
    AI,
    CYCLE_FALLBACK
}

sealed class BedtimeRecommendationUiState {
    data object Idle : BedtimeRecommendationUiState()

    data class Loading(
        val targetHour: Int,
        val targetMinute: Int,
        val wakeWindowMinutes: Int,
        val previewItems: List<AiBedtimeItem>
    ) : BedtimeRecommendationUiState()

    data class Ready(
        val targetHour: Int,
        val targetMinute: Int,
        val wakeWindowMinutes: Int,
        val source: BedtimeRecommendationSource,
        val items: List<AiBedtimeItem>,
        val historyNightsUsed: Int,
        val isOfflineFallback: Boolean = false
    ) : BedtimeRecommendationUiState()
}

object GeminiBedtimeAdvisor {

    private const val TAG = "GeminiBedtimeAdvisor"
    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val bedtimeItemSchema = Schema.obj(
        properties = mapOf(
            "bedtime" to Schema.string(
                description = "Jam tidur yang disarankan dalam format 24 jam HH:mm, misalnya 22:15"
            ),
            "cyclesSummary" to Schema.string(
                description = "Ringkasan siklus dan durasi tidur, misalnya '5 siklus • 7j 30m'"
            ),
            "reason" to Schema.string(
                description = "Alasan singkat tepat satu kalimat dalam bahasa Indonesia"
            ),
            "isIdeal" to Schema.boolean(
                description = "true hanya untuk tepat satu pilihan paling ideal, false untuk dua lainnya"
            )
        )
    )

    private val bedtimeResponseSchema = Schema.obj(
        properties = mapOf(
            "recommendations" to Schema.array(
                items = bedtimeItemSchema,
                description = "Tepat 3 rekomendasi jam tidur berbeda, terurut dari durasi terpanjang ke terpendek",
                minItems = 3,
                maxItems = 3
            )
        )
    )

    suspend fun generateRecommendations(
        context: Context,
        targetHour: Int,
        targetMinute: Int,
        wakeWindowMinutes: Int,
        sessions: List<SleepSessionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): BedtimeRecommendationUiState.Ready {
        val historyLines = buildSevenDayHistoryLines(sessions, nowMillis)
        val fallbackItems = buildCycleFallbackItems(context, targetHour, targetMinute)

        if (!isNetworkAvailable(context)) {
            Log.w(TAG, "No active internet connection; using 90-minute cycle fallback.")
            return BedtimeRecommendationUiState.Ready(
                targetHour = targetHour,
                targetMinute = targetMinute,
                wakeWindowMinutes = wakeWindowMinutes,
                source = BedtimeRecommendationSource.CYCLE_FALLBACK,
                items = fallbackItems,
                historyNightsUsed = historyLines.size,
                isOfflineFallback = true
            )
        }

        val prompt = buildPrompt(
            targetHour = targetHour,
            targetMinute = targetMinute,
            wakeWindowMinutes = wakeWindowMinutes,
            historyLines = historyLines
        )

        return withContext(Dispatchers.IO) {
            try {
                val rawJson = requestWithModel(
                    modelName = PRIMARY_MODEL,
                    thinkingLevel = ThinkingLevel.LOW,
                    timeoutMs = PRIMARY_TIMEOUT_MS,
                    prompt = prompt
                )
                val parsed = parseBedtimeJson(rawJson)
                if (parsed.size >= 3) {
                    BedtimeRecommendationUiState.Ready(
                        targetHour = targetHour,
                        targetMinute = targetMinute,
                        wakeWindowMinutes = wakeWindowMinutes,
                        source = BedtimeRecommendationSource.AI,
                        items = parsed.take(3),
                        historyNightsUsed = historyLines.size
                    )
                } else {
                    Log.w(TAG, "Primary AI returned fewer than 3 valid recommendations; using fallback.")
                    BedtimeRecommendationUiState.Ready(
                        targetHour = targetHour,
                        targetMinute = targetMinute,
                        wakeWindowMinutes = wakeWindowMinutes,
                        source = BedtimeRecommendationSource.CYCLE_FALLBACK,
                        items = fallbackItems,
                        historyNightsUsed = historyLines.size
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isTransientFailure(e)) {
                    Log.w(TAG, "Transient failure on $PRIMARY_MODEL; failing over to $FALLBACK_MODEL.", e)
                    try {
                        val fallbackJson = requestWithModel(
                            modelName = FALLBACK_MODEL,
                            thinkingLevel = ThinkingLevel.MINIMAL,
                            timeoutMs = FALLBACK_TIMEOUT_MS,
                            prompt = prompt
                        )
                        val parsed = parseBedtimeJson(fallbackJson)
                        if (parsed.size >= 3) {
                            return@withContext BedtimeRecommendationUiState.Ready(
                                targetHour = targetHour,
                                targetMinute = targetMinute,
                                wakeWindowMinutes = wakeWindowMinutes,
                                source = BedtimeRecommendationSource.AI,
                                items = parsed.take(3),
                                historyNightsUsed = historyLines.size
                            )
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (fallbackErr: Exception) {
                        Log.e(TAG, "Failover model $FALLBACK_MODEL also failed.", fallbackErr)
                    }
                } else {
                    Log.e(TAG, "Gemini AI bedtime request failed.", e)
                }

                BedtimeRecommendationUiState.Ready(
                    targetHour = targetHour,
                    targetMinute = targetMinute,
                    wakeWindowMinutes = wakeWindowMinutes,
                    source = BedtimeRecommendationSource.CYCLE_FALLBACK,
                    items = fallbackItems,
                    historyNightsUsed = historyLines.size
                )
            }
        }
    }

    private suspend fun requestWithModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        timeoutMs: Long,
        prompt: String
    ): String = withTimeout(timeoutMs) {
        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = bedtimeResponseSchema
                maxOutputTokens = 4096
                thinkingConfig {
                    this.thinkingLevel = thinkingLevel
                }
            }
        )
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            chunk.text?.let { buffer.append(it) }
        }
        buffer.toString()
    }

    private fun isTransientFailure(error: Exception): Boolean {
        return error is TimeoutCancellationException ||
            error is RequestTimeoutException ||
            error is QuotaExceededException ||
            (error is ServerException && isRetryableServerError(error))
    }

    private fun isRetryableServerError(error: ServerException): Boolean {
        val msg = error.message.orEmpty()
        return msg.contains("429") || msg.contains("503") || msg.contains("504") ||
            msg.contains("UNAVAILABLE", ignoreCase = true) ||
            msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true)
    }

    fun buildSevenDayHistoryLines(
        sessions: List<SleepSessionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<String> {
        val cutoff = nowMillis - 7L * 24L * 60L * 60L * 1000L
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val recent = sessions
            .filter { it.endTimeMillis >= cutoff }
            .sortedByDescending { it.endTimeMillis }
            .take(7)

        return recent.map { session ->
            val dateLabel = session.dateKey.ifBlank {
                dateFormat.format(Date(session.endTimeMillis))
            }
            val hrs = session.durationMinutes / 60
            val mins = session.durationMinutes % 60
            "$dateLabel: ${hrs} jam ${mins} menit"
        }
    }

    fun buildPrompt(
        targetHour: Int,
        targetMinute: Int,
        wakeWindowMinutes: Int,
        historyLines: List<String>
    ): String {
        val targetStr = String.format(Locale.US, "%02d:%02d", targetHour, targetMinute)
        val (startH, startM) = SleepCycleCalculator.computeWakeWindowStart(
            targetHour,
            targetMinute,
            wakeWindowMinutes
        )
        val startStr = String.format(Locale.US, "%02d:%02d", startH, startM)
        val historySection = if (historyLines.isEmpty()) {
            "Belum ada riwayat durasi tidur 7 hari terakhir."
        } else {
            historyLines.joinToString(separator = "\n") { "- $it" }
        }

        return """
            Kamu adalah asisten tidur cerdas untuk aplikasi mahasiswa bernama Moonight.
            Berikan tepat 3 rekomendasi jam tidur berbeda berdasarkan data pengguna berikut:
            - Jam bangun target: $targetStr
            - Wake Window: $wakeWindowMinutes menit sebelum target (alarm dapat mulai berbunyi pada $startStr)
            - Riwayat durasi tidur 7 hari terakhir:
            $historySection

            Aturan jawaban:
            1. Pertimbangkan siklus tidur ~90 menit dan waktu sekitar 15 menit untuk tertidur, serta pola durasi 7 hari terakhir jika tersedia (misalnya bila kurang tidur atau sudah cukup).
            2. Kembalikan 3 pilihan jam tidur dalam format 24 jam HH:mm (terurut dari tidur lebih awal ke lebih larut).
            3. Tandai tepat satu pilihan dengan isIdeal = true yang paling sehat dan realistis.
            4. Setiap rekomendasi wajib memiliki alasan singkat TEPAT 1 kalimat dalam bahasa Indonesia yang ramah, ringkas, dan mudah dibaca saat mengantuk.
        """.trimIndent()
    }

    private val moshiAdapter = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
        .adapter(GeminiBedtimeJsonResponse::class.java)

    fun parseBedtimeJson(rawJson: String): List<AiBedtimeItem> {
        if (rawJson.isBlank()) return emptyList()
        return try {
            val response = moshiAdapter.fromJson(rawJson.trim()) ?: return emptyList()
            val items = mutableListOf<AiBedtimeItem>()
            for (obj in response.recommendations) {
                val parsedClock = parseClockOrNull(obj.bedtime.trim()) ?: continue
                val (hour, minute) = parsedClock
                val normalizedClock = String.format(Locale.US, "%02d:%02d", hour, minute)
                val summary = obj.cyclesSummary.trim().ifEmpty { "90m" }
                val reason = obj.reason.trim()
                if (reason.isEmpty()) continue
                items.add(
                    AiBedtimeItem(
                        bedtimeHour = hour,
                        bedtimeMinute = minute,
                        bedtimeClock = normalizedClock,
                        cyclesSummary = summary,
                        reason = reason,
                        isIdeal = obj.isIdeal
                    )
                )
            }
            if (items.isNotEmpty() && items.none { it.isIdeal }) {
                val idealIndex = if (items.size >= 2) 1 else 0
                items[idealIndex] = items[idealIndex].copy(isIdeal = true)
            }
            items
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse Gemini JSON output", e)
            emptyList()
        }
    }

    fun parseClockOrNull(value: String): Pair<Int, Int>? {
        val parts = value.trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return Pair(hour, minute)
    }

    fun buildCycleFallbackItems(
        context: Context,
        targetHour: Int,
        targetMinute: Int
    ): List<AiBedtimeItem> {
        val cycleRecs = SleepCycleCalculator.computeBedtimeRecommendations(targetHour, targetMinute)
        return cycleRecs.map { rec ->
            val clock = String.format(Locale.US, "%02d:%02d", rec.bedtimeHour, rec.bedtimeMinute)
            val hrs = rec.totalSleepMinutes / 60
            val mins = rec.totalSleepMinutes % 60
            val durationText = if (mins > 0) {
                context.getString(R.string.stats_duration_format, hrs, mins)
            } else {
                context.getString(R.string.alarm_ai_hours_only, hrs)
            }
            val cyclesSummary = context.getString(
                R.string.alarm_ai_cycle_summary,
                rec.cyclesCount,
                durationText
            )
            val reason = when (rec.cyclesCount) {
                6 -> context.getString(R.string.alarm_ai_fallback_reason_6)
                5 -> context.getString(R.string.alarm_ai_fallback_reason_5)
                else -> context.getString(R.string.alarm_ai_fallback_reason_4)
            }
            AiBedtimeItem(
                bedtimeHour = rec.bedtimeHour,
                bedtimeMinute = rec.bedtimeMinute,
                bedtimeClock = clock,
                cyclesSummary = cyclesSummary,
                reason = reason,
                isIdeal = rec.isRecommendedBest
            )
        }
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
