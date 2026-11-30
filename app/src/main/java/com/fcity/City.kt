package com.fcity

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class Terrain { GRASS, WATER, FOREST }

enum class Kind(val title: String, val cost: Int, val upkeep: Int, val unlock: Int, val radius: Int = 0) {
    EMPTY("Пусто", 0, 0, 1),
    ROAD("Дорога", 20, 1, 1),
    RES("Жильё", 50, 0, 1),
    COM("Торговля", 60, 0, 1),
    IND("Заводы", 60, 0, 1),
    POWER("Электростанция", 1500, 80, 1),
    PUMP("Водокачка", 800, 40, 1),
    PARK("Парк", 200, 8, 2, 4),
    FIRE("Пожарные", 1200, 70, 2, 9),
    POLICE("Полиция", 1200, 70, 3, 9),
    SCHOOL("Школа", 2000, 120, 4, 9),
    HOSPITAL("Больница", 3000, 180, 5, 11);

    val isZone get() = this == RES || this == COM || this == IND
}

enum class EventType { INFO, FIRE, EXTINGUISHED, LEVEL, QUEST, BUDGET }

class GameEvent(val type: EventType, val text: String)

class Quest(val text: String, val reward: Int, val done: (City) -> Boolean)

class City(val seed: Long, val size: Int = SIZE) {
    val terrain = Array(size * size) { Terrain.GRASS }
    val kind = Array(size * size) { Kind.EMPTY }
    val level = IntArray(size * size)
    val fire = IntArray(size * size)
    val powered = BooleanArray(size * size)
    val watered = BooleanArray(size * size)

    var money = 20000
    var day = 0
    var tax = 9
    var cityLevel = 1
    var quest = 0

    var population = 0; private set
    var comJobs = 0; private set
    var indJobs = 0; private set
    var happiness = 60; private set
    var demandR = 1f; private set
    var demandC = 0.5f; private set
    var demandI = 0.8f; private set
    var powerUse = 0; private set
    var powerCap = 0; private set
    var waterUse = 0; private set
    var waterCap = 0; private set
    var lastBalance = 0; private set

    /** Сообщения для игрока, UI забирает и очищает. */
    val events = ArrayList<GameEvent>()
    private var rnd = Random(seed)

    init {
        generate()
        recalc()
    }

    fun idx(x: Int, y: Int) = y * size + x
    fun inside(x: Int, y: Int) = x >= 0 && y >= 0 && x < size && y < size

    private fun generate() {
        val g = Random(seed)
        // Извилистая река
        var rx = size / 5 + g.nextInt(size / 8)
        for (y in 0 until size) {
            rx = (rx + g.nextInt(3) - 1).coerceIn(2, size - 5)
            for (dx in 0..2) terrain[idx(rx + dx, y)] = Terrain.WATER
        }
        // Леса
        repeat(size / 3) {
            val cx = g.nextInt(size)
            val cy = g.nextInt(size)
            val r = 1 + g.nextInt(3)
            for (y in cy - r..cy + r) for (x in cx - r..cx + r) {
                if (inside(x, y) && abs(x - cx) + abs(y - cy) <= r + 1 && g.nextFloat() < 0.7f &&
                    terrain[idx(x, y)] == Terrain.GRASS
                ) terrain[idx(x, y)] = Terrain.FOREST
            }
        }
    }

    private fun nearWater(x: Int, y: Int): Boolean {
        for (dy in -1..1) for (dx in -1..1) {
            if (inside(x + dx, y + dy) && terrain[idx(x + dx, y + dy)] == Terrain.WATER) return true
        }
        return false
    }

    /** Зданию нужна дорога не дальше двух клеток. */
    fun hasRoad(x: Int, y: Int): Boolean {
        for (dy in -2..2) for (dx in -2..2) {
            if (inside(x + dx, y + dy) && kind[idx(x + dx, y + dy)] == Kind.ROAD) return true
        }
        return false
    }

    fun costOf(x: Int, y: Int, k: Kind): Int {
        val t = terrain[idx(x, y)]
        var c = k.cost
        if (t == Terrain.WATER && k == Kind.ROAD) c *= 4
        if (t == Terrain.FOREST) c += 15
        return c
    }

