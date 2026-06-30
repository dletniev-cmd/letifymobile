package com.letify.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.letify.app.ui.icons.SolarIcon
import com.letify.app.ui.state.LocalAppState
import com.letify.app.ui.state.WaterEntry
import com.letify.app.ui.theme.Letify
import com.letify.app.ui.theme.LetifyColors
import java.time.LocalTime

// Bottom padding so the composer clears the floating island navbar (≈80dp tall)
// plus a small breathing gap. Nothing renders in that strip except the navbar.
private val NavbarClearance = 86.dp

private fun nowHmHome(): String {
    val t = LocalTime.now()
    return "%02d:%02d".format(t.hour, t.minute)
}

// ── Chat model (concept content — no AI backend yet) ────────────────────────
private sealed interface ChatItem {
    data class Day(val label: String) : ChatItem
    data class Msg(val text: String, val outgoing: Boolean, val time: String? = null) : ChatItem
    data class Action(
        val color: Color,
        val icon: String,
        val title: String,
        val sub: String,
        val undo: String?,
    ) : ChatItem
}

private val DemoChat: List<ChatItem> = listOf(
    ChatItem.Day("Сегодня"),
    ChatItem.Msg("Доброе утро! 🌱 Воды пока меньше нормы — давай добьём. Сказать, сколько осталось по дню?", false),
    ChatItem.Msg("запиши 250 мл воды", true, "9:41"),
    ChatItem.Action(LetifyColors.Water, "waterdrop-bold-duotone", "Записал 250 мл воды", "Вода обновлена", "Только что"),
    ChatItem.Msg("Готово 💧 Осталось совсем немного — напомнить вечером?", false),
    ChatItem.Msg("удали привычку «пробежка», не захожу", true, "9:42"),
    ChatItem.Action(LetifyColors.Orange, "trash-bin-trash-bold-duotone", "Удалил привычку «Пробежка»", "Привычек стало меньше на одну", "Можно вернуть"),
    ChatItem.Msg("поставь цель по воде 2.5 л и собери лёгкий ужин на 600 ккал", true, "9:43"),
    ChatItem.Action(LetifyColors.Water, "target-bold-duotone", "Цель по воде обновлена", "2000 → 2500 мл/день", "Изменить"),
    ChatItem.Action(LetifyColors.Mint, "donut-bitten-bold-duotone", "Собрал ужин ~590 ккал", "Курица гриль · овощи · киноа · 48 г белка", "Открыть план"),
    ChatItem.Msg("Сделал ✅ Поднял цель воды и собрал ужин с упором на белок. Открыть рецепт?", false),
    ChatItem.Msg("Можешь спросить что угодно про свои данные — например «как я спал на этой неделе?» или «сколько в среднем белка за 7 дней?».", false),
)

/**
 * Home = чат с мелоу, оформленный как обычный мессенджер (Telegram-style):
 * сплошная шапка сверху, лента сообщений, сплошное поле ввода снизу над навбаром.
 * Без haze/блюра (он давал лаги и просвечивание). Это визуальный концепт —
 * AI-бэкенда мелоу в приложении пока нет, сообщения заранее заданы.
 */
@Composable
fun HomeScreen(
    onAddWeight: () -> Unit = {},
    onAddMeal: () -> Unit = {},
    onAddSleep: () -> Unit = {},
) {
    Column(Modifier.fillMaxSize().background(Letify.colors.bg)) {
        ChatHeader()
        // Conversation — fills the space between header and composer.
        LazyColumn(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(DemoChat.size) { i ->
                when (val item = DemoChat[i]) {
                    is ChatItem.Day -> DaySeparator(item.label)
                    is ChatItem.Msg -> Bubble(item.text, item.outgoing, item.time)
                    is ChatItem.Action -> ActionCardView(item)
                }
            }
        }
        Composer()
    }
}

@Composable
private fun ChatHeader() {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Letify.colors.container)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Letify.colors.accent, LetifyColors.Water, LetifyColors.Purple)
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) { Text("🌱", style = Letify.typography.titleMedium) }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text("мелоу", color = Letify.colors.text, style = Letify.typography.titleLarge)
                    Text(
                        "на связи · видит все твои данные",
                        color = Letify.colors.accent,
                        style = Letify.typography.bodySmall,
                    )
                }
                SolarIcon(name = "menu-dots-bold", tint = Letify.colors.muted, size = 22.dp)
            }
            // Hairline separator under the header.
            Box(Modifier.fillMaxWidth().height(1.dp).background(Letify.colors.track))
        }
    }
}

@Composable
private fun Composer() {
    val state = LocalAppState.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(Letify.colors.bg)
            .padding(bottom = NavbarClearance),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Letify.colors.track))
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SolarIcon(name = "smile-circle-bold-duotone", tint = Letify.colors.muted, size = 26.dp)
            Spacer(Modifier.width(10.dp))
            // Pill-shaped input field (visual placeholder).
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Letify.colors.container)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
            ) {
                Text(
                    "Сообщение мелоу…",
                    color = Letify.colors.muted,
                    style = Letify.typography.bodyLarge,
                )
            }
            Spacer(Modifier.width(10.dp))
            SolarIcon(name = "add-circle-bold-duotone", tint = Letify.colors.muted, size = 26.dp)
            Spacer(Modifier.width(10.dp))
            // Send button — the one live affordance: logs +250 ml of water so мелоу
            // visibly "does" something against real state.
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Letify.colors.accent)
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = {
                            state.waterMl += 250
                            state.waterHistory.add(
                                0, WaterEntry(250, nowHmHome(), "Вода", "waterdrop-bold-duotone")
                            )
                        })
                    },
                contentAlignment = Alignment.Center,
            ) {
                SolarIcon(name = "forward-bold-duotone", tint = Letify.colors.onAccent, size = 20.dp)
            }
        }
    }
}

@Composable
private fun DaySeparator(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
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
private fun Bubble(text: String, outgoing: Boolean, time: String?) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
    ) {
        val shape = if (outgoing) {
            RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 6.dp)
        } else {
            RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 18.dp)
        }
        Box(
            Modifier
                .widthIn(max = 286.dp)
                .clip(shape)
                .background(if (outgoing) Letify.colors.accent else Letify.colors.container)
                .padding(horizontal = 14.dp, vertical = 9.dp)
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text,
                    color = if (outgoing) Letify.colors.onAccent else Letify.colors.text,
                    style = Letify.typography.bodyLarge,
                )
                if (time != null) {
                    Spacer(Modifier.height(2.dp))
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
private fun ActionCardView(action: ChatItem.Action) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Box(
            Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Letify.colors.container)
                .padding(horizontal = 13.dp, vertical = 11.dp)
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
                    Spacer(Modifier.height(8.dp))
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