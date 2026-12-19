package com.example.data

import org.json.JSONObject

sealed class JouriStructuredAction {
    data class AddWater(val amountMl: Int) : JouriStructuredAction()
    data class AddBloodPressure(
        val systolic: Int,
        val diastolic: Int,
        val pulse: Int? = null,
        val notes: String? = null
    ) : JouriStructuredAction()
    data class AddSymptom(
        val name: String,
        val severity: Int = 5,
        val notes: String? = null
    ) : JouriStructuredAction()
    data class AddMeal(
        val mealType: String = "وجبة",
        val description: String,
        val calories: Int = 250,
        val ironMg: Double = 2.0,
        val calciumMg: Double = 60.0,
        val folateMcg: Double = 40.0
    ) : JouriStructuredAction()
    data class AddCraving(
        val item: String,
        val cravingType: String = "Sweet",
        val intensity: Int = 7
    ) : JouriStructuredAction()
    data class AddAppointment(
        val title: String,
        val hoursFromNow: Long = 24L,
        val doctor: String? = null,
        val notes: String? = null
    ) : JouriStructuredAction()
    data class AddBabyFeed(
        val feedType: String = "رضاعة طبيعية",
        val durationMinutes: Int? = null,
        val amountMl: Int? = null,
        val notes: String? = null
    ) : JouriStructuredAction()
    data class AddSteps(val steps: Int) : JouriStructuredAction()
    data class AddSleep(
        val durationHours: Double,
        val qualityScore: Int = 75,
        val notes: String? = null
    ) : JouriStructuredAction()
    data class MarkMedicationTaken(val medicationName: String) : JouriStructuredAction()
}

data class ParsedJouriReply(
    val displayText: String,
    val actions: List<JouriStructuredAction>
)

object JouriActionParser {
    private val actionRegex = Regex("\\[ACTION\\s*:\\s*(\\{.*?\\})\\s*\\]", RegexOption.DOT_MATCHES_ALL)
    private val legacyTagRegex = Regex("\\[DATA_UPDATE\\]")

    fun extractAndStrip(rawReply: String): ParsedJouriReply {
        val extracted = mutableListOf<JouriStructuredAction>()
        actionRegex.findAll(rawReply).forEach { match ->
            val jsonStr = match.groupValues.getOrNull(1).orEmpty()
            parseSingleJson(jsonStr)?.let { extracted.add(it) }
        }
        val cleaned = rawReply
            .replace(actionRegex, "")
            .replace(legacyTagRegex, "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
        return ParsedJouriReply(displayText = cleaned, actions = extracted)
    }

    /** Strips partial/complete action tags while streaming chunks so raw JSON never flickers on screen. */
    fun sanitizeStreamingPreview(partialText: String): String {
        val partialStart = partialText.indexOf("[ACTION")
        val withoutPartial = if (partialStart >= 0) partialText.substring(0, partialStart) else partialText
        return withoutPartial
            .replace(legacyTagRegex, "")
            .trimEnd()
    }

    private fun parseSingleJson(jsonStr: String): JouriStructuredAction? {
        return try {
            val obj = JSONObject(jsonStr)
            when (obj.optString("type").trim().lowercase()) {
                "water" -> {
                    val ml = obj.optInt("ml", 250).coerceIn(50, 2000)
                    JouriStructuredAction.AddWater(ml)
                }
                "bp", "blood_pressure" -> {
                    val sys = obj.optInt("systolic", -1)
                    val dia = obj.optInt("diastolic", -1)
                    if (sys in 60..260 && dia in 35..160) {
                        val pulse = if (obj.has("pulse")) obj.optInt("pulse").takeIf { it in 35..220 } else null
                        val notes = obj.optString("notes").takeIf { it.isNotBlank() }
                        JouriStructuredAction.AddBloodPressure(sys, dia, pulse, notes)
                    } else null
                }
                "symptom" -> {
                    val name = obj.optString("name").trim()
                    if (name.isNotBlank()) {
                        val sev = obj.optInt("severity", 5).coerceIn(1, 10)
                        val notes = obj.optString("notes").takeIf { it.isNotBlank() }
                        JouriStructuredAction.AddSymptom(name, sev, notes)
                    } else null
                }
                "meal", "nutrition", "food" -> {
                    val desc = obj.optString("description").ifBlank { obj.optString("name") }.trim()
                    if (desc.isNotBlank()) {
                        JouriStructuredAction.AddMeal(
                            mealType = obj.optString("mealType", "وجبة").ifBlank { "وجبة" },
                            description = desc,
                            calories = obj.optInt("calories", 250).coerceIn(10, 3000),
                            ironMg = obj.optDouble("iron", 2.0).coerceIn(0.0, 100.0),
                            calciumMg = obj.optDouble("calcium", 60.0).coerceIn(0.0, 2000.0),
                            folateMcg = obj.optDouble("folate", 40.0).coerceIn(0.0, 1500.0)
                        )
                    } else null
                }
                "craving" -> {
                    val item = obj.optString("item").ifBlank { obj.optString("name") }.trim()
                    if (item.isNotBlank()) {
                        JouriStructuredAction.AddCraving(
                            item = item,
                            cravingType = obj.optString("cravingType", "Sweet").ifBlank { "Sweet" },
                            intensity = obj.optInt("intensity", 7).coerceIn(1, 10)
                        )
                    } else null
                }
                "appointment", "visit" -> {
                    val title = obj.optString("title", "متابعة طبية").trim()
                    val hours = when {
                        obj.has("hoursFromNow") -> obj.optLong("hoursFromNow", 24L)
                        obj.has("daysFromNow") -> obj.optLong("daysFromNow", 1L) * 24L
                        else -> 24L
                    }.coerceIn(1L, 24L * 365L)
                    if (title.isNotBlank()) {
                        JouriStructuredAction.AddAppointment(
                            title = title,
                            hoursFromNow = hours,
                            doctor = obj.optString("doctor").takeIf { it.isNotBlank() },
                            notes = obj.optString("notes").takeIf { it.isNotBlank() }
                        )
                    } else null
                }
                "baby_feed", "baby_care" -> {
                    val feedType = obj.optString("feedType", "رضاعة طبيعية").ifBlank { "رضاعة طبيعية" }
                    val dur = if (obj.has("durationMinutes")) obj.optInt("durationMinutes").takeIf { it in 1..240 } else null
                    val ml = if (obj.has("amountMl")) obj.optInt("amountMl").takeIf { it in 5..500 } else null
                    val notes = obj.optString("notes").takeIf { it.isNotBlank() }
                    JouriStructuredAction.AddBabyFeed(feedType, dur, ml, notes)
                }
                "steps", "walk" -> {
                    val steps = obj.optInt("steps", obj.optInt("count", -1))
                    if (steps in 10..50000) JouriStructuredAction.AddSteps(steps) else null
                }
                "sleep" -> {
                    val hours = obj.optDouble("hours", obj.optDouble("durationHours", -1.0))
                    if (hours in 0.5..18.0) {
                        val quality = obj.optInt("quality", 75).coerceIn(10, 100)
                        val notes = obj.optString("notes").takeIf { it.isNotBlank() }
                        JouriStructuredAction.AddSleep(hours, quality, notes)
                    } else null
                }
                "medication_taken", "take_med", "med_taken" -> {
                    val name = obj.optString("name", obj.optString("medication")).trim()
                    if (name.isNotBlank()) JouriStructuredAction.MarkMedicationTaken(name) else null
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }
}
