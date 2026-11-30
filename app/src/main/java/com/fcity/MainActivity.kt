package com.fcity

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var city: City
    private lateinit var map: CityView
    private lateinit var stats: TextView
    private lateinit var demand: TextView
    private lateinit var questView: TextView
    private lateinit var hint: TextView
    private lateinit var message: TextView
    private val toolButtons = ArrayList<Pair<Tool, TextView>>()
    private val speedButtons = ArrayList<TextView>()
    private val handler = Handler(Looper.getMainLooper())
    private var speed = 1
    private var running = false
    private var lastError = ""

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

    private val hideMessage = Runnable { message.visibility = View.GONE; lastError = "" }

    private val prefs get() = getSharedPreferences("fcity", Context.MODE_PRIVATE)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int) = GradientDrawable().apply {
        setColor(color)
        setCornerRadius(dp(14).toFloat())
    }

    private fun text(size: Float, color: Int = Color.WHITE) = TextView(this).apply {
        textSize = size
        setTextColor(color)
    }

    private fun button(label: String, onClick: () -> Unit) = text(13f).apply {
        text = label
        gravity = Gravity.CENTER
        minWidth = dp(56)
        setPadding(dp(12), dp(8), dp(12), dp(8))
        background = rounded(BUTTON)
        isClickable = true
        setOnClickListener { onClick() }
    }

    private fun spaced(w: Int = WRAP_CONTENT) =
        LinearLayout.LayoutParams(w, WRAP_CONTENT).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val saved = prefs.getString("save", null)?.let { City.deserialize(it) }
        city = saved ?: City(System.currentTimeMillis())
        map = CityView(this, city)
        map.onTap = { x, y -> act(x, y, true) }
        map.onPaint = { x, y -> act(x, y, false) }

        val root = FrameLayout(this)
        root.setBackgroundColor(PANEL)
        root.addView(map, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(PANEL)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        stats = text(15f)
        demand = text(13f, Color.rgb(190, 210, 230))
        questView = text(13f, Color.rgb(255, 214, 102))
        top.addView(stats)
        top.addView(demand)
        top.addView(questView)

        val controls = LinearLayout(this)
        listOf("⏸" to 0, "▶" to 1, "⏩" to 2).forEach { (label, value) ->
            val b = button(label) { speed = value; selectSpeed() }
            speedButtons.add(b)
            controls.addView(b, spaced())
        }
        controls.addView(button("💰 Налог") { taxDialog() }, spaced())
        controls.addView(button("☰") { menuDialog() }, spaced())
        top.addView(HorizontalScrollView(this).apply { addView(controls) })

        message = text(14f).apply {
            background = rounded(PANEL)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        val topColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        topColumn.addView(top, spaced(MATCH_PARENT))
        topColumn.addView(message, spaced(MATCH_PARENT))
        root.addView(topColumn, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.TOP))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(PANEL)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        hint = text(12f, Color.rgb(190, 210, 230)).apply { setPadding(dp(6), 0, dp(6), dp(2)) }
        val tools = LinearLayout(this)
        fun addTool(tool: Tool, label: String) {
            val b = button(label) { selectTool(tool) }
            toolButtons.add(tool to b)
            tools.addView(b, spaced())
        }
        addTool(Tool.Look, "✋\nОбзор")
        for (k in Kind.values()) if (k != Kind.EMPTY) addTool(Tool.Build(k), "${ICONS.getValue(k)}\n${k.title}")
        addTool(Tool.Bulldoze, "🚜\nСнос")
        bottom.addView(hint)
        bottom.addView(HorizontalScrollView(this).apply { addView(tools) })
        root.addView(bottom, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))

        val cameraButtons = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listOf<Pair<String, () -> Unit>>(
            "⟲" to { map.rotate(-45f) },
            "⟳" to { map.rotate(45f) },
            "▲" to { map.tilt(10f) },
            "▼" to { map.tilt(-10f) },
        ).forEach { (label, action) ->
            cameraButtons.addView(button(label, action).apply { textSize = 18f }, spaced(dp(56)))
        }
        root.addView(cameraButtons, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.END or Gravity.CENTER_VERTICAL))

        // Отступы под системные панели (edge-to-edge на Android 15+)
        root.setOnApplyWindowInsetsListener { _, insets ->
            @Suppress("DEPRECATION")
            run {
                topColumn.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, 0)
                (bottom.layoutParams as FrameLayout.LayoutParams).setMargins(
                    insets.systemWindowInsetLeft, 0, insets.systemWindowInsetRight, insets.systemWindowInsetBottom,
                )
            }
            (cameraButtons.layoutParams as FrameLayout.LayoutParams).rightMargin = insets.systemWindowInsetRight
            bottom.requestLayout()
            insets
        }
        setContentView(root)

        selectTool(Tool.Look)
        selectSpeed()
        refresh()
        if (saved == null) help()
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

    private fun selectTool(tool: Tool) {
        map.tool = tool
        toolButtons.forEach { (t, b) -> b.background = rounded(if (t == tool) SELECTED else BUTTON) }
        hint.text = when (tool) {
            Tool.Look -> "Палец — двигать, два пальца — масштаб и поворот, тап — инфо"
            Tool.Bulldoze -> "Снос: ${City.BULLDOZE_COST} ₽ · ведите пальцем · два пальца — камера"
            is Tool.Build -> {
                val k = tool.kind
                val lock = if (k.unlock > city.cityLevel) " · 🔒 с уровня ${k.unlock}" else ""
                val up = if (k.upkeep > 0) " · ${k.upkeep} ₽/мес" else ""
                val extra = when {
                    k.isZone -> " · до 2 клеток от дороги"
                    k == Kind.PUMP -> " · только у воды"
                    k.radius > 0 -> " · радиус ${k.radius}"
                    else -> ""
                }
                "${k.title}: ${k.cost} ₽$up$extra$lock · " +
                    if (k == Kind.ROAD || k.isZone) "ведите пальцем" else "наведите и отпустите"
            }
        }
    }

    private fun selectSpeed() {
        speedButtons.forEachIndexed { i, b -> b.background = rounded(if (i == speed) SELECTED else BUTTON) }
    }

    private fun act(x: Int, y: Int, tap: Boolean) {
        val error = when (val t = map.tool) {
            Tool.Look -> { if (tap) info(x, y); return }
            Tool.Bulldoze -> city.bulldoze(x, y)
            is Tool.Build -> city.place(x, y, t.kind)
        }
        if (error != null) {
            // При рисовании пальцем занятые клетки молча пропускаем
            if ((tap || error.startsWith("Не хватает")) && error != lastError) {
                lastError = error
                show(error)
            }
        }
        refresh()
    }

    private fun info(x: Int, y: Int) {
        val i = city.idx(x, y)
        val k = city.kind[i]
        if (k == Kind.EMPTY) {
            show(when (city.terrain[i]) { Terrain.WATER -> "Река"; Terrain.FOREST -> "Лес"; else -> "Свободный участок" })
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
        if (city.fire[i] > 0) s += " · ГОРИТ"
        show(s)
    }

    private fun show(s: String) {
        message.text = s
        message.visibility = View.VISIBLE
        handler.removeCallbacks(hideMessage)
        handler.postDelayed(hideMessage, 3500)
    }

    private fun bar(v: Float): String {
        val n = (v.coerceIn(0f, 1f) * 5 + 0.5f).toInt()
        return "▮".repeat(n) + "▯".repeat(5 - n)
    }

    private fun refresh() {
        val month = city.day / City.DAYS_PER_MONTH
        stats.text = "💵 ${city.money} ₽   👥 ${city.population}   🙂 ${city.happiness}%\n" +
            "⭐ Ур. ${city.cityLevel}   📅 ${MONTHS[month % 12]}, год ${month / 12 + 1}   " +
            "⚡ ${city.powerUse}/${city.powerCap}   💧 ${city.waterUse}/${city.waterCap}"
        demand.text = "Спрос: Ж ${bar(city.demandR)}  Т ${bar(city.demandC)}  З ${bar(city.demandI)}"
        val q = City.QUESTS.getOrNull(city.quest)
        questView.text = if (q != null) "🎯 ${q.text} (+${q.reward} ₽)" else "🏆 Все задания выполнены!"
        if (city.events.isNotEmpty()) {
            show(city.events.joinToString("\n"))
            city.events.clear()
        }
        if (city.day % City.DAYS_PER_MONTH == 0 && city.day > 0) save()
        map.sync()
    }

    private fun taxDialog() {
        val rates = (3..18 step 3).toList()
        AlertDialog.Builder(this)
            .setTitle("Налог ${city.tax}% · доход ${city.income()} ₽, расходы ${city.expenses()} ₽ в месяц")
            .setItems(rates.map { "$it%" }.toTypedArray()) { _, i ->
                city.tax = rates[i]
                city.recalc()
                refresh()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun menuDialog() {
        AlertDialog.Builder(this)
            .setTitle("fCity")
            .setItems(arrayOf("Как играть", "Проверить пожарную службу (поджог)", "Новый город")) { _, i ->
                when (i) {
                    0 -> help()
                    1 -> { if (!city.ignite()) show("Пока гореть нечему"); refresh() }
                    else -> confirmNew()
                }
            }
            .show()
    }

    private fun confirmNew() {
        AlertDialog.Builder(this)
            .setTitle("Начать новый город?")
            .setMessage("Текущий город будет удалён.")
            .setPositiveButton("Начать") { _, _ ->
                city = City(System.currentTimeMillis())
                map.city = city
                map.centerCamera()
                selectTool(Tool.Look)
                refresh()
                save()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun help() {
        AlertDialog.Builder(this)
            .setTitle("Добро пожаловать в fCity!")
            .setMessage(
                "1. Проложите дороги.\n" +
                    "2. Поставьте электростанцию.\n" +
                    "3. Разметьте жильё, торговлю и заводы не дальше 2 клеток от дороги.\n" +
                    "4. Постройте водокачку у реки — без воды дома не растут выше 1 уровня.\n\n" +
                    "Камера: два пальца двигают, приближают и вращают карту, кнопки ▲▼ меняют наклон.\n" +
                    "Дороги и зоны рисуются пальцем. Здание: держите палец, выберите место по зелёному силуэту и отпустите.\n\n" +
                    "Следите за спросом (Ж/Т/З) и счастьем. Заводы и электростанции загрязняют округу — " +
                    "держите жильё подальше. Выполняйте задания и повышайте уровень города, чтобы открыть новые здания.",
            )
            .setPositiveButton("Играть", null)
            .show()
    }

    companion object {
        private val PANEL = Color.argb(225, 18, 28, 40)
        private val BUTTON = Color.rgb(42, 58, 76)
        private val SELECTED = Color.rgb(38, 128, 112)
        private val MONTHS = arrayOf("янв", "фев", "мар", "апр", "май", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")
        private val ICONS = mapOf(
            Kind.ROAD to "🛣", Kind.RES to "🏠", Kind.COM to "🏬", Kind.IND to "🏭", Kind.POWER to "⚡",
            Kind.PUMP to "💧", Kind.PARK to "🌳", Kind.FIRE to "🚒", Kind.POLICE to "🚓",
            Kind.SCHOOL to "🏫", Kind.HOSPITAL to "🏥",
        )
    }
}
