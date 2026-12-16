package com.relogio.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.time.LocalDate

/**
 * Reads the public Duolingo profile. The endpoint is not official, so every failure
 * returns null and the app keeps the last known state.
 */
class DuolingoClient(private val http: OkHttpClient) {

    /** true = lesson done on [today], false = not done yet, null = could not check. */
    suspend fun practicedToday(username: String, today: LocalDate = LocalDate.now()): Boolean? =
        withContext(Dispatchers.IO) {
            val user = username.trim().trimStart('@')
            if (user.isBlank()) return@withContext null
            val url = "https://www.duolingo.com/2017-06-30/users?username=" +
                URLEncoder.encode(user, "UTF-8")
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Android) Relogio/1.0")
                .header("Accept", "application/json")
                .get()
                .build()
            runCatching {
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val text = response.body?.string().orEmpty()
                    val users = JSONObject(text).optJSONArray("users") ?: return@use null
                    val profile = users.optJSONObject(0) ?: return@use null
                    val endDate = profile.optJSONObject("streakData")
                        ?.optJSONObject("currentStreak")
                        ?.optString("endDate")
                        ?.take(10)
                    endDate == today.toString()
                }
            }.getOrNull()
        }
}
