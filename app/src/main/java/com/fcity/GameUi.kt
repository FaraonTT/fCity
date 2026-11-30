@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.fcity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/** Всё, что показывает интерфейс. */
data class UiState(
    val money: Int = 0,
    val population: Int = 0,
    val happiness: Int = 0,
    val cityLevel: Int = 1,
    val levelProgress: Float = 0f,
    val nextLevelPopulation: Int? = null,
    val date: String = "",
    val power: String = "",
    val water: String = "",
    val demandR: Float = 0f,
    val demandC: Float = 0f,
    val demandI: Float = 0f,
    val quest: String? = null,
    val tax: Int = 9,
    val income: Int = 0,
    val expenses: Int = 0,
)

data class Message(val type: EventType, val text: String)

enum class Dialog { NONE, HELP, MENU, TAX, NEW_CITY }

/** Действия игрока, которые обрабатывает Activity. */
class Actions(
    val selectTool: (Tool) -> Unit,
    val selectSpeed: (Int) -> Unit,
    val rotate: (Float) -> Unit,
    val tilt: (Float) -> Unit,
    val open: (Dialog) -> Unit,
    val setTax: (Int) -> Unit,
    val ignite: () -> Unit,
    val newCity: () -> Unit,
)

@Composable
fun GameScreen(
    map: CityView,
    state: UiState,
    tool: Tool,
    speed: Int,
    message: Message?,
    dialog: Dialog,
    actions: Actions,
) {
    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { map }, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
            Column(
                Modifier.align(Alignment.TopCenter).widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                StatusCard(state, speed, actions)
                if (message != null) MessageBar(message)
            }
            Column(Modifier.align(Alignment.CenterEnd), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                IconAction(Icons.RotateLeft, "Повернуть влево") { actions.rotate(-45f) }
                IconAction(Icons.RotateRight, "Повернуть вправо") { actions.rotate(45f) }
                IconAction(Icons.TiltUp, "Вид сверху") { actions.tilt(10f) }
                IconAction(Icons.TiltDown, "Вид ближе к земле") { actions.tilt(-10f) }
            }
            ToolBar(state, tool, actions, Modifier.align(Alignment.BottomCenter))
        }
    }
    Dialogs(dialog, state, actions)
}

@Composable
private fun IconAction(icon: ImageVector, description: String, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(icon, contentDescription = description)
    }
}

@Composable
private fun Stat(icon: ImageVector, description: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, description, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(4.dp))
        Text(value, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Demand(icon: ImageVector, description: String, value: Float, color: Color, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, description, Modifier.size(16.dp), tint = color)
        Spacer(Modifier.width(4.dp))
        LinearProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            modifier = Modifier.weight(1f).height(6.dp),
            color = color,
        )
    }
}

@Composable
private fun StatusCard(state: UiState, speed: Int, actions: Actions) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.95f),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row {
                Stat(Icons.Wallet, "Деньги", "${state.money} ₽", Modifier.weight(1.3f))
                Stat(Icons.People, "Жители", "${state.population}", Modifier.weight(1f))
                Stat(Icons.Smile, "Счастье", "${state.happiness}%", Modifier.weight(0.8f))
            }
            Row {
                Stat(Icons.Calendar, "Дата", state.date, Modifier.weight(1.3f))
                Stat(Icons.Bolt, "Электричество", state.power, Modifier.weight(1f))
                Stat(Icons.Drop, "Вода", state.water, Modifier.weight(0.8f))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val next = state.nextLevelPopulation
                Stat(Icons.Star, "Уровень города", "Ур. ${state.cityLevel}")
                Spacer(Modifier.width(8.dp))
                LinearWavyProgressIndicator(progress = { state.levelProgress }, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text(if (next != null) "до $next" else "макс.", style = MaterialTheme.typography.labelMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Demand(Icons.House, "Спрос на жильё", state.demandR, Color(0xFF43A860), Modifier.weight(1f))
                Demand(Icons.Shop, "Спрос на торговлю", state.demandC, Color(0xFF3F86D9), Modifier.weight(1f))
                Demand(Icons.Factory, "Спрос на заводы", state.demandI, Color(0xFFD39B1E), Modifier.weight(1f))
            }
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Stat(
                    if (state.quest != null) Icons.Flag else Icons.Trophy,
                    "Задание",
                    state.quest ?: "Все задания выполнены!",
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(Icons.Pause to "Пауза", Icons.Play to "Обычная скорость", Icons.Fast to "Ускорить")
                    .forEachIndexed { index, (icon, description) ->
                        ToggleButton(checked = speed == index, onCheckedChange = { actions.selectSpeed(index) }) {
                            Icon(icon, description, Modifier.size(20.dp))
                        }
                    }
                Spacer(Modifier.weight(1f))
                IconAction(Icons.Percent, "Налог") { actions.open(Dialog.TAX) }
                IconAction(Icons.Menu, "Меню") { actions.open(Dialog.MENU) }
            }
        }
    }
}