    /** Можно ли строить: null — да, иначе причина отказа. Город не меняется. */
    fun check(x: Int, y: Int, k: Kind): String? {
        if (!inside(x, y) || k == Kind.EMPTY) return "Вне карты"
        val i = idx(x, y)
        if (kind[i] != Kind.EMPTY) return "Клетка занята"
        if (k.unlock > cityLevel) return "Откроется на уровне ${k.unlock}"
        if (terrain[i] == Terrain.WATER && k != Kind.ROAD) return "На воде можно строить только мост"
        if (k == Kind.PUMP && !nearWater(x, y)) return "Водокачку ставят у реки"
        val c = costOf(x, y, k)
        if (money < c) return "Не хватает денег: нужно $c ₽"
        return null
    }

    /** null — успех, иначе причина отказа. */
    fun place(x: Int, y: Int, k: Kind): String? {
        check(x, y, k)?.let { return it }
        val i = idx(x, y)
        money -= costOf(x, y, k)
        if (terrain[i] == Terrain.FOREST) terrain[i] = Terrain.GRASS
        kind[i] = k
        level[i] = 0
        recalc()
        return null
    }

    fun bulldoze(x: Int, y: Int): String? {
        if (!inside(x, y)) return "Вне карты"
        val i = idx(x, y)
        if (kind[i] == Kind.EMPTY && terrain[i] != Terrain.FOREST) return "Нечего сносить"
        if (money < BULLDOZE_COST) return "Не хватает денег"
        money -= BULLDOZE_COST
        if (kind[i] == Kind.EMPTY) terrain[i] = Terrain.GRASS else clear(i)
        recalc()
        return null
    }

    private fun clear(i: Int) {
        kind[i] = Kind.EMPTY
        level[i] = 0
        fire[i] = 0
    }

    fun covered(x: Int, y: Int, k: Kind): Boolean {
        val r = k.radius
        for (cy in max(0, y - r)..min(size - 1, y + r)) for (cx in max(0, x - r)..min(size - 1, x + r)) {
            val i = idx(cx, cy)
            if (kind[i] == k && fire[i] == 0 && abs(cx - x) + abs(cy - y) <= r) return true
        }
        return false
    }

    private fun pollution(x: Int, y: Int): Int {
        var p = 0
        for (dy in -4..4) for (dx in -4..4) {
            if (!inside(x + dx, y + dy) || abs(dx) + abs(dy) > 4) continue
            val i = idx(x + dx, y + dy)
            if (kind[i] == Kind.IND && level[i] > 0) p += 4 + level[i] * 2
            if (kind[i] == Kind.POWER) p += 18
        }
        return min(p, 35)
    }

    /** Привлекательность жилой клетки, 0..100. */
    fun appeal(x: Int, y: Int): Int {
        var v = 55 + (9 - tax) * 3 - pollution(x, y)
        if (covered(x, y, Kind.PARK)) v += 15
        if (nearWater(x, y)) v += 5
        if (covered(x, y, Kind.FIRE)) v += 5
        if (covered(x, y, Kind.POLICE)) v += 10 else if (population > 250) v -= 8
        if (covered(x, y, Kind.SCHOOL)) v += 12
        if (covered(x, y, Kind.HOSPITAL)) v += 10
        return v.coerceIn(0, 100)
    }

