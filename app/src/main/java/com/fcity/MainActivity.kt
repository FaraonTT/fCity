package com.fcity

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    private lateinit var city: City
    private lateinit var map: CityView

    private var ui by mutableStateOf(UiState())
    private var tool by mutableStateOf<Tool>(Tool.Look)
    private var speed by mutableStateOf(1)
    private var message by mutableStateOf<Message?>(null)
    private var dialog by mutableStateOf(Dialog.NONE)

    private val handler = Handler(Looper.getMainLooper())
    private var running = false

    private val loop = object : Runnable {
        override fun run() {
            if (!running) return
            if (speed > 0) {
                city.tick()
                refresh()
            }
            handler.postDelayed(this, if (speed == 2) 250L else 900L)
        }
    }

    private val hideMessage = Runnable { message = null }

    private val prefs get() = getSharedPreferences("fcity", Context.MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val saved = prefs.getString("save", null)?.let { City.deserialize(it) }
        city = saved ?: City(System.currentTimeMillis())
        map = CityView(this, city)
        map.onTap = { x, y -> act(x, y, true) }
        map.onPaint = { x, y -> act(x, y, false) }
        if (saved == null) dialog = Dialog.HELP
        refresh()

        val actions = Actions(
            selectTool = { tool = it; map.tool = it },
            selectSpeed = { speed = it },
            rotate = { map.rotate(it) },
            tilt = { map.tilt(it) },
            open = { dialog = it },
            setTax = { city.tax = it; city.recalc(); refresh() },
            ignite = {
                if (!city.ignite()) show(Message(EventType.INFO, "Пока гореть нечему"))
                refresh()
            },
            newCity = { startNewCity() },
        )
        setContent {
            FCityTheme {
                GameScreen(map, ui, tool, speed, message, dialog, actions)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        map.onResume()
        running = true
        handler.removeCallbacks(loop)
        handler.postDelayed(loop, 900)
    }

    override fun onPause() {
        super.onPause()
        map.onPause()
        running = false
        handler.removeCallbacks(loop)
        save()
    }

    private fun save() {
        prefs.edit().putString("save", city.serialize()).apply()
    }

    private fun startNewCity() {
        city = City(System.currentTimeMillis())
        map.city = city
        map.centerCamera()
        tool = Tool.Look
        map.tool = Tool.Look
        refresh()
        save()
    }

    private fun act(x: Int, y: Int, tap: Boolean) {
        val error = when (val t = map.tool) {
            Tool.Look -> { if (tap) info(x, y); return }
            Tool.Bulldoze -> city.bulldoze(x, y)
            is Tool.Build -> city.place(x, y, t.kind)
        }
        // При рисовании пальцем занятые клетки молча пропускаем
        if (error != null && (tap || error.startsWith("Не хватает"))) {
            show(Message(EventType.INFO, error))
        }
        refresh()
    }

    private fun info(x: Int, y: Int) {
        val i = city.idx(x, y)
        val k = city.kind[i]
        if (k == Kind.EMPTY) {
            val land = when (city.terrain[i]) { Terrain.WATER -> "Река"; Terrain.FOREST -> "Лес"; else -> "Свободный участок" }
            show(Message(EventType.INFO, land))
            return
        }
        var s = k.title
        if (k.isZone) {
            s += " · уровень ${city.level[i]}/3"
            s += if (city.hasRoad(x, y)) "" else " · нет дороги"
            s += if (city.powered[i]) "" else " · нет света"
            s += if (city.watered[i]) "" else " · нет воды"
            if (k == Kind.RES) s += " · привлекательность ${city.appeal(x, y)}%"
        }
        if (city.fire[i] > 0) s += " · горит"
        show(Message(EventType.INFO, s))
    }

    private fun show(m: Message) {
        message = m
        handler.removeCallbacks(hideMessage)
        handler.postDelayed(hideMessage, 3500)
    }

    private fun refresh() {
        if (city.events.isNotEmpty()) {
            // Значок берём от самого важного события
            val main = city.events.firstOrNull { it.type != EventType.BUDGET } ?: city.events.first()
            show(Message(main.type, city.events.joinToString("\n") { it.text }))
            city.events.clear()
        }
        val month = city.day / City.DAYS_PER_MONTH
        val next = City.LEVEL_POP.getOrNull(city.cityLevel)
        val previous = City.LEVEL_POP[city.cityLevel - 1]
        val progress = if (next == null) 1f else (city.population - previous).toFloat() / (next - previous)
        ui = UiState(
            money = city.money,
            population = city.population,
            happiness = city.happiness,
            cityLevel = city.cityLevel,
            levelProgress = progress.coerceIn(0f, 1f),
            nextLevelPopulation = next,
            date = "${MONTHS[month % 12]}, год ${month / 12 + 1}",
            power = "${city.powerUse}/${city.powerCap}",
            water = "${city.waterUse}/${city.waterCap}",
            demandR = city.demandR,
            demandC = city.demandC,
            demandI = city.demandI,
            quest = City.QUESTS.getOrNull(city.quest)?.let { "${it.text} (+${it.reward} ₽)" },
            tax = city.tax,
            income = city.income(),
            expenses = city.expenses(),
        )
        if (city.day % City.DAYS_PER_MONTH == 0 && city.day > 0) save()
        map.sync()
    }

    companion object {
        private val MONTHS = arrayOf("янв", "фев", "мар", "апр", "май", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")
    }
}
