package com.relogio.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PT = Locale.forLanguageTag("pt-PT")
private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", PT)
private val DATE_FORMAT = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", PT)
private val CLOCK_FORMAT = DateTimeFormatter.ofPattern("HH:mm", PT)
private val ACCENT = Color(0xFF69F0AE)

@Composable
fun ClockScreen(
    vm: RelogioViewModel,
    showAgenda: Boolean,
    onShake: () -> Unit,
    onCloseAgenda: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(view) { view.context.findActivity() }

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }

    val batteryPercent = rememberBatteryPercent()

    // Keep the screen on while the clock is visible.
    DisposableEffect(activity) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Shake opens the agenda. It is off while the agenda is already open.
    DisposableEffect(showAgenda) {
        val detector = if (showAgenda) null else ShakeDetector(context) { onShake() }
        detector?.start()
        onDispose { detector?.stop() }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF050505))) {
        val timeSize = (maxHeight.value * 0.40f).coerceIn(56f, 230f)

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(bottom = (maxHeight.value * 0.06f).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = now.format(TIME_FORMAT),
                color = Color.White,
                fontSize = timeSize.sp,
                fontWeight = FontWeight.Light,
                lineHeight = (timeSize * 1.05f).sp,
                maxLines = 1,
            )
            Text(
                text = capitalize(now.format(DATE_FORMAT)),
                color = Color.White.copy(alpha = 0.65f),
                fontSize = (timeSize * 0.13f).coerceIn(13f, 30f).sp,
            )
        }

        Text(
            text = "Abana o telemóvel para ver o dia",
            color = Color.White.copy(alpha = 0.28f),
            fontSize = 11.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
        )

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.align(Alignment.TopEnd).size(44.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Definições",
                tint = Color.White.copy(alpha = 0.22f),
            )
        }

        // Battery and Duolingo sit together, centered on the bottom edge.
        Row(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            BatteryStatus(batteryPercent)
            if (vm.duolingoDone == false) {
                DuolingoBadge()
            }
        }

        if (showAgenda) {
            AgendaOverlay(
                state = vm.agendaState,
                onClose = onCloseAgenda,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun rememberBatteryPercent(): Int? {
    val context = LocalContext.current
    var percent by remember { mutableStateOf<Int?>(null) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                intent?.batteryPercent()?.let { percent = it }
            }
        }
        val sticky = ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        sticky?.batteryPercent()?.let { percent = it }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return percent
}

private fun Intent.batteryPercent(): Int? {
    val level = getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    return if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else null
}

@Composable
private fun BatteryStatus(percent: Int?) {
    val color = when {
        percent == null -> Color.White.copy(alpha = 0.6f)
        percent <= 15 -> Color(0xFFFF5252)
        percent <= 40 -> Color(0xFFFFC107)
        else -> ACCENT
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Canvas(Modifier.size(width = 28.dp, height = 14.dp)) {
            val stroke = 1.5.dp.toPx()
            val bodyWidth = size.width * 0.88f
            val radius = CornerRadius(size.height * 0.28f, size.height * 0.28f)
            drawRoundRect(
                color = color.copy(alpha = 0.9f),
                topLeft = Offset(0f, 0f),
                size = Size(bodyWidth, size.height),
                cornerRadius = radius,
                style = Stroke(width = stroke),
            )
            val level = (percent ?: 0).coerceIn(0, 100) / 100f
            val inset = stroke + 1.5.dp.toPx()
            val maxFill = bodyWidth - inset * 2
            if (level > 0f) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(inset, inset),
                    size = Size(
                        (maxFill * level).coerceAtLeast(1.5.dp.toPx()),
                        size.height - inset * 2,
                    ),
                    cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
                )
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(bodyWidth + 1.dp.toPx(), size.height * 0.32f),
                size = Size(size.width * 0.09f, size.height * 0.36f),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
            )
        }
        Text(
            text = percent?.let { "$it%" } ?: "--%",
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** Small owl badge, shown only when today's Duolingo lesson is not done yet. */
@Composable
private fun DuolingoBadge() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(Modifier.size(22.dp)) {
            val green = Color(0xFF58CC02)
            drawRoundRect(
                color = green,
                cornerRadius = CornerRadius(size.minDimension * 0.26f, size.minDimension * 0.26f),
            )
            val eye = size.minDimension * 0.19f
            drawCircle(Color.White, eye, Offset(size.width * 0.33f, size.height * 0.42f))
            drawCircle(Color.White, eye, Offset(size.width * 0.67f, size.height * 0.42f))
            drawCircle(Color(0xFF2B2B2B), eye * 0.42f, Offset(size.width * 0.36f, size.height * 0.42f))
            drawCircle(Color(0xFF2B2B2B), eye * 0.42f, Offset(size.width * 0.64f, size.height * 0.42f))
            val beak = Path().apply {
                moveTo(size.width * 0.5f, size.height * 0.50f)
                lineTo(size.width * 0.41f, size.height * 0.66f)
                lineTo(size.width * 0.59f, size.height * 0.66f)
                close()
            }
            drawPath(beak, Color(0xFFFF9600))
        }
        Text("Duolingo", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
    }
}

@Composable
private fun AgendaOverlay(
    state: AgendaState,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val agenda = state.data
    Column(
        modifier = modifier
            .background(Color(0xF7050505))
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(horizontal = 22.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "O meu dia",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                val subtitle = when (state) {
                    AgendaState.NotConfigured -> "Falta ligar o Notion nas definições."
                    is AgendaState.Loading ->
                        if (agenda == null) "A carregar do Notion…" else "A atualizar…"
                    is AgendaState.Success ->
                        "Atualizado às " + LocalDateTime.now().format(CLOCK_FORMAT)
                    is AgendaState.Error -> state.message
                }
                Text(
                    text = subtitle,
                    color = if (state is AgendaState.Error) Color(0xFFFF8A80) else Color.White.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state is AgendaState.Loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = ACCENT,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
            }
            TextButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = ACCENT,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Fechar", color = ACCENT)
            }
        }

        Spacer(Modifier.height(8.dp))

        Box(Modifier.fillMaxWidth().weight(1f)) {
            when {
                state is AgendaState.NotConfigured -> CenteredMessage(
                    "Abre as definições (roda no canto superior direito) e liga o Notion."
                )

                agenda == null && state is AgendaState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = ACCENT)
                }

                agenda == null && state is AgendaState.Error -> CenteredMessage(state.message)

                agenda != null -> Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        SectionTitle("Tarefas de hoje", agenda.tasks.size)
                        Spacer(Modifier.height(6.dp))
                        if (agenda.tasks.isEmpty()) {
                            EmptyText("Sem tarefas para hoje.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(bottom = 8.dp),
                            ) {
                                items(agenda.tasks, key = { it.id }) { item ->
                                    TaskRow(item)
                                }
                            }
                        }
                    }

                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        SectionTitle("Avaliações · próximos 7 dias", agenda.assessments.size)
                        Spacer(Modifier.height(6.dp))
                        if (agenda.assessments.isEmpty()) {
                            EmptyText("Sem avaliações nos próximos 7 dias.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(bottom = 8.dp),
                            ) {
                                itemsIndexed(
                                    agenda.assessments,
                                    key = { _, item -> item.id },
                                ) { index, item ->
                                    val previousDate =
                                        if (index > 0) agenda.assessments[index - 1].date else null
                                    if (item.date != previousDate) {
                                        Text(
                                            text = dayLabel(item.date, agenda.today),
                                            color = ACCENT,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(
                                                top = if (index == 0) 0.dp else 6.dp
                                            ),
                                        )
                                    }
                                    AssessmentRow(item)
                                }
                            }
                        }
                    }
                }

                else -> CenteredMessage("Sem dados para mostrar.")
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, count: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(text = count.toString(), color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp)
    }
}