    fun recalc() {
        powerCap = kind.indices.count { kind[it] == Kind.POWER && fire[it] == 0 } * POWER_PER_PLANT
        waterCap = kind.indices.count { kind[it] == Kind.PUMP && fire[it] == 0 } * WATER_PER_PUMP
        var pu = 0
        var wu = 0
        var pop = 0
        var cj = 0
        var ij = 0
        var happySum = 0L
        for (i in kind.indices) {
            val k = kind[i]
            powered[i] = false
            watered[i] = false
            if (!k.isZone) continue
            val use = max(1, level[i] * 2)
            if (pu + use <= powerCap) { powered[i] = true }
            if (wu + use <= waterCap) { watered[i] = true }
            pu += use
            wu += use
            when (k) {
                Kind.RES -> {
                    val people = RES_POP[level[i]]
                    pop += people
                    if (people > 0) happySum += people.toLong() * appeal(i % size, i / size)
                }
                Kind.COM -> cj += COM_JOBS[level[i]]
                else -> ij += IND_JOBS[level[i]]
            }
        }
        powerUse = pu
        waterUse = wu
        population = pop
        comJobs = cj
        indJobs = ij
        happiness = if (pop > 0) (happySum / pop).toInt() else 60
        val taxEffect = (9 - tax) * 0.08f
        demandR = (((cj + ij) * 1.7f + 60 - pop) / 60f + taxEffect).coerceIn(-1f, 1f)
        demandC = ((pop * 0.35f + 10 - cj) / 30f + taxEffect).coerceIn(-1f, 1f)
        demandI = ((pop * 0.45f + 24 - ij) / 40f + taxEffect).coerceIn(-1f, 1f)
    }

    /** Один игровой день. */
    fun tick() {
        day++
        recalc()
        grow()
        burn()
        if (population > 150 && rnd.nextFloat() < 0.006f) ignite()
        recalc()
        if (day % DAYS_PER_MONTH == 0) budget()
        progress()
    }

    private fun grow() {
        var r = demandR
        var c = demandC
        var ind = demandI
        val order = kind.indices.filter { kind[it].isZone && fire[it] == 0 }.shuffled(rnd)
        var changes = 0
        val limit = 2 + order.size / 25
        for (i in order) {
            if (changes >= limit) break
            if (rnd.nextFloat() > 0.25f) continue
            val x = i % size
            val y = i / size
            val k = kind[i]
            val d = when (k) { Kind.RES -> r; Kind.COM -> c; else -> ind }
            val road = hasRoad(x, y)
            val look = if (k == Kind.RES) appeal(x, y) else 60
            if (!road || !powered[i] || (k == Kind.RES && look < 20) || (level[i] > 1 && !watered[i])) {
                if (level[i] > 0 && rnd.nextFloat() < 0.35f) { level[i]--; changes++ }
                continue
            }
            if (d > 0.05f && level[i] < 3) {
                val next = level[i] + 1
                val ok = when {
                    next == 1 -> true
                    !watered[i] -> false
                    k != Kind.RES -> population >= if (next == 2) 100 else 450
                    else -> look >= if (next == 2) 55 else 75
                }
                if (ok) {
                    level[i] = next
                    changes++
                    // Спрос уменьшается сразу, чтобы город не перестраивался за один день
                    when (k) { Kind.RES -> r -= 0.15f; Kind.COM -> c -= 0.2f; else -> ind -= 0.2f }
                }
            } else if (d < -0.8f && level[i] > 0 && rnd.nextFloat() < 0.1f) {
                level[i]--
                changes++
            }
        }
    }

    fun ignite(): Boolean {
        val targets = kind.indices.filter { kind[it].isZone && level[it] > 0 && fire[it] == 0 }
        if (targets.isEmpty()) return false
        fire[targets.random(rnd)] = 1
        events.add(GameEvent(EventType.FIRE, "В городе пожар!"))
        return true
    }

