package com.example.aiautoreply

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

object GeminiHelper {
    private val client = OkHttpClient()

    suspend fun generateReply(apiKey: String, systemPrompt: String, incomingMessage: String): String? {
        return withContext(Dispatchers.IO) {
            try {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
                val finalPrompt = "$systemPrompt\n\nIncoming message: \"$incomingMessage\"\nReply:"

                val textPart = JSONObject().put("text", finalPrompt)
                val partsArray = JSONArray().put(textPart)
                val contentObj = JSONObject().put("parts", partsArray)
                val contentsArray = JSONArray().put(contentObj)
                val requestBodyJson = JSONObject().put("contents", contentsArray)

                val body = requestBodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
                val request = Request.Builder().url(url).post(body).build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val responseString = response.body?.string() ?: return@withContext null
                    val jsonResponse = JSONObject(responseString)
                    val candidates = jsonResponse.getJSONArray("candidates")
                    val content = candidates.getJSONObject(0).getJSONObject("content")
                    val parts = content.getJSONArray("parts")
                    parts.getJSONObject(0).getString("text").trim()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }
}
