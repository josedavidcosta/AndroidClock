package com.relogio.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.time.LocalDate
import java.util.concurrent.TimeUnit

sealed interface AgendaState {
    data object NotConfigured : AgendaState
    data class Loading(val previous: Agenda? = null) : AgendaState
    data class Success(val agenda: Agenda) : AgendaState
    data class Error(val message: String, val previous: Agenda? = null) : AgendaState
}

val AgendaState.data: Agenda?
    get() = when (this) {
        is AgendaState.Loading -> previous
        is AgendaState.Success -> agenda
        is AgendaState.Error -> previous
        AgendaState.NotConfigured -> null
    }

class RelogioViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val notion = NotionClient(http)
    private val duolingo = DuolingoClient(http)

    var settings by mutableStateOf(store.load())
        private set
    var agendaState by mutableStateOf<AgendaState>(AgendaState.NotConfigured)
        private set

    /** null = unknown, true = already practiced today, false = not yet. */
    var duolingoDone by mutableStateOf<Boolean?>(null)
        private set

    private var agendaFetchedAt = 0L
    private var duolingoFetchedAt = 0L
    private var duolingoDay: LocalDate? = null

    fun saveSettings(newSettings: AppSettings) {
        settings = store.save(newSettings)
        agendaFetchedAt = 0L
        duolingoFetchedAt = 0L
        duolingoDone = null
        refreshAgenda(force = true)
        refreshDuolingo(force = true)
    }

    fun refreshAgenda(force: Boolean = false) {
        val current = settings
        if (!current.notionReady) {
            agendaState = AgendaState.NotConfigured
            return
        }
        val now = System.currentTimeMillis()
        val fresh = now - agendaFetchedAt < 30_000L
        val keepState = agendaState is AgendaState.Success || agendaState is AgendaState.Loading
        if (!force && fresh && keepState) return
        agendaFetchedAt = now
        agendaState = AgendaState.Loading(agendaState.data)
        viewModelScope.launch {
            runCatching { notion.fetchAgenda(current) }
                .onSuccess { agenda ->
                    if (settings == current) agendaState = AgendaState.Success(agenda)
                }
                .onFailure { error ->
                    if (settings == current) {
                        agendaState = AgendaState.Error(
                            error.message ?: "Não consegui falar com o Notion.",
                            agendaState.data,
                        )
                    }
                }
        }
    }

    fun refreshDuolingo(force: Boolean = false) {
        val user = settings.duolingoUser
        if (user.isBlank()) {
            duolingoDone = null
            return
        }
        val today = LocalDate.now()
        val now = System.currentTimeMillis()
        val staleDay = duolingoDay != today
        if (!force && !staleDay && now - duolingoFetchedAt < 60_000L) return
        duolingoFetchedAt = now
        duolingoDay = today
        viewModelScope.launch {
            val result = duolingo.practicedToday(user, today)
            if (settings.duolingoUser == user && result != null) {
                duolingoDone = result
            }
        }
    }
}