    private fun burn() {
        val spread = ArrayList<Int>()
        for (i in kind.indices) {
            if (fire[i] == 0) continue
            val x = i % size
            val y = i / size
            fire[i]++
            if (covered(x, y, Kind.FIRE)) {
                if (fire[i] > 3) { fire[i] = 0; events.add(GameEvent(EventType.EXTINGUISHED, "Пожарные потушили огонь")) }
                continue
            }
            if (rnd.nextFloat() < 0.05f) {
                for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                    if (!inside(x + dx, y + dy)) continue
                    val n = idx(x + dx, y + dy)
                    if (kind[n].isZone && level[n] > 0 && fire[n] == 0) { spread.add(n); break }
                }
            }
            if (fire[i] > 12) { clear(i); events.add(GameEvent(EventType.FIRE, "Здание сгорело дотла")) }
        }
        for (i in spread) if (kind[i] != Kind.EMPTY) fire[i] = 1
    }

    fun income(): Int = ((population * 1.4f + comJobs * 1.8f + indJobs * 1.6f) * tax / 9f).toInt()
    fun expenses(): Int = kind.sumOf { it.upkeep }

    private fun budget() {
        lastBalance = income() - expenses()
        money += lastBalance
        events.add(GameEvent(EventType.BUDGET, "Итоги месяца: ${if (lastBalance >= 0) "+" else ""}$lastBalance ₽"))
    }

    private fun progress() {
        while (cityLevel < LEVEL_POP.size && population >= LEVEL_POP[cityLevel]) {
            cityLevel++
            val bonus = cityLevel * 1500
            money += bonus
            events.add(GameEvent(EventType.LEVEL, "Уровень города $cityLevel! Бонус $bonus ₽"))
        }
        val q = QUESTS.getOrNull(quest) ?: return
        if (q.done(this)) {
            money += q.reward
            quest++
            events.add(GameEvent(EventType.QUEST, "Задание выполнено: +${q.reward} ₽"))
        }
    }

    fun count(k: Kind) = kind.count { it == k }

    fun serialize(): String = buildString {
        append("1;$seed;$size;$money;$day;$tax;$cityLevel;$quest;")
        for (i in kind.indices) {
            append(terrain[i].ordinal).append('.').append(kind[i].ordinal).append('.')
            append(level[i]).append('.').append(fire[i]).append(',')
        }
    }

    companion object {
        const val SIZE = 40
        const val DAYS_PER_MONTH = 30
        const val BULLDOZE_COST = 10
        const val POWER_PER_PLANT = 150
        const val WATER_PER_PUMP = 120
        val RES_POP = intArrayOf(0, 6, 16, 36)
        val COM_JOBS = intArrayOf(0, 4, 10, 22)
        val IND_JOBS = intArrayOf(0, 6, 14, 28)
        val LEVEL_POP = intArrayOf(0, 50, 180, 450, 1000, 2200)

        val QUESTS = listOf(
            Quest("Постройте 8 клеток дороги", 500) { it.count(Kind.ROAD) >= 8 },
            Quest("Постройте электростанцию", 500) { it.count(Kind.POWER) >= 1 },
            Quest("Заселите 30 жителей", 1000) { it.population >= 30 },
            Quest("Создайте 20 рабочих мест", 1000) { it.comJobs + it.indJobs >= 20 },
            Quest("Поставьте водокачку у реки", 800) { it.count(Kind.PUMP) >= 1 },
            Quest("Разбейте 2 парка (уровень 2)", 1200) { it.count(Kind.PARK) >= 2 },
            Quest("Постройте пожарную часть", 1500) { it.count(Kind.FIRE) >= 1 },
            Quest("Население 300", 2500) { it.population >= 300 },
            Quest("Счастье 70 при населении 400", 3000) { it.population >= 400 && it.happiness >= 70 },
            Quest("Откройте школу (уровень 4)", 3000) { it.count(Kind.SCHOOL) >= 1 },
            Quest("Население 1500", 6000) { it.population >= 1500 },
            Quest("Мегаполис: 3000 жителей", 15000) { it.population >= 3000 },
        )

        fun deserialize(data: String): City? = try {
            val p = data.split(';')
            require(p[0] == "1")
            val city = City(p[1].toLong(), p[2].toInt())
            city.money = p[3].toInt()
            city.day = p[4].toInt()
            city.tax = p[5].toInt()
            city.cityLevel = p[6].toInt()
            city.quest = p[7].toInt()
            val cells = p[8].split(',').filter { it.isNotEmpty() }
            require(cells.size == city.size * city.size)
            cells.forEachIndexed { i, s ->
                val f = s.split('.').map { it.toInt() }
                city.terrain[i] = Terrain.values()[f[0]]
                city.kind[i] = Kind.values()[f[1]]
                city.level[i] = f[2]
                city.fire[i] = f[3]
            }
            city.recalc()
            city
        } catch (e: RuntimeException) {
            null
        }
    }
}
