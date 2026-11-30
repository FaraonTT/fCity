package com.fcity

import kotlin.math.abs
import kotlin.random.Random

/** Декоративные машины, ездящие по дорогам. */
class Traffic(seed: Long = 1) {
    private class Car(var x: Int, var y: Int, var nx: Int, var ny: Int, var t: Float, val color: Int, val speed: Float)

    private val rnd = Random(seed)
    private val cars = ArrayList<Car>()
    val count get() = cars.size

    private fun next(s: Snapshot, x: Int, y: Int, px: Int, py: Int): Pair<Int, Int>? {
        val all = DIRS.map { x + it.first to y + it.second }.filter { s.isRoad(it.first, it.second) }
        val forward = all.filter { it.first != px || it.second != py }
        return forward.ifEmpty { all }.randomOrNull(rnd)
    }

    fun update(s: Snapshot, dt: Float) {
        cars.removeAll { !s.isRoad(it.x, it.y) || !s.isRoad(it.nx, it.ny) }
        val roads = s.kind.indices.filter { s.kind[it] == Kind.ROAD }
        val wanted = minOf(roads.size / 4, 3 + s.population / 25, MAX_CARS)
        while (cars.size > wanted) cars.removeAt(cars.size - 1)
        if (cars.size < wanted) {
            val i = roads.random(rnd)
            val x = i % s.size
            val y = i / s.size
            val to = next(s, x, y, -1, -1)
            if (to != null) cars.add(Car(x, y, to.first, to.second, 0f, COLORS.random(rnd), 0.9f + rnd.nextFloat() * 0.8f))
        }
        for (c in cars) {
            c.t += dt * c.speed
            while (c.t >= 1f) {
                c.t -= 1f
                val to = next(s, c.nx, c.ny, c.x, c.y) ?: break
                c.x = c.nx; c.y = c.ny
                c.nx = to.first; c.ny = to.second
            }
        }
    }

    fun draw(m: Mesh) {
        for (c in cars) {
            val dx = c.nx - c.x
            val dz = c.ny - c.y
            val t = c.t.coerceIn(0f, 1f)
            // Правостороннее движение: смещение вправо от направления
            val x = c.x + 0.5f + dx * t - dz * 0.15f
            val z = c.y + 0.5f + dz * t + dx * 0.15f
            val lx = if (abs(dx) > 0) 0.15f else 0.08f
            val lz = if (abs(dz) > 0) 0.15f else 0.08f
            m.box(x - lx, 0.055f, z - lz, x + lx, 0.13f, z + lz, c.color)
            m.box(x - lx * 0.55f, 0.13f, z - lz * 0.75f, x + lx * 0.55f, 0.19f, z + lz * 0.75f, 0xBFE3F5)
        }
    }

    companion object {
        const val MAX_CARS = 60
        private val DIRS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        private val COLORS = listOf(0xE53935, 0x1E88E5, 0xFDD835, 0xFFFFFF, 0x37474F, 0x8E24AA, 0xFB8C00)
    }
}
