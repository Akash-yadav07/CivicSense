package com.civicsense.app.data.remote

import android.util.Base64
import com.civicsense.app.data.IssueCategory
import com.civicsense.app.domain.AiAnalysis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL


class GeminiService(private val apiKey: String, private val model: String) {

    val isConfigured: Boolean get() = apiKey.isNotBlank()

    private val fallbackModels = listOf("gemini-2.5-flash", "gemini-3.5-flash-lite", "gemini-3.5-flash")

    suspend fun analyze(jpeg: ByteArray): AiAnalysis = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext AiAnalysis.unavailable("AI key not configured - please choose the category manually.")

        val body = buildBody(jpeg)
        val tried = mutableSetOf<String>()
        var lastError = "AI service unavailable"

        suspend fun attempt(m: String): AiAnalysis? {
            if (!tried.add(m)) return null
            for (n in 1..3) {
                val (code, text) = post(m, body)
                if (code in 200..299) return parse(text)
                lastError = "HTTP $code from $m: ${errorMessage(text)}"
                if (code == 503 || code == 429 || code == 500) delay(1000L * n) else break
            }
            return null
        }

        for (m in listOf(model) + fallbackModels) {
            val result = attempt(m)
            if (result != null) return@withContext result
        }
        for (m in availableFlashModels()) {
            val result = attempt(m)
            if (result != null) return@withContext result
        }
        throw IOException(lastError)
    }

    private fun buildBody(jpeg: ByteArray): JSONObject = JSONObject().apply {
        put("contents", JSONArray().put(JSONObject().apply {
            put("parts", JSONArray()
                .put(JSONObject().put("text", PROMPT))
                .put(JSONObject().put("inline_data", JSONObject().apply {
                    put("mime_type", "image/jpeg")
                    put("data", Base64.encodeToString(jpeg, Base64.NO_WRAP))
                })))
        }))
        put("generationConfig", JSONObject().apply {
            put("temperature", 0.1)
            put("responseMimeType", "application/json")
        })
    }

    private fun post(modelName: String, body: JSONObject): Pair<Int, String> {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            return code to (stream?.bufferedReader()?.use { it.readText() }.orEmpty())
        } catch (e: IOException) {
            return -1 to (e.localizedMessage ?: "network error")
        } finally {
            conn.disconnect()
        }
    }

    /** Asks Google which models this key can use and keeps text/vision Flash models. */
    private fun availableFlashModels(): List<String> = try {
        val conn = (URL("https://generativelanguage.googleapis.com/v1beta/models?pageSize=100")
            .openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            if (conn.responseCode !in 200..299) emptyList() else {
                val models = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).getJSONArray("models")
                val skip = listOf("image", "tts", "live", "audio", "embedding", "omni", "robotics", "transcribe", "translate", "imagen")
                val names = mutableListOf<String>()
                for (i in 0 until models.length()) {
                    val m = models.getJSONObject(i)
                    val name = m.optString("name").removePrefix("models/")
                    val methods = m.optJSONArray("supportedGenerationMethods")?.toString().orEmpty()
                    if (name.contains("flash") && methods.contains("generateContent") && skip.none { name.contains(it) }) {
                        names.add(name)
                    }
                }
                names.take(4)
            }
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun errorMessage(text: String): String = try {
        JSONObject(text).getJSONObject("error").optString("message").take(160)
    } catch (e: Exception) {
        text.take(120)
    }

    private fun parse(response: String): AiAnalysis {
        val parts = JSONObject(response).getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
        val clean = sb.toString().trim()
            .removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val json = JSONObject(clean)

        val category = IssueCategory.from(json.optString("category").uppercase())
        val civic = json.optBoolean("is_civic_issue", false) && category != null
        return AiAnalysis(
            isCivicIssue = civic,
            category = category,
            confidence = json.optDouble("confidence", 0.0).coerceIn(0.0, 1.0),
            severity = json.optInt("severity", 3).coerceIn(1, 5),
            locationImportance = json.optInt("location_importance", 1).coerceIn(1, 5),
            summary = json.optString("summary", ""),
            rejectReason = json.optString("reason_if_rejected", "")
        )
    }

    private companion object {
        const val PROMPT = """You are a civic-issue triage assistant for a city complaint app.
Look at the photo and decide whether it shows a public civic problem that citizens report to municipal authorities.
Supported categories: GARBAGE (garbage/waste pile), POTHOLE (pothole/damaged road), STREETLIGHT (broken/non-working streetlight),
WATERLOGGING (waterlogging, flooded road, blocked/overflowing drain), FALLEN_TREE (fallen tree or branches blocking public space),
INFRASTRUCTURE (damaged public infrastructure: broken bench, footpath, signboard, wall, bridge, etc.).
Selfies, people, pets, indoor scenes, screenshots, memes or anything unrelated are NOT civic issues (category NONE).
Respond with JSON only, no markdown, with exactly these keys:
{"is_civic_issue": boolean,
 "category": "GARBAGE|POTHOLE|STREETLIGHT|WATERLOGGING|FALLEN_TREE|INFRASTRUCTURE|NONE",
 "confidence": number between 0 and 1 (your confidence in this overall judgement),
 "severity": integer 1-5 (5 = dangerous or very large, 1 = minor),
 "location_importance": integer 1-5 (5 if visibly near a school, hospital, main road, market or crowded area; 1 if nothing indicates this),
 "summary": "one sentence, max 25 words, describing what is visible",
 "reason_if_rejected": "short reason if not a civic issue, else empty string"}"""
    }
}