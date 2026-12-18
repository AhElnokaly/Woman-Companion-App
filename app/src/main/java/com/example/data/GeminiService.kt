package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

sealed class GeminiStreamEvent {
    data class Chunk(val delta: String) : GeminiStreamEvent()
    data class Completed(val fullText: String, val modelUsed: String) : GeminiStreamEvent()
    data class Error(val arabicReason: String, val httpCode: Int = 0) : GeminiStreamEvent()
}

object GeminiService {
    private const val TAG = "GeminiService"

    private var apiKeyRepository: ApiKeyRepository? = null

    fun init(context: Context) {
        apiKeyRepository = ApiKeyRepository(context.applicationContext)
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .connectionPool(ConnectionPool(4, 3, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .build()

    private suspend fun resolveEffectiveApiKey(): String {
        val saved = apiKeyRepository?.getKey()?.trim().orEmpty()
        if (saved.isNotBlank() && saved != "MY_GEMINI_API_KEY") {
            return saved
        }
        val buildKey = BuildConfig.GEMINI_API_KEY.trim()
        return if (buildKey.isNotBlank() && buildKey != "MY_GEMINI_API_KEY") buildKey else ""
    }

    suspend fun hasUsableApiKey(): Boolean = resolveEffectiveApiKey().isNotBlank()

    internal fun buildFallbackModelChain(primaryModel: String): List<String> {
        val normalizedPrimary = ApiKeyRepository.sanitizeModelName(primaryModel)
        return listOf(normalizedPrimary, "gemini-2.5-flash", "gemini-2.0-flash").distinct()
    }

    internal fun buildRequestPayload(
        prompt: String,
        systemInstruction: String?,
        history: List<Pair<String, String>>,
        maxOutputTokens: Int = 1024,
        temperature: Double = 0.65,
        inlineImageBase64: String? = null,
        inlineImageMimeType: String = "image/jpeg"
    ): JSONObject {
        val root = JSONObject()
        val contentsArray = JSONArray()

        for (turn in history) {
            if (turn.first.isNotBlank()) {
                contentsArray.put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", turn.first)))
                    }
                )
            }
            if (turn.second.isNotBlank()) {
                contentsArray.put(
                    JSONObject().apply {
                        put("role", "model")
                        put("parts", JSONArray().put(JSONObject().put("text", turn.second)))
                    }
                )
            }
        }

        val currentUserParts = JSONArray().apply {
            put(JSONObject().put("text", prompt))
            if (!inlineImageBase64.isNullOrBlank()) {
                put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject().apply {
                            put("mimeType", inlineImageMimeType)
                            put("data", inlineImageBase64)
                        }
                    )
                )
            }
        }
        contentsArray.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", currentUserParts)
            }
        )
        root.put("contents", contentsArray)

        if (!systemInstruction.isNullOrBlank()) {
            root.put(
                "systemInstruction",
                JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
                }
            )
        }

        root.put(
            "generationConfig",
            JSONObject().apply {
                put("temperature", temperature)
                put("maxOutputTokens", maxOutputTokens)
            }
        )

        return root
    }

    internal fun parseGeminiSseLine(rawLine: String): String? {
        val line = rawLine.trim()
        if (!line.startsWith("data:")) return null
        val jsonPart = line.removePrefix("data:").trim()
        if (jsonPart.isEmpty() || jsonPart == "[DONE]") return null
        return extractTextFromCandidateJson(jsonPart)
    }

    internal fun extractTextFromCandidateJson(jsonBody: String): String? {
        return try {
            val responseJson = JSONObject(jsonBody)
            val candidates = responseJson.optJSONArray("candidates") ?: return null
            if (candidates.length() == 0) return null
            val content = candidates.getJSONObject(0).optJSONObject("content") ?: return null
            val parts = content.optJSONArray("parts") ?: return null
            if (parts.length() == 0) return null
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val t = parts.getJSONObject(i).optString("text", "")
                if (t.isNotEmpty()) sb.append(t)
            }
            sb.toString().takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    internal fun mapHttpErrorToArabic(code: Int, rawBody: String?): String {
        val serverMsg = if (!rawBody.isNullOrBlank()) {
            try {
                JSONObject(rawBody).optJSONObject("error")?.optString("message")
            } catch (_: Exception) {
                null
            }
        } else null

        return when (code) {
            400 -> "طلب غير صالح أو اسم موديل غير متاح (${serverMsg ?: "400"})."
            401, 403 -> "مفتاح Gemini API غير صالح أو منتهي الصلاحية. تحققي منه في الإعدادات."
            404 -> "الموديل المطلوب غير موجود. جربي اختيار gemini-2.5-flash."
            429 -> "تم تجاوز الحد المجاني مؤقتاً (Rate Limit). أعيدي المحاولة بعد قليل."
            in 500..599 -> "خدمة Gemini مزدحمة مؤقتاً ($code)."
            else -> serverMsg ?: "خطأ في الخادم (رمز $code)"
        }
    }

    fun streamGenerateContent(
        prompt: String,
        systemInstruction: String? = null,
        history: List<Pair<String, String>> = emptyList()
    ): Flow<GeminiStreamEvent> = streamGenerateContentInternal(
        prompt = prompt,
        systemInstruction = systemInstruction,
        history = history,
        inlineImageBase64 = null
    )

    fun streamGenerateContentWithImage(
        prompt: String,
        imageBase64: String,
        mimeType: String = "image/jpeg",
        systemInstruction: String? = null,
        history: List<Pair<String, String>> = emptyList()
    ): Flow<GeminiStreamEvent> = streamGenerateContentInternal(
        prompt = prompt,
        systemInstruction = systemInstruction,
        history = history,
        inlineImageBase64 = imageBase64,
        inlineImageMimeType = mimeType
    )

    suspend fun compressImageUriToBase64(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 1024
    ): String? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxSide / sampleSize > maxDimensionPx) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            bitmap.recycle()
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to compress selected image", e)
            null
        }
    }

    private fun streamGenerateContentInternal(
        prompt: String,
        systemInstruction: String?,
        history: List<Pair<String, String>>,
        inlineImageBase64: String?,
        inlineImageMimeType: String = "image/jpeg"
    ): Flow<GeminiStreamEvent> = flow {
        val apiKey = resolveEffectiveApiKey()
        if (apiKey.isBlank()) {
            emit(GeminiStreamEvent.Error("لم يتم إعداد مفتاح Gemini API بعد.", 0))
            return@flow
        }

        val baseUrl = ApiKeyRepository.sanitizeBaseUrl(
            apiKeyRepository?.getBaseUrl() ?: ApiKeyRepository.DEFAULT_BASE_URL
        )
        val primaryModel = apiKeyRepository?.getModelName() ?: ApiKeyRepository.DEFAULT_MODEL
        val modelChain = buildFallbackModelChain(primaryModel)
        val payloadStr = buildRequestPayload(
            prompt = prompt,
            systemInstruction = systemInstruction,
            history = history,
            inlineImageBase64 = inlineImageBase64,
            inlineImageMimeType = inlineImageMimeType
        ).toString()
        val mediaType = "application/json; charset=utf-8".toMediaType()

        var lastErrorMsg = "تعذر الاتصال بخدمة الذكاء الاصطناعي."
        var lastErrorCode = 0

        for (modelName in modelChain) {
            val url = "${baseUrl}v1beta/models/$modelName:streamGenerateContent?alt=sse"
            val request = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey)
                .addHeader("Accept", "text/event-stream")
                .post(payloadStr.toRequestBody(mediaType))
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val errBody = response.body?.string()
                        lastErrorCode = response.code
                        lastErrorMsg = mapHttpErrorToArabic(response.code, errBody)
                        Log.w(TAG, "Stream failed on $modelName (${response.code}): $errBody")
                        // Retry next fallback model only on 404/400/503/429
                        if (response.code in listOf(400, 404, 429, 500, 503)) {
                            return@use
                        } else {
                            emit(GeminiStreamEvent.Error(lastErrorMsg, lastErrorCode))
                            return@flow
                        }
                    }

                    val bodyStream = response.body?.byteStream()
                    if (bodyStream == null) {
                        lastErrorMsg = "استجابة فارغة من الخادم."
                        return@use
                    }

                    val fullReply = StringBuilder()
                    BufferedReader(InputStreamReader(bodyStream, Charsets.UTF_8)).use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            val chunk = parseGeminiSseLine(line ?: "")
                            if (!chunk.isNullOrEmpty()) {
                                fullReply.append(chunk)
                                emit(GeminiStreamEvent.Chunk(chunk))
                            }
                        }
                    }

                    val finalResult = fullReply.toString().trim()
                    if (finalResult.isNotEmpty()) {
                        emit(GeminiStreamEvent.Completed(finalResult, modelName))
                        return@flow
                    } else {
                        lastErrorMsg = "لم يُرجع الذكاء الاصطناعي نصاً."
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Stream exception on $modelName", e)
                lastErrorMsg = "تعذر الاتصال بالإنترنت: ${e.localizedMessage ?: "انتهت مهلة الاتصال"}"
            }
        }

        emit(GeminiStreamEvent.Error(lastErrorMsg, lastErrorCode))
    }.flowOn(Dispatchers.IO)

    suspend fun generateContentStrict(
        prompt: String,
        systemInstruction: String? = null,
        history: List<Pair<String, String>> = emptyList(),
        maxOutputTokens: Int = 1024
    ): Pair<String?, String?> = withContext(Dispatchers.IO) {
        val apiKey = resolveEffectiveApiKey()
        if (apiKey.isBlank()) {
            return@withContext null to "لم يتم إعداد مفتاح Gemini API."
        }

        val baseUrl = ApiKeyRepository.sanitizeBaseUrl(
            apiKeyRepository?.getBaseUrl() ?: ApiKeyRepository.DEFAULT_BASE_URL
        )
        val primaryModel = apiKeyRepository?.getModelName() ?: ApiKeyRepository.DEFAULT_MODEL
        val modelChain = buildFallbackModelChain(primaryModel)
        val payloadStr = buildRequestPayload(prompt, systemInstruction, history, maxOutputTokens).toString()
        val mediaType = "application/json; charset=utf-8".toMediaType()

        var lastError = "تعذر الاتصال بـ Gemini."
        for (modelName in modelChain) {
            val url = "${baseUrl}v1beta/models/$modelName:generateContent"
            val request = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey)
                .post(payloadStr.toRequestBody(mediaType))
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val bodyString = response.body?.string()
                    if (response.isSuccessful && bodyString != null) {
                        val extracted = extractTextFromCandidateJson(bodyString)
                        if (!extracted.isNullOrBlank()) {
                            return@withContext extracted.trim() to null
                        }
                    } else {
                        lastError = mapHttpErrorToArabic(response.code, bodyString)
                        if (response.code !in listOf(400, 404, 429, 500, 503)) {
                            return@withContext null to lastError
                        }
                    }
                }
            } catch (e: Exception) {
                lastError = "خطأ اتصال: ${e.localizedMessage ?: "انتهت المهلة"}"
            }
        }
        null to lastError
    }

    suspend fun generateContent(
        prompt: String,
        systemInstruction: String? = null,
        history: List<Pair<String, String>> = emptyList()
    ): String = withContext(Dispatchers.IO) {
        val (text, _) = generateContentStrict(prompt, systemInstruction, history)
        if (!text.isNullOrBlank()) {
            return@withContext text
        }
        val defaultPhase = com.example.viewmodel.CyclePhaseInfo("Follicular", "الطور الجريبي 🌸", 5, 0.5f, "")
        OfflineJouriEngine.getResponse(
            userInput = prompt,
            motherName = null,
            phaseInfo = defaultPhase,
            pregnancyState = null,
            todayWaterLogged = 0
        ).replyText
    }

    suspend fun testApiKey(
        key: String,
        customBaseUrl: String? = null,
        customModel: String? = null
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val targetKey = if (key.isNotBlank() && key != "MY_GEMINI_API_KEY") key.trim() else resolveEffectiveApiKey()
        if (targetKey.isBlank()) {
            return@withContext Pair(false, "مفتاح الـ API فارغ.")
        }
        val rawBaseUrl = customBaseUrl ?: apiKeyRepository?.getBaseUrl() ?: ApiKeyRepository.DEFAULT_BASE_URL
        val modelName = ApiKeyRepository.sanitizeModelName(
            customModel ?: apiKeyRepository?.getModelName() ?: ApiKeyRepository.DEFAULT_MODEL
        )
        val baseUrl = ApiKeyRepository.sanitizeBaseUrl(rawBaseUrl)

        val url = "${baseUrl}v1beta/models/$modelName:generateContent"
        val mediaType = "application/json; charset=utf-8".toMediaType()
        try {
            val payload = buildRequestPayload(
                prompt = "Say OK",
                systemInstruction = null,
                history = emptyList(),
                maxOutputTokens = 16,
                temperature = 0.0
            ).toString()

            val request = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", targetKey)
                .post(payload.toRequestBody(mediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string()
                if (response.isSuccessful) {
                    return@withContext Pair(true, "تم الاتصال بنجاح باستخدام $modelName ✓")
                } else {
                    return@withContext Pair(false, mapHttpErrorToArabic(response.code, bodyString))
                }
            }
        } catch (e: Exception) {
            return@withContext Pair(false, "خطأ في الاتصال بالإنترنت: ${e.localizedMessage ?: "لا يوجد اتصال"}")
        }
    }
}