@Composable
private fun MessageBar(message: Message) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shadowElevation = 4.dp,
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.of(message.type), null, Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(message.text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun hint(tool: Tool, cityLevel: Int): String = when (tool) {
    Tool.Look -> "Палец — двигать, два пальца — масштаб и поворот, тап — информация"
    Tool.Bulldoze -> "Снос: ${City.BULLDOZE_COST} ₽ · ведите пальцем"
    is Tool.Build -> {
        val k = tool.kind
        val lock = if (k.unlock > cityLevel) " · откроется на уровне ${k.unlock}" else ""
        val upkeep = if (k.upkeep > 0) " · ${k.upkeep} ₽/мес" else ""
        val extra = when {
            k.isZone -> " · до 2 клеток от дороги"
            k == Kind.PUMP -> " · только у воды"
            k.radius > 0 -> " · радиус ${k.radius}"
            else -> ""
        }
        val how = if (k == Kind.ROAD || k.isZone) "ведите пальцем" else "наведите и отпустите"
        "${k.title}: ${k.cost} ₽$upkeep$extra$lock · $how"
    }
}

@Composable
private fun ToolItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        selected = selected,
        onClick = onClick,
        shape = if (selected) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(Modifier.width(76.dp).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(26.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ToolBar(state: UiState, tool: Tool, actions: Actions, modifier: Modifier) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.95f),
        shadowElevation = 3.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(8.dp)) {
            Text(
                hint(tool, state.cityLevel),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
            )
            val tools = listOf(Tool.Look) + Kind.values().filter { it != Kind.EMPTY }.map { Tool.Build(it) } + Tool.Bulldoze
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
                items(tools) { item ->
                    val (icon, label) = when (item) {
                        Tool.Look -> Icons.Move to "Обзор"
                        Tool.Bulldoze -> Icons.Bulldozer to "Снос"
                        is Tool.Build -> {
                            val locked = item.kind.unlock > state.cityLevel
                            val title = if (item.kind == Kind.POWER) "Энергия" else item.kind.title
                            (if (locked) Icons.Lock else Icons.of(item.kind)) to title
                        }
                    }
                    ToolItem(icon, label, item == tool) { actions.selectTool(item) }
                }
            }
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Dialogs(dialog: Dialog, state: UiState, actions: Actions) {
    val close = { actions.open(Dialog.NONE) }
    when (dialog) {
        Dialog.NONE -> {}
        Dialog.MENU -> ModalBottomSheet(onDismissRequest = close) {
            Column(Modifier.padding(bottom = 24.dp)) {
                MenuRow(Icons.Info, "Как играть") { actions.open(Dialog.HELP) }
                MenuRow(Icons.Flame, "Проверить пожарную службу (поджог)") { close(); actions.ignite() }
                MenuRow(Icons.Add, "Новый город") { actions.open(Dialog.NEW_CITY) }
            }
        }
        Dialog.TAX -> AlertDialog(
            onDismissRequest = close,
            icon = { Icon(Icons.Percent, null) },
            title = { Text("Налог ${state.tax}%") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("В месяц: доход ${state.income} ₽, расходы ${state.expenses} ₽")
                    listOf(listOf(3, 6, 9), listOf(12, 15, 18)).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { rate ->
                                FilterChip(
                                    selected = state.tax == rate,
                                    onClick = { actions.setTax(rate) },
                                    label = { Text("$rate%") },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = close) { Text("Готово") } },
        )
        Dialog.NEW_CITY -> AlertDialog(
            onDismissRequest = close,
            icon = { Icon(Icons.Add, null) },
            title = { Text("Начать новый город?") },
            text = { Text("Текущий город будет удалён.") },
            confirmButton = { TextButton(onClick = { close(); actions.newCity() }) { Text("Начать") } },
            dismissButton = { TextButton(onClick = close) { Text("Отмена") } },
        )
        Dialog.HELP -> AlertDialog(
            onDismissRequest = close,
            icon = { Icon(Icons.House, null) },
            title = { Text("Добро пожаловать в fCity!") },
            text = {
                Text(
                    "1. Проложите дороги.\n" +
                        "2. Поставьте электростанцию.\n" +
                        "3. Разметьте жильё, торговлю и заводы не дальше 2 клеток от дороги.\n" +
                        "4. Постройте водокачку у реки — без воды дома не растут выше 1 уровня.\n\n" +
                        "Камера: два пальца двигают, приближают и вращают карту, кнопки справа поворачивают и наклоняют.\n" +
                        "Дороги и зоны рисуются пальцем. Здание: держите палец, выберите место по зелёному силуэту и отпустите.\n\n" +
                        "Следите за спросом и счастьем. Заводы и электростанции загрязняют округу — держите жильё подальше.",
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton(onClick = close) { Text("Играть") } },
        )
    }
}
