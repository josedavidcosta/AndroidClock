package com.relogio.app

import android.content.Context
import android.content.SharedPreferences

data class AppSettings(
    val notionToken: String = "",
    val databaseId: String = "",
    val titleProperty: String = "",
    val dateProperty: String = "",
    val tagProperty: String = "",
    val doneProperty: String = "",
    val duolingoUser: String = "",
) {
    val notionReady: Boolean
        get() = notionToken.isNotBlank() && databaseId.isNotBlank()
}

private val DASHED_ID = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
private val PLAIN_ID = Regex("[0-9a-fA-F]{32}")

/** Accepts a raw ID, a dashed ID, or a full Notion link. Returns the 32 hex characters. */
fun normalizeDatabaseId(raw: String): String {
    val text = raw.trim()
    DASHED_ID.find(text)?.let { return it.value.replace("-", "") }
    PLAIN_ID.find(text)?.let { return it.value }
    return text.replace("-", "")
}

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("relogio_prefs", Context.MODE_PRIVATE)

    fun load(): AppSettings = AppSettings(
        notionToken = prefs.getString(KEY_TOKEN, "").orEmpty(),
        databaseId = prefs.getString(KEY_DB, "").orEmpty(),
        titleProperty = prefs.getString(KEY_TITLE_PROP, "").orEmpty(),
        dateProperty = prefs.getString(KEY_DATE_PROP, "").orEmpty(),
        tagProperty = prefs.getString(KEY_TAG_PROP, "").orEmpty(),
        doneProperty = prefs.getString(KEY_DONE_PROP, "").orEmpty(),
        duolingoUser = prefs.getString(KEY_DUO, "").orEmpty(),
    )

    /** Stores the settings and returns the cleaned values. */
    fun save(settings: AppSettings): AppSettings {
        val clean = settings.copy(
            notionToken = settings.notionToken.trim(),
            databaseId = normalizeDatabaseId(settings.databaseId),
            titleProperty = settings.titleProperty.trim(),
            dateProperty = settings.dateProperty.trim(),
            tagProperty = settings.tagProperty.trim(),
            doneProperty = settings.doneProperty.trim(),
            duolingoUser = settings.duolingoUser.trim().trimStart('@'),
        )
        prefs.edit()
            .putString(KEY_TOKEN, clean.notionToken)
            .putString(KEY_DB, clean.databaseId)
            .putString(KEY_TITLE_PROP, clean.titleProperty)
            .putString(KEY_DATE_PROP, clean.dateProperty)
            .putString(KEY_TAG_PROP, clean.tagProperty)
            .putString(KEY_DONE_PROP, clean.doneProperty)
            .putString(KEY_DUO, clean.duolingoUser)
            .apply()
        return clean
    }

    private companion object {
        const val KEY_TOKEN = "notionToken"
        const val KEY_DB = "databaseId"
        const val KEY_TITLE_PROP = "titleProperty"
        const val KEY_DATE_PROP = "dateProperty"
        const val KEY_TAG_PROP = "tagProperty"
        const val KEY_DONE_PROP = "doneProperty"
        const val KEY_DUO = "duolingoUser"
    }
}