@Composable
private fun TaskRow(item: AgendaItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF121217), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .background(if (item.done) ACCENT else Color.Transparent, CircleShape)
                .then(
                    if (item.done) Modifier
                    else Modifier.border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (item.done) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Concluída",
                    tint = Color.Black,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
        Text(
            text = item.title,
            color = if (item.done) Color.White.copy(alpha = 0.45f) else Color.White,
            fontSize = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textDecoration = if (item.done) TextDecoration.LineThrough else null,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AssessmentRow(item: AgendaItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF121217), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(
                    if (item.done) Color.White.copy(alpha = 0.35f) else Color(0xFFFFC107),
                    CircleShape,
                ),
        )
        Text(
            text = item.title,
            color = if (item.done) Color.White.copy(alpha = 0.45f) else Color.White,
            fontSize = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textDecoration = if (item.done) TextDecoration.LineThrough else null,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CenteredMessage(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 40.dp),
        )
    }
}

@Composable
private fun EmptyText(text: String) {
    Text(
        text = text,
        color = Color.White.copy(alpha = 0.4f),
        fontSize = 13.sp,
        modifier = Modifier.padding(top = 8.dp),
    )
}

private fun dayLabel(date: LocalDate?, today: LocalDate): String {
    if (date == null) return "Sem data"
    return when (date) {
        today -> "Hoje"
        today.plusDays(1) -> "Amanhã"
        else -> capitalize(date.format(DATE_FORMAT))
    }
}

private fun capitalize(text: String): String =
    text.replaceFirstChar { if (it.isLowerCase()) it.titlecase(PT) else it.toString() }
