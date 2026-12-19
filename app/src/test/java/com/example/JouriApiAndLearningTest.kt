package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ApiKeyRepository
import com.example.data.GeminiService
import com.example.data.JouriActionParser
import com.example.data.JouriLearningEngine
import com.example.data.JouriMemoryProfile
import com.example.data.JouriStructuredAction
import com.example.data.OfflineJouriEngine
import com.example.viewmodel.CyclePhaseInfo
import com.example.data.PregnancyEntity
import com.example.data.SleepLog
import com.example.data.SymptomLog
import com.example.data.WaterLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JouriApiAndLearningTest {

    @Test
    fun deprecatedOrInvalidModelsMigrateToGemini25Flash() {
        assertEquals("gemini-2.5-flash", ApiKeyRepository.sanitizeModelName(null))
        assertEquals("gemini-2.5-flash", ApiKeyRepository.sanitizeModelName(""))
        assertEquals("gemini-2.5-flash", ApiKeyRepository.sanitizeModelName("gemini-3.5-flash"))
        assertEquals("gemini-2.5-flash", ApiKeyRepository.sanitizeModelName("gemini-3.0-flash"))
        assertEquals("gemini-2.5-flash", ApiKeyRepository.sanitizeModelName("gemini-pro"))
        assertEquals("gemini-2.5-pro", ApiKeyRepository.sanitizeModelName("GEMINI-2.5-PRO"))
        assertEquals("gemini-2.5-flash-lite", ApiKeyRepository.sanitizeModelName("gemini-2.5-flash-lite"))
    }

    @Test
    fun fallbackModelChainDeduplicatesAndStartsWithPreferredModel() {
        val chainFromDefault = GeminiService.buildFallbackModelChain("gemini-3.5-flash")
        assertEquals(listOf("gemini-2.5-flash", "gemini-2.0-flash"), chainFromDefault)

        val chainFromPro = GeminiService.buildFallbackModelChain("gemini-2.5-pro")
        assertEquals(listOf("gemini-2.5-pro", "gemini-2.5-flash", "gemini-2.0-flash"), chainFromPro)
    }

    @Test
    fun sseLineParsingExtractsDeltaTextCleanly() {
        val validLine = """data: {"candidates":[{"content":{"parts":[{"text":"أهلاً بكِ "}],"role":"model"}}]}"""
        assertEquals("أهلاً بكِ ", GeminiService.parseGeminiSseLine(validLine))

        assertNull(GeminiService.parseGeminiSseLine("data: [DONE]"))
        assertNull(GeminiService.parseGeminiSseLine(": keep-alive"))
        assertNull(GeminiService.parseGeminiSseLine("data: {malformed"))
    }

    @Test
    fun httpErrorMappingProvidesClearArabicDiagnostics() {
        assertTrue(GeminiService.mapHttpErrorToArabic(401, null).contains("مفتاح Gemini API"))
        assertTrue(GeminiService.mapHttpErrorToArabic(404, null).contains("gemini-2.5-flash"))
        assertTrue(GeminiService.mapHttpErrorToArabic(429, null).contains("الحد المجاني"))
    }

    @Test
    fun learningEngineDiscoversHydrationHeadacheCorrelationAndEvolvesGeneration() {
        val now = 1_780_000_000_000L
        val dayMs = 24L * 3600 * 1000L

        val waterLogs = listOf(
            WaterLog(date = now - (2 * dayMs), amountMl = 750),
            WaterLog(date = now - dayMs, amountMl = 800)
        )
        val symptomLogs = listOf(
            SymptomLog(date = now - (2 * dayMs), symptom = "صداع شديد", severity = 7),
            SymptomLog(date = now - dayMs, symptom = "صداع وإرهاق", severity = 6)
        )
        val sleepLogs = listOf(
            SleepLog(date = now - (2 * dayMs), startTime = now - (2 * dayMs), endTime = now - (2 * dayMs) + (5L * 3600 * 1000L), qualityScore = 60),
            SleepLog(date = now - dayMs, startTime = now - dayMs, endTime = now - dayMs + (5L * 3600 * 1000L), qualityScore = 55)
        )

        val prev = JouriMemoryProfile()
        val evolved = JouriLearningEngine.analyzeAndEvolve(
            previous = prev,
            pregnancy = PregnancyEntity(id = 1, motherName = "سارة", isPregnant = true),
            waterLogs = waterLogs,
            symptomLogs = symptomLogs,
            sleepLogs = sleepLogs,
            nutritionLogs = emptyList(),
            medAdherenceLogs = emptyList(),
            bpLogs = emptyList(),
            stepLogs = emptyList(),
            babyProfiles = emptyList(),
            babyVaccinations = emptyList(),
            babyGrowthLogs = emptyList(),
            cravingLogs = emptyList(),
            nowMillis = now
        )

        assertEquals(1, evolved.learningGeneration)
        assertEquals(6, evolved.totalAnalyzedRecords)
        assertTrue(evolved.discoveredPatterns.any { it.contains("الماء") && it.contains("الصداع") })
        assertTrue(evolved.discoveredPatterns.any { it.contains("نوم") })

        // Re-running with same record count preserves generation
        val unchanged = JouriLearningEngine.analyzeAndEvolve(
            previous = evolved,
            pregnancy = PregnancyEntity(id = 1, motherName = "سارة", isPregnant = true),
            waterLogs = waterLogs,
            symptomLogs = symptomLogs,
            sleepLogs = sleepLogs,
            nutritionLogs = emptyList(),
            medAdherenceLogs = emptyList(),
            bpLogs = emptyList(),
            stepLogs = emptyList(),
            babyProfiles = emptyList(),
            babyVaccinations = emptyList(),
            babyGrowthLogs = emptyList(),
            cravingLogs = emptyList(),
            nowMillis = now + 60_000L
        )
        assertEquals(1, unchanged.learningGeneration)
    }

    @Test
    fun learningProfileRoundTripsThroughSharedPreferencesAndFeedsOfflineJouri() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val profile = JouriMemoryProfile(
            learningGeneration = 4,
            totalAnalyzedRecords = 22,
            avgWaterMl7d = 1950,
            hydrationCompliancePct = 78,
            avgSleepHours7d = 7.4,
            medAdherencePct = 92,
            avgSteps7d = 5400,
            dominantSymptoms = listOf("إرهاق خفيف"),
            discoveredPatterns = listOf("التزامكِ بالفيتامينات ممتاز هذا الأسبوع 💊🌟"),
            nextFocusTip = "واصلي شرب الماء بانتظام 💧",
            cloudAdaptiveAdvice = "استمري على وجبة صباحية غنية بالحديد."
        )

        kotlinx.coroutines.runBlocking {
            JouriLearningEngine.saveProfileAsync(context, profile)
        }
        val restored = kotlinx.coroutines.runBlocking {
            JouriLearningEngine.loadProfileAsync(context)
        }
        assertEquals(4, restored.learningGeneration)
        assertEquals(22, restored.totalAnalyzedRecords)
        assertEquals("واصلي شرب الماء بانتظام 💧", restored.nextFocusTip)
        assertEquals("استمري على وجبة صباحية غنية بالحديد.", restored.cloudAdaptiveAdvice)

        val offlineReply = OfflineJouriEngine.getResponse(
            userInput = "ملخصي وتطور بياناتي اليوم",
            motherName = "سارة",
            phaseInfo = CyclePhaseInfo("Follicular", "النمو", 5, 0.4f, "رعاية", false),
            pregnancyState = null,
            todayWaterLogged = 1000,
            companionName = "جوري",
            memoryProfile = restored
        )
        assertTrue(offlineReply.isSpecificMatch)
        assertTrue(offlineReply.replyText.contains("#4"))
        assertTrue(offlineReply.replyText.contains("الالتزام"))
    }

    @Test
    fun cloudDistillationRespectsConsentAndRateLimit() {
        val prev = JouriMemoryProfile(
            learningGeneration = 2,
            totalAnalyzedRecords = 10,
            discoveredPatterns = listOf("نمط 1"),
            cloudAdaptiveAdvice = "نصيحة سابقة",
            lastCloudSynthesisAtMillis = 1_000_000L
        )
        val next = prev.copy(totalAnalyzedRecords = 14)

        assertFalse(
            JouriLearningEngine.shouldRunCloudDistillation(
                previous = prev,
                evolved = next,
                hasUsableApiKey = true,
                hasCloudConsent = false,
                isNetworkAvailable = true,
                nowMillis = 100_000_000L
            )
        )
        assertFalse(
            JouriLearningEngine.shouldRunCloudDistillation(
                previous = prev,
                evolved = next,
                hasUsableApiKey = true,
                hasCloudConsent = true,
                isNetworkAvailable = true,
                nowMillis = 1_000_000L + 3_600_000L // Only 1h elapsed
            )
        )
        assertTrue(
            JouriLearningEngine.shouldRunCloudDistillation(
                previous = prev,
                evolved = next,
                hasUsableApiKey = true,
                hasCloudConsent = true,
                isNetworkAvailable = true,
                nowMillis = 1_000_000L + (13L * 3_600_000L) // >12h & >=3 new records
            )
        )
    }

    @Test
    fun structuredActionParserExtractsValidActionsAndStripsFromDisplay() {
        val raw = """
            قمتُ بمتابعة قراءتكِ يا عزيزتي، ضغطكِ ممتاز ومستقر! 🌸
            [ACTION:{"type":"bp","systolic":118,"diastolic":76,"pulse":74}]
            [ACTION:{"type":"water","ml":300}]
            [ACTION:{malformed_json}]
        """.trimIndent()

        val parsed = JouriActionParser.extractAndStrip(raw)
        assertFalse(parsed.displayText.contains("[ACTION"))
        assertTrue(parsed.displayText.contains("ضغطكِ ممتاز"))
        assertEquals(2, parsed.actions.size)
        val bp = parsed.actions[0] as JouriStructuredAction.AddBloodPressure
        assertEquals(118, bp.systolic)
        assertEquals(76, bp.diastolic)
        val water = parsed.actions[1] as JouriStructuredAction.AddWater
        assertEquals(300, water.amountMl)

        val preview = JouriActionParser.sanitizeStreamingPreview("ممتاز يا روحي [ACTION:{\"type\":\"meal\"")
        assertEquals("ممتاز يا روحي", preview)
    }

    @Test
    fun visionPayloadAttachesInlineImageDataCorrectly() {
        val payload = GeminiService.buildRequestPayload(
            prompt = "حللي هذه الوجبة",
            systemInstruction = "أنتِ جوري",
            history = emptyList(),
            inlineImageBase64 = "FAKE_BASE64_IMAGE",
            inlineImageMimeType = "image/jpeg"
        )
        val contents = payload.getJSONArray("contents")
        val parts = contents.getJSONObject(0).getJSONArray("parts")
        assertEquals(2, parts.length())
        assertEquals("حللي هذه الوجبة", parts.getJSONObject(0).getString("text"))
        val inlineData = parts.getJSONObject(1).getJSONObject("inlineData")
        assertEquals("image/jpeg", inlineData.getString("mimeType"))
        assertEquals("FAKE_BASE64_IMAGE", inlineData.getString("data"))
    }

    @Test
    fun learningEngineGeneratesAdaptiveNotifHintAndDoctorPrepBullets() {
        val now = 1_780_000_000_000L
        val dayMs = 24L * 3600 * 1000L

        val evolved = JouriLearningEngine.analyzeAndEvolve(
            previous = JouriMemoryProfile(),
            pregnancy = PregnancyEntity(id = 1, motherName = "سارة", isPregnant = true),
            waterLogs = listOf(WaterLog(date = now - dayMs, amountMl = 700)),
            symptomLogs = listOf(SymptomLog(date = now - dayMs, symptom = "تعب عام", severity = 6)),
            sleepLogs = emptyList(),
            nutritionLogs = emptyList(),
            medAdherenceLogs = emptyList(),
            bpLogs = emptyList(),
            stepLogs = emptyList(),
            babyProfiles = emptyList(),
            babyVaccinations = emptyList(),
            babyGrowthLogs = emptyList(),
            cravingLogs = emptyList(),
            nowMillis = now
        )

        assertTrue(evolved.shouldBoostWaterReminders)
        assertNotNull(evolved.suggestedNotificationTuning)
        assertTrue(evolved.doctorVisitPrepBullets.isNotEmpty())

        val offlinePrep = OfflineJouriEngine.getResponse(
            userInput = "جهزي لي أسئلة للطبيبة",
            motherName = "سارة",
            phaseInfo = CyclePhaseInfo("Follicular", "النمو", 5, 0.4f, "رعاية", false),
            pregnancyState = null,
            todayWaterLogged = 700,
            companionName = "جوري",
            memoryProfile = evolved
        )
        assertTrue(offlinePrep.isSpecificMatch)
        assertTrue(offlinePrep.replyText.contains("تعب عام"))
    }
}
