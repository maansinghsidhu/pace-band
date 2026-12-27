package com.northfield.paceband.platform

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class AiAidStationMarker(
    val kmMarker: Double,
    val name: String,
    val gradePercent: Double,
    val recommendedPaceNote: String,
)

@Serializable
data class AiCourseFuelAnalysis(
    val courseTitle: String,
    val distanceMeters: Double,
    val elevationSamplesMeters: List<Double>,
    val recommendedEarlyDeltaSecPerKm: Double,
    val recommendedMidDeltaSecPerKm: Double,
    val recommendedLateDeltaSecPerKm: Double,
    val carbGramsPerHour: Int,
    val fluidMlPerHour: Int,
    val sodiumMgPerHour: Int,
    val gelProductSummary: String,
    val aidStations: List<AiAidStationMarker>,
    val isOfflinePreview: Boolean = false,
)

class CourseAiParser(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun analyzeCourseAndGel(
        documentBytes: ByteArray?,
        mimeType: String?,
        runnerNotes: String,
    ): Result<AiCourseFuelAnalysis> = withContext(Dispatchers.IO) {
        val firebaseReady = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        if (!firebaseReady || documentBytes == null || mimeType.isNullOrBlank()) {
            return@withContext Result.success(buildDeterministicPreview(runnerNotes))
        }

        val liveResult = runCatching {
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = "gemini-2.5-flash",
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                },
            )
            val prompt = """
                Analyze this race course elevation profile / aid-station map or nutrition gel wrapper.
                Runner notes: "${runnerNotes.take(400)}"
                Return strict JSON with fields:
                {
                  "courseTitle": string,
                  "distanceMeters": number,
                  "elevationSamplesMeters": [number],
                  "recommendedEarlyDeltaSecPerKm": number,
                  "recommendedMidDeltaSecPerKm": number,
                  "recommendedLateDeltaSecPerKm": number,
                  "carbGramsPerHour": integer,
                  "fluidMlPerHour": integer,
                  "sodiumMgPerHour": integer,
                  "gelProductSummary": string,
                  "aidStations": [
                    {"kmMarker": number, "name": string, "gradePercent": number, "recommendedPaceNote": string}
                  ]
                }
            """.trimIndent()

            val payload = content(role = "user") {
                inlineData(bytes = documentBytes, mimeType = mimeType)
                text(prompt)
            }
            val responseText = model.generateContent(payload).text.orEmpty()
            json.decodeFromString<AiCourseFuelAnalysis>(responseText).copy(isOfflinePreview = false)
        }

        if (liveResult.isSuccess) {
            liveResult
        } else {
            Result.success(buildDeterministicPreview(runnerNotes))
        }
    }

    fun buildDeterministicPreview(notes: String): AiCourseFuelAnalysis {
        val isTrail = notes.contains("trail", ignoreCase = true) || notes.contains("50", ignoreCase = true)
        return if (isTrail) {
            AiCourseFuelAnalysis(
                courseTitle = "Alpine Ridge 50K (Gemini Preview)",
                distanceMeters = 50_000.0,
                elevationSamplesMeters = listOf(
                    260.0, 340.0, 480.0, 610.0, 740.0, 650.0, 520.0, 690.0, 860.0, 790.0,
                    610.0, 490.0, 390.0, 310.0, 270.0,
                ),
                recommendedEarlyDeltaSecPerKm = 12.0,
                recommendedMidDeltaSecPerKm = 2.0,
                recommendedLateDeltaSecPerKm = -10.0,
                carbGramsPerHour = 80,
                fluidMlPerHour = 650,
                sodiumMgPerHour = 700,
                gelProductSummary = "30g dual-source gel + 250mg Na tab every 22 min",
                aidStations = listOf(
                    AiAidStationMarker(10.0, "Pine Saddle Aid 1", 6.2, "Cap HR below Z3 on climb"),
                    AiAidStationMarker(24.5, "Summit Pass Aid 2", 8.4, "Take 2 gels + 500mL electrolyte"),
                    AiAidStationMarker(38.0, "Creek Drop Aid 3", -4.8, "Release stride on smooth descent"),
                ),
                isOfflinePreview = true,
            )
        } else {
            AiCourseFuelAnalysis(
                courseTitle = "City Fast-Flat Marathon (Gemini Preview)",
                distanceMeters = 42_195.0,
                elevationSamplesMeters = listOf(
                    42.0, 46.0, 55.0, 49.0, 44.0, 58.0, 64.0, 56.0, 48.0, 52.0, 61.0, 50.0, 43.0, 38.0,
                ),
                recommendedEarlyDeltaSecPerKm = 7.0,
                recommendedMidDeltaSecPerKm = 0.0,
                recommendedLateDeltaSecPerKm = -9.0,
                carbGramsPerHour = 80,
                fluidMlPerHour = 550,
                sodiumMgPerHour = 550,
                gelProductSummary = "25g isotonic gel + 75mg caffeine at 28km & 35km",
                aidStations = listOf(
                    AiAidStationMarker(10.0, "Riverfront Aid", 0.4, "Hold +7s/km conservation buffer"),
                    AiAidStationMarker(21.1, "Halfway Timing Mat", 0.8, "Lock steady marathon cruise effort"),
                    AiAidStationMarker(32.0, "Bridge Approach Aid", -0.6, "Begin progressive -9s/km kick"),
                ),
                isOfflinePreview = true,
            )
        }
    }
}
