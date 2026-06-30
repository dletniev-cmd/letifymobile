package com.letify.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.letify.app.ui.components.ProgressRing
import com.letify.app.ui.components.screenHPad
import com.letify.app.ui.icons.SolarIcon
import com.letify.app.ui.state.Dates
import com.letify.app.ui.state.LocalAppState
import com.letify.app.ui.state.WaterEntry
import com.letify.app.ui.theme.Letify
import com.letify.app.ui.theme.LetifyColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

// ── Russian date / greeting helpers ─────────────────────────────────────────
private val RuWeekdays = listOf(
    "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье",
)
private val RuMonthsGen = listOf(
    "января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря",
)

private fun todayHeadline(date: LocalDate): String =
    "${RuWeekdays[date.dayOfWeek.value - 1]}, ${date.dayOfMonth} ${RuMonthsGen[date.monthValue - 1]}"

private fun greetingFor(hour: Int): String = when (hour) {
    in 5..11 -> "Доброе утро"
    in 12..17 -> "Добрый день"
    in 18..22 -> "Добрый вечер"
    else -> "Доброй ночи"
}

private fun nowHmHome(): String {
    val t = LocalTime.now()
    return "%02d:%02d".format(t.hour, t.minute)
}

private val SheetEasing = CubicBezierEasing(0.32f, 0.72f, 0.0f, 1.0f)

/**
 * Home = "чат-первый" (concept variant A). The top is a compact day dashboard;
 * a draggable chat sheet for мелоу sits over it and pulls up to full screen.
 * The dashboard (day ring + water/calories) reads the real [AppState]; the chat
 * surface itself is the conversational concept (no AI backend yet) with one live
 * affordance — the «+250 мл воды» chip actually logs water.
 */
@Composable
fun HomeScreen(
    onAddWeight: () -> Unit = {},
    onAddMeal: () -> Unit = {},
    onAddSleep: () -> Unit = {},
) {
    val state = LocalAppState.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            hour = LocalTime.now().hour
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Letify.colors.bg)) {
        val maxHpx = constraints.maxHeight.toFloat()
        // Sheet top anchors: collapsed peeks at ~52% down, expanded near the top.
        val collapsedTop = maxHpx * 0.52f
        val expandedTop = with(density) { 64.dp.toPx() }

        val sheetTop = remember { Animatable(collapsedTop) }
        // Keep anchors valid if the available height changes (rotation etc.).
        LaunchedEffect(maxHpx) {
            if (sheetTop.value > collapsedTop) sheetTop.snapTo(collapsedTop)
        }

        fun settle(toExpanded: Boolean) {
            scope.launch {
                sheetTop.animateTo(
                    if (toExpanded) expandedTop else collapsedTop,
                    animationSpec = tween(360, easing = SheetEasing),
                )
            }
        }

        // ── Dashboard (behind the sheet) ──
        DashboardTop(hour = hour)

        // ── Chat sheet ──
        val topPx = sheetTop.value
        val expandFraction = ((collapsedTop - topPx) / (collapsedTop - expandedTop)).coerceIn(0f, 1f)
        val sheetHeightDp = with(density) { (maxHpx - topPx).toDp() }

        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(sheetHeightDp)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Letify.colors.bg.copy(alpha = 0.86f))
        ) {
            ChatPanel(
                expandFraction = expandFraction,
                onDragHandle = { dy ->
                    scope.launch {
                        sheetTop.snapTo((sheetTop.value + dy).coerceIn(expandedTop, collapsedTop))
                    }
                },
                onDragEnd = {
                    val mid = (expandedTop + collapsedTop) / 2f
                    settle(sheetTop.value < mid)
                },
                onToggle = { settle(expandFraction < 0.5f) },
                onAddWater = {
                    state.waterMl += 250
                    state.waterHistory.add(0, WaterEntry(250, nowHmHome(), "Вода", "waterdrop-bold-duotone"))
                },
            )
        }
    }
}

