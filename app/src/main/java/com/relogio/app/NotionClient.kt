package com.relogio.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.time.LocalDate
import java.util.Locale

data class AgendaItem(
    val id: String,
    val title: String,
    val date: LocalDate?,
    val done: Boolean,
    val isAssessment: Boolean,
)

data class Agenda(
    val today: LocalDate,
    /** Pages dated today. */
    val tasks: List<AgendaItem>,
    /** Pages tagged "avaliação" dated from today to today + 7 days. */
    val assessments: List<AgendaItem>,
)

class NotionException(message: String) : Exception(message)

private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
private val MARKS = Regex("\\p{Mn}+")
private val ASSESSMENT_PREFIX = "avaliac"
private val DONE_WORDS = setOf(
    "done", "feito", "feita", "concluido", "concluida", "completo", "completa",
    "terminado", "terminada", "realizado", "realizada", "yes", "sim"
)
private val TITLE_NAMES = listOf("name", "nome", "tarefa", "titulo", "title", "assunto", "descricao")
private val DATE_NAMES = listOf("data", "date", "dia", "quando", "prazo", "data de entrega", "due")
private val DONE_NAMES = listOf(
    "feito", "feita", "concluido", "concluida", "done", "completo", "completa",
    "terminado", "realizado", "status", "estado"
)

