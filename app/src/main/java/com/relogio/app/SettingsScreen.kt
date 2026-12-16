package com.relogio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ACCENT = Color(0xFF69F0AE)

@Composable
fun SettingsScreen(vm: RelogioViewModel, onBack: () -> Unit) {
    var draft by remember(vm.settings) { mutableStateOf(vm.settings) }
    var saved by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050505))
            .windowInsetsPadding(WindowInsets.displayCutout)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Definições",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onBack) { Text("Voltar", color = ACCENT) }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Notion", color = ACCENT, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                SettingsField("Token da integração", draft.notionToken, password = true) {
                    draft = draft.copy(notionToken = it)
                }
                SettingsField("ID ou link da base de dados", draft.databaseId) {
                    draft = draft.copy(databaseId = it)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsField(
                        label = "Propriedade do título (opcional)",
                        value = draft.titleProperty,
                        modifier = Modifier.weight(1f),
                    ) { draft = draft.copy(titleProperty = it) }
                    SettingsField(
                        label = "Propriedade da data (opcional)",
                        value = draft.dateProperty,
                        modifier = Modifier.weight(1f),
                    ) { draft = draft.copy(dateProperty = it) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsField(
                        label = "Propriedade da tag (opcional)",
                        value = draft.tagProperty,
                        modifier = Modifier.weight(1f),
                    ) { draft = draft.copy(tagProperty = it) }
                    SettingsField(
                        label = "Propriedade de concluído (opcional)",
                        value = draft.doneProperty,
                        modifier = Modifier.weight(1f),
                    ) { draft = draft.copy(doneProperty = it) }
                }
            }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Duolingo", color = ACCENT, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                SettingsField("Utilizador público (opcional)", draft.duolingoUser) {
                    draft = draft.copy(duolingoUser = it)
                }
                Text(
                    text = "Com o utilizador preenchido, o símbolo do Duolingo aparece enquanto não houver uma lição feita hoje. Sem utilizador, o símbolo fica escondido.",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 11.sp,
                )

                Text(
                    text = "Notion",
                    color = ACCENT,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    text = "Partilha a base de dados com a tua integração no Notion. Os campos de propriedades são opcionais: se ficarem vazios, a app tenta descobri-los sozinha.",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 11.sp,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(onClick = {
                        vm.saveSettings(draft)
                        saved = true
                    }) {
                        Text("Guardar")
                    }
                    TextButton(onClick = onBack) {
                        Text("Voltar ao relógio", color = Color.White.copy(alpha = 0.7f))
                    }
                }

                val status = when (val state = vm.agendaState) {
                    AgendaState.NotConfigured ->
                        if (saved) "Guardado. Falta o token e o ID da base de dados."
                        else "Sem ligação ao Notion."
                    is AgendaState.Loading -> "A testar a ligação ao Notion…"
                    is AgendaState.Success ->
                        "Ligação OK: ${state.agenda.tasks.size} tarefa(s) hoje, " +
                            "${state.agenda.assessments.size} avaliação(ões) nos próximos 7 dias."
                    is AgendaState.Error -> state.message
                }
                Text(
                    text = status,
                    color = if (vm.agendaState is AgendaState.Error) Color(0xFFFF8A80)
                    else Color.White.copy(alpha = 0.65f),
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun SettingsField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = modifier.fillMaxWidth(),
    )
}