@Composable
private fun DashboardTop(hour: Int) {
    val state = LocalAppState.current
    val dateKey = Dates.todayKey()
    val today = state.habitsToday()
    val habitsDone = today.count { it.isDoneOn(dateKey) }
    Column(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .screenHPad()
            .padding(top = 8.dp),
    ) {
        Text(
            todayHeadline(LocalDate.now()).uppercase(),
            color = Letify.colors.muted,
            style = Letify.typography.labelMedium,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "${greetingFor(hour)}, ${state.userName} 🌱",
            color = Letify.colors.text,
            style = Letify.typography.displayMedium,
        )
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                ProgressRing(
                    progress = state.overallProgress(),
                    color = Letify.colors.accent,
                    size = 112.dp,
                    strokeWidth = 10.dp,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${(state.overallProgress() * 100).toInt()}%",
                        color = Letify.colors.text,
                        style = Letify.typography.headlineLarge,
                    )
                    Text("цель дня", color = Letify.colors.muted, style = Letify.typography.bodySmall)
                }
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                MiniStat(
                    LetifyColors.Water, "waterdrop-bold-duotone",
                    state.waterMl.toFloat() / state.waterTarget,
                    "${state.waterMl}", "/ ${state.waterTarget} мл", "Вода",
                )
                MiniStat(
                    LetifyColors.Cal, "donut-bitten-bold-duotone",
                    state.kcal.toFloat() / state.kcalTarget,
                    "${state.kcal}", "/ ${state.kcalTarget} ккал", "Питание",
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Привычки сегодня: $habitsDone из ${today.size}",
            color = Letify.colors.muted,
            style = Letify.typography.bodySmall,
        )
    }
}

@Composable
private fun MiniStat(
    color: Color,
    icon: String,
    progress: Float,
    value: String,
    suffix: String,
    label: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
            ProgressRing(progress = progress, color = color, size = 42.dp, strokeWidth = 5.dp)
            SolarIcon(name = icon, tint = color, size = 18.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, color = Letify.colors.text, style = Letify.typography.titleMedium)
                Spacer(Modifier.width(4.dp))
                Text(suffix, color = Letify.colors.muted, style = Letify.typography.bodySmall)
            }
            Text(label, color = Letify.colors.muted, style = Letify.typography.bodySmall)
        }
    }
}

// ── Chat panel (мелоу) ───────────────────────────────────────────────────────

private data class ChatAction(
    val color: Color,
    val icon: String,
    val title: String,
    val sub: String,
    val undo: String?,
)

