package com.example.xavier.domain.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Online Google Gemini AI Engine Provider using official REST API.
 */
class GeminiAiEngine(
    private val apiKeyProvider: () -> String,
    private val modelProvider: () -> String = { "gemini-2.0-flash" },
    private val client: OkHttpClient = OkHttpClient()
) : LocalAiEngine {

    private val _isModelLoaded = MutableStateFlow(true)
    override val isModelLoaded: StateFlow<Boolean> = _isModelLoaded.asStateFlow()

    override suspend fun loadModel(modelPath: String) {
        // No-op for cloud provider
    }

    override suspend fun generateResponse(prompt: String): String = withContext(Dispatchers.IO) {
        val apiKey = apiKeyProvider().trim()
        if (apiKey.isEmpty()) {
            throw IllegalStateException("Gemini API key missing. Enter key in Settings or switch to Local AI mode.")
        }

        val model = modelProvider().trim().ifEmpty { "gemini-2.0-flash" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        val jsonPayload = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", prompt) })
                    })
                })
            })
        }

        val requestBody = jsonPayload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        try {
            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                val errorMsg = try {
                    JSONObject(responseBody).optJSONObject("error")?.optString("message")
                        ?: "HTTP ${response.code}"
                } catch (e: Exception) {
                    "HTTP ${response.code}"
                }
                throw IOException("Gemini API Error [$errorMsg]")
            }

            val jsonResponse = JSONObject(responseBody)
            val textCandidate = jsonResponse
                .optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")

            textCandidate ?: "No response content returned from Gemini."
        } catch (e: Exception) {
            throw IOException("Gemini Cloud Connection Failed: ${e.message}", e)
        }
    }

    override fun streamResponse(prompt: String): Flow<String> = flow {
        val fullText = generateResponse(prompt)
        val words = fullText.split(" ")
        for (word in words) {
            delay(60)
            emit("$word ")
        }
    }
}