/** Lowercase text without accents, for matching property names and tags. */
fun norm(text: String): String =
    Normalizer.normalize(text.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(MARKS, "")

class NotionClient(private val http: OkHttpClient) {

    suspend fun fetchAgenda(settings: AppSettings, today: LocalDate = LocalDate.now()): Agenda =
        withContext(Dispatchers.IO) {
            val items = fetchAllItems(settings)
            val tasks = items
                .filter { it.date == today }
                .sortedWith(compareBy<AgendaItem> { it.done }.thenBy { it.title.lowercase(Locale.ROOT) })
            val lastDay = today.plusDays(7)
            val assessments = items
                .filter {
                    it.isAssessment && it.date != null &&
                        !it.date.isBefore(today) && !it.date.isAfter(lastDay)
                }
                .sortedWith(
                    compareBy<AgendaItem> { it.date }
                        .thenBy { it.done }
                        .thenBy { it.title.lowercase(Locale.ROOT) }
                )
            Agenda(today = today, tasks = tasks, assessments = assessments)
        }

    private fun fetchAllItems(settings: AppSettings): List<AgendaItem> {
        val url = "https://api.notion.com/v1/databases/${normalizeDatabaseId(settings.databaseId)}/query"
        val items = mutableListOf<AgendaItem>()
        var cursor: String? = null
        var pageCount = 0
        do {
            val payload = JSONObject().apply {
                put("page_size", 100)
                if (cursor != null) put("start_cursor", cursor)
            }
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer ${settings.notionToken.trim()}")
                .header("Notion-Version", "2022-06-28")
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()
            http.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw NotionException(notionErrorMessage(response.code, text))
                }
                val json = runCatching { JSONObject(text) }
                    .getOrElse { throw NotionException("Resposta inválida do Notion.") }
                val results = json.optJSONArray("results") ?: JSONArray()
                for (i in 0 until results.length()) {
                    val page = results.optJSONObject(i) ?: continue
                    parsePage(page, settings)?.let { items += it }
                }
                cursor = if (json.optBoolean("has_more", false)) {
                    json.optString("next_cursor").takeIf { it.isNotBlank() && it != "null" }
                } else {
                    null
                }
            }
            pageCount++
        } while (cursor != null && pageCount < 50)
        return items
    }

    private fun notionErrorMessage(code: Int, body: String): String {
        val apiMessage = runCatching { JSONObject(body).optString("message") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() && it != "null" }
        return when (code) {
            401 -> "Token do Notion inválido ou expirado."
            404 -> "Base de dados não encontrada. Confirma o ID e partilha a base com a integração."
            429 -> "O Notion pediu para esperar um pouco. Tenta outra vez."
            else -> apiMessage?.let { "Erro do Notion ($code): $it" } ?: "Erro do Notion ($code)."
        }
    }

    private fun parsePage(page: JSONObject, settings: AppSettings): AgendaItem? {
        if (page.optBoolean("archived", false) || page.optBoolean("in_trash", false)) return null
        val props = page.optJSONObject("properties") ?: return null
        val keys = props.keys().asSequence().toList()
        val allProps = keys.mapNotNull { props.optJSONObject(it) }

        val titleProp = findProp(props, keys, settings.titleProperty)
            ?: findPropByName(props, keys, TITLE_NAMES)
            ?: allProps.firstOrNull { it.optString("type") == "title" }
        val title = extractTitle(titleProp).ifBlank { "(sem título)" }

        val dateProp = findProp(props, keys, settings.dateProperty)
            ?: findPropByName(props, keys, DATE_NAMES)
            ?: allProps.firstOrNull { it.optString("type") == "date" }
        val date = extractDate(dateProp)

        val assessment = if (settings.tagProperty.isNotBlank()) {
            tagMatches(findProp(props, keys, settings.tagProperty))
        } else {
            allProps.any { tagMatches(it) }
        }

        val doneProp = findProp(props, keys, settings.doneProperty)
            ?: findPropByName(props, keys, DONE_NAMES)
        val done = extractDone(doneProp)

        return AgendaItem(
            id = page.optString("id"),
            title = title,
            date = date,
            done = done,
            isAssessment = assessment,
        )
    }

    private fun findProp(props: JSONObject, keys: List<String>, name: String): JSONObject? {
        if (name.isBlank()) return null
        val target = norm(name)
        val key = keys.firstOrNull { norm(it) == target } ?: return null
        return props.optJSONObject(key)
    }

    private fun findPropByName(props: JSONObject, keys: List<String>, names: List<String>): JSONObject? {
        for (name in names) {
            findProp(props, keys, name)?.let { return it }
        }
        return null
    }

    private fun extractTitle(prop: JSONObject?): String {
        if (prop == null || prop.optString("type") != "title") return ""
        val parts = prop.optJSONArray("title") ?: return ""
        val text = StringBuilder()
        for (i in 0 until parts.length()) {
            text.append(parts.optJSONObject(i)?.optString("plain_text").orEmpty())
        }
        return text.toString().trim()
    }

    private fun extractDate(prop: JSONObject?): LocalDate? {
        if (prop == null || prop.optString("type") != "date") return null
        val date = prop.optJSONObject("date") ?: return null
        val start = date.optString("start")
        if (start.isBlank() || start == "null") return null
        return runCatching { LocalDate.parse(start.take(10)) }.getOrNull()
    }

    private fun tagMatches(prop: JSONObject?): Boolean {
        if (prop == null) return false
        return when (prop.optString("type")) {
            "multi_select" -> {
                val options = prop.optJSONArray("multi_select") ?: JSONArray()
                (0 until options.length()).any { isAssessmentName(optionName(options.optJSONObject(it))) }
            }
            "select" -> isAssessmentName(optionName(prop.optJSONObject("select")))
            "status" -> isAssessmentName(optionName(prop.optJSONObject("status")))
            else -> false
        }
    }

    private fun isAssessmentName(name: String?): Boolean =
        name != null && name.startsWith(ASSESSMENT_PREFIX)

    private fun extractDone(prop: JSONObject?): Boolean {
        if (prop == null) return false
        return when (prop.optString("type")) {
            "checkbox" -> prop.optBoolean("checkbox", false)
            "status" -> optionName(prop.optJSONObject("status")) in DONE_WORDS
            "select" -> optionName(prop.optJSONObject("select")) in DONE_WORDS
            "multi_select" -> {
                val options = prop.optJSONArray("multi_select") ?: JSONArray()
                (0 until options.length()).any { optionName(options.optJSONObject(it)) in DONE_WORDS }
            }
            else -> false
        }
    }

    private fun optionName(option: JSONObject?): String? =
        option?.optString("name")?.takeIf { it.isNotBlank() && it != "null" }?.let { norm(it) }
}
