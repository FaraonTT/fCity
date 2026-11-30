package com.fcity

/** Неизменяемая копия города для потока отрисовки. */
class Snapshot(
    val size: Int,
    val cityId: Long,
    val terrain: Array<Terrain>,
    val kind: Array<Kind>,
    val level: IntArray,
    val fire: IntArray,
    /** Что мешает зоне расти: одна из констант WARN_*. */
    val warn: IntArray,
    val population: Int,
) {
    fun inside(x: Int, y: Int) = x >= 0 && y >= 0 && x < size && y < size
    fun isRoad(x: Int, y: Int) = inside(x, y) && kind[y * size + x] == Kind.ROAD
    fun isWater(x: Int, y: Int) = inside(x, y) && terrain[y * size + x] == Terrain.WATER

    companion object {
        const val WARN_NONE = 0
        const val WARN_ROAD = 1
        const val WARN_POWER = 2
        const val WARN_WATER = 3

        fun of(c: City) = Snapshot(
            c.size, c.seed, c.terrain.copyOf(), c.kind.copyOf(), c.level.copyOf(), c.fire.copyOf(),
            IntArray(c.size * c.size) { i ->
                when {
                    !c.kind[i].isZone -> WARN_NONE
                    !c.hasRoad(i % c.size, i / c.size) -> WARN_ROAD
                    !c.powered[i] -> WARN_POWER
                    !c.watered[i] && c.level[i] >= 1 -> WARN_WATER
                    else -> WARN_NONE
                }
            },
            c.population,
        )
    }
}