@Composable
private fun ChatPanel(
    expandFraction: Float,
    onDragHandle: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onToggle: () -> Unit,
    onAddWater: () -> Unit,
) {
    val hazeState = remember { HazeState() }
    val scroll = rememberScrollState()
    val islandStyle = HazeStyle(
        tint = Letify.colors.bg.copy(alpha = 0.45f),
        blurRadius = 20.dp,
        noiseFactor = 0.12f,
    )

    Box(Modifier.fillMaxSize()) {
        // ── Scrolling conversation (haze SOURCE) — scrolls under the islands ──
        Column(
            Modifier
                .fillMaxSize()
                .haze(hazeState)
                .verticalScroll(scroll)
                .padding(top = 86.dp, bottom = 150.dp, start = 14.dp, end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DaySeparator("Сегодня")
            Bubble("Доброе утро! 🌱 Ты выпил воды меньше нормы — давай добьём. Сказать, сколько осталось по дню?", false)
            Bubble("запиши 250 мл воды", true, "9:41")
            ActionCardView(
                ChatAction(LetifyColors.Water, "waterdrop-bold-duotone", "Записал 250 мл воды", "Вода обновлена", "Только что")
            )
            Bubble("Готово 💧 Осталось совсем немного — напомнить ближе к вечеру?", false)
            Bubble("удали привычку «пробежка», не захожу", true, "9:42")
            ActionCardView(
                ChatAction(LetifyColors.Cal, "trash-bin-trash-bold-duotone", "Удалил привычку «Пробежка»", "Привычек стало меньше на одну", "Можно вернуть")
            )
            Bubble("поставь цель по воде 2.5 л и собери лёгкий ужин на 600 ккал", true, "9:43")
            ActionCardView(
                ChatAction(LetifyColors.Water, "target-bold-duotone", "Цель по воде обновлена", "2000 → 2500 мл/день", "Изменить")
            )
            ActionCardView(
                ChatAction(Letify.colors.accent, "donut-bitten-bold-duotone", "Собрал ужин ~590 ккал", "Курица гриль · овощи · киноа · 48 г белка", "Открыть план")
            )
            Bubble("Сделал ✅ Поднял цель воды и собрал ужин с упором на белок. Открыть рецепт?", false)
            Bubble("Можешь спросить что угодно про свои данные — например «как я спал на этой неделе?» или «сколько белка в среднем за 7 дней?».", false)
        }

        // ── Floating transparent header island (avatar + «мелоу») ──
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp)
                .clip(RoundedCornerShape(999.dp))
                .hazeChild(state = hazeState, shape = RoundedCornerShape(999.dp), style = islandStyle)
                .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Letify.colors.accent, LetifyColors.Water, LetifyColors.Purple)
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) { Text("🌱", style = Letify.typography.bodyMedium) }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("мелоу", color = Letify.colors.text, style = Letify.typography.titleMedium)
                    Text(
                        "на связи · видит все твои данные",
                        color = Letify.colors.accent,
                        style = Letify.typography.labelSmall,
                    )
                }
            }
        }

        // ── Drag handle (top of sheet) — tap toggles, drag moves the sheet ──
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(64.dp)
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onToggle() })
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { change, dy ->
                            change.consume()
                            onDragHandle(dy)
                        },
                        onDragEnd = { onDragEnd() },
                        onDragCancel = { onDragEnd() },
                    )
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                Modifier
                    .padding(top = 7.dp)
                    .size(width = 38.dp, height = 5.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Letify.colors.muted.copy(alpha = 0.4f))
            )
        }

        // ── Quick suggestion chips above the composer ──
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 150.dp, start = 14.dp, end = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SuggestChip("＋250 мл воды", onClick = onAddWater)
            SuggestChip("Как я сплю?")
            SuggestChip("Собери план")
        }

        // ── Floating transparent composer island with blur ──
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, bottom = 96.dp)
                .clip(RoundedCornerShape(26.dp))
                .hazeChild(state = hazeState, shape = RoundedCornerShape(26.dp), style = islandStyle)
                .padding(start = 16.dp, end = 8.dp, top = 7.dp, bottom = 7.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SolarIcon(name = "add-circle-bold-duotone", tint = Letify.colors.muted, size = 24.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Сообщение мелоу…",
                    color = Letify.colors.muted,
                    style = Letify.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Letify.colors.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    SolarIcon(name = "forward-bold-duotone", tint = Letify.colors.onAccent, size = 20.dp)
                }
            }
        }
    }
}

@Composable
private fun DaySeparator(text: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Letify.colors.track)
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text(text, color = Letify.colors.muted, style = Letify.typography.labelSmall)
        }
    }
}

@Composable
private fun Bubble(text: String, outgoing: Boolean, time: String? = null) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
    ) {
        val shape = if (outgoing) {
            RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 7.dp)
        } else {
            RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 7.dp, bottomEnd = 20.dp)
        }
        Box(
            Modifier
                .widthIn(max = 280.dp)
                .clip(shape)
                .background(if (outgoing) Letify.colors.accent else Letify.colors.container)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text,
                    color = if (outgoing) Letify.colors.onAccent else Letify.colors.text,
                    style = Letify.typography.bodyLarge,
                )
                if (time != null) {
                    Text(
                        time,
                        color = if (outgoing) Letify.colors.onAccent.copy(alpha = 0.6f) else Letify.colors.muted,
                        style = Letify.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionCardView(action: ChatAction) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Box(
            Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Letify.colors.container)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(action.color),
                        contentAlignment = Alignment.Center,
                    ) {
                        SolarIcon(name = action.icon, tint = Color.White, size = 18.dp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            action.title,
                            color = Letify.colors.text,
                            style = Letify.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(action.sub, color = Letify.colors.muted, style = Letify.typography.bodySmall)
                    }
                    SolarIcon(name = "check-circle-bold", tint = action.color, size = 20.dp)
                }
                if (action.undo != null) {
                    Spacer(Modifier.height(9.dp))
                    Row {
                        Text(action.undo, color = Letify.colors.muted, style = Letify.typography.labelSmall)
                        Spacer(Modifier.width(14.dp))
                        Text("Отменить", color = Letify.colors.accent, style = Letify.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestChip(text: String, onClick: (() -> Unit)? = null) {
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Letify.colors.container)
            .then(
                if (onClick != null) Modifier.pointerInput(Unit) {
                    detectTapGestures(onTap = { onClick() })
                } else Modifier
            )
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(text, color = Letify.colors.text, style = Letify.typography.titleSmall)
    }
}