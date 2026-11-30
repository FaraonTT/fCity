package com.fcity

import kotlin.math.sin

/** 3D-модели клеток. Всё собирается из простых фигур. */
object Models {
    private const val GRASS_A = 0x7CB85C
    private const val GRASS_B = 0x74AE56
    private const val DIRT = 0x8D6E4F
    private const val WATER = 0x3E8CCA
    private const val ASPHALT = 0x545860
    private const val SIDEWALK = 0xB9B7AE
    private const val GLASS = 0xCDE8FF
    private const val WHITE = 0xECECF0
    private const val CONCRETE = 0xA9A9A4
    const val WATER_Y = -0.16f

    fun zoneColor(k: Kind) = when (k) {
        Kind.RES -> 0x56C86E
        Kind.COM -> 0x5096EB
        else -> 0xE8B83C
    }

    fun ground(m: Mesh, s: Snapshot, x: Int, y: Int) {
        val fx = x.toFloat()
        val fz = y.toFloat()
        if (s.isWater(x, y)) {
            m.plane(fx, fz, fx + 1, fz + 1, WATER_Y, if ((x * 7 + y * 3) % 5 == 0) 0x4696D2 else WATER)
            return
        }
        m.plane(fx, fz, fx + 1, fz + 1, 0f, if ((x + y) % 2 == 0) GRASS_A else GRASS_B)
        // Обрывы у реки и по краю карты
        fun cliff(dx: Int, dy: Int) = !s.inside(x + dx, y + dy) || s.isWater(x + dx, y + dy)
        fun depth(dx: Int, dy: Int) = if (s.inside(x + dx, y + dy)) WATER_Y else -0.8f
        if (cliff(0, 1)) wall(m, fx, fz + 1, fx + 1, fz + 1, depth(0, 1), fx + 0.5f, fz + 0.5f)
        if (cliff(0, -1)) wall(m, fx, fz, fx + 1, fz, depth(0, -1), fx + 0.5f, fz + 0.5f)
        if (cliff(1, 0)) wall(m, fx + 1, fz, fx + 1, fz + 1, depth(1, 0), fx + 0.5f, fz + 0.5f)
        if (cliff(-1, 0)) wall(m, fx, fz, fx, fz + 1, depth(-1, 0), fx + 0.5f, fz + 0.5f)
    }

    private fun wall(m: Mesh, ax: Float, az: Float, bx: Float, bz: Float, low: Float, ix: Float, iz: Float) {
        val a = floatArrayOf(ax, 0f, az)
        val b = floatArrayOf(bx, 0f, bz)
        val c = floatArrayOf(bx, low, bz)
        val d = floatArrayOf(ax, low, az)
        m.triangle(a, b, c, DIRT, ix, low / 2, iz)
        m.triangle(a, c, d, DIRT, ix, low / 2, iz)
    }

    /** Всё, что стоит на клетке: лес, дорога или здание. */
    fun content(m: Mesh, s: Snapshot, x: Int, y: Int) {
        val i = y * s.size + x
        val k = s.kind[i]
        val fx = x.toFloat()
        val fz = y.toFloat()
        // Стабильный вариант внешнего вида для клетки
        val variant = (x * 31 + y * 17) % 3
        when (k) {
            Kind.EMPTY -> if (s.terrain[i] == Terrain.FOREST) {
                tree(m, fx + 0.28f, fz + 0.3f, 1f + variant * 0.12f)
                tree(m, fx + 0.74f, fz + 0.38f, 0.8f)
                tree(m, fx + 0.45f, fz + 0.76f, 0.95f)
            }
            Kind.ROAD -> road(m, s, x, y)
            else -> building(m, k, s.level[i], variant, fx, fz)
        }
    }

    fun building(m: Mesh, k: Kind, level: Int, variant: Int, fx: Float, fz: Float) {
        // Блок в координатах клетки (0..1)
        fun block(x0: Float, z0: Float, x1: Float, z1: Float, y0: Float, y1: Float, color: Int) =
            m.box(fx + x0, y0, fz + z0, fx + x1, y1, fz + z1, color)
        fun tower(x0: Float, z0: Float, x1: Float, z1: Float, y0: Float, y1: Float, color: Int, glass: Int = GLASS) {
            block(x0, z0, x1, z1, y0, y1, color)
            var h = y0 + 0.1f
            while (h + 0.14f < y1) {
                m.windows(fx + x0, fz + z0, fx + x1, fz + z1, h, h + 0.11f, glass)
                h += 0.24f
            }
        }
        fun lot(color: Int) = m.plane(fx + 0.05f, fz + 0.05f, fx + 0.95f, fz + 0.95f, 0.016f, color)

        if (k.isZone) {
            lot(zoneColor(k))
            if (level == 0) {
                m.plane(fx + 0.13f, fz + 0.13f, fx + 0.87f, fz + 0.87f, 0.032f, 0xA8C98A)
                block(0.46f, 0.46f, 0.54f, 0.54f, 0f, 0.18f, zoneColor(k))
                return
            }
            m.plane(fx + 0.11f, fz + 0.11f, fx + 0.89f, fz + 0.89f, 0.032f, SIDEWALK)
        } else lot(if (k == Kind.PARK) 0x96D06E else CONCRETE)

        when (k) {
            Kind.RES -> {
                val wallColor = intArrayOf(0xEBD7B4, 0xDEA58C, 0xBECDDE)[variant]
                val roof = intArrayOf(0xAA4A3E, 0x6D4C41, 0x455A64)[variant]
                if (level == 1) {
                    block(0.24f, 0.26f, 0.7f, 0.72f, 0f, 0.3f, wallColor)
                    m.windows(fx + 0.24f, fz + 0.26f, fx + 0.7f, fz + 0.72f, 0.1f, 0.21f, GLASS)
                    m.cone(fx + 0.47f, 0.3f, fz + 0.49f, 0.38f, 0.24f, 4, roof, 0.5f)
                    block(0.57f, 0.33f, 0.64f, 0.4f, 0.3f, 0.55f, 0x8E6A5A)
                    tree(m, fx + 0.8f, fz + 0.8f, 0.55f)
                } else {
                    val h = if (level == 2) 0.85f + variant * 0.1f else 1.7f + variant * 0.25f
                    tower(0.2f, 0.2f, 0.8f, 0.8f, 0f, h, wallColor)
                    block(0.17f, 0.17f, 0.83f, 0.83f, h, h + 0.06f, roof)
                    block(0.38f, 0.38f, 0.58f, 0.58f, h + 0.06f, h + 0.2f, CONCRETE)
                }
            }
            Kind.COM -> {
                val c = intArrayOf(0x5C9ECE, 0x6EBEBA, 0x8C82CD)[variant]
                when (level) {
                    1 -> {
                        tower(0.17f, 0.2f, 0.83f, 0.74f, 0f, 0.38f, WHITE, 0x6FB7E8)
                        block(0.13f, 0.7f, 0.87f, 0.87f, 0.27f, 0.32f, 0xEC645A)
                        block(0.3f, 0.3f, 0.7f, 0.42f, 0.38f, 0.5f, c)
                    }
                    2 -> {
                        tower(0.18f, 0.18f, 0.82f, 0.82f, 0f, 1.1f + variant * 0.12f, c)
                        block(0.3f, 0.3f, 0.7f, 0.7f, 1.1f + variant * 0.12f, 1.22f + variant * 0.12f, WHITE)
                    }
                    else -> {
                        val h = 2.2f + variant * 0.35f
                        tower(0.16f, 0.16f, 0.84f, 0.84f, 0f, 0.5f, WHITE)
                        tower(0.24f, 0.24f, 0.76f, 0.76f, 0.5f, h, c)
                        tower(0.33f, 0.33f, 0.67f, 0.67f, h, h + 0.55f, c)
                        m.cylinder(fx + 0.5f, h + 0.55f, fz + 0.5f, 0.015f, 0.45f, 5, WHITE)
                    }
                }
            }
            Kind.IND -> {
                val h = 0.24f + level * 0.14f
                block(0.14f, 0.34f, 0.86f, 0.84f, 0f, h, 0xB0A088)
                if (level > 1) m.windows(fx + 0.14f, fz + 0.34f, fx + 0.86f, fz + 0.84f, h - 0.17f, h - 0.07f, 0xFFE9A8)
                for (n in 0 until 3) block(0.16f + n * 0.24f, 0.38f, 0.32f + n * 0.24f, 0.8f, h, h + 0.09f, 0x8D8272)
                for (n in 0 until level) {
                    val cx = fx + 0.24f + n * 0.24f
                    m.cylinder(cx, 0f, fz + 0.22f, 0.07f, h + 0.5f, 7, 0x96604C)
                    m.cylinder(cx, h + 0.5f, fz + 0.22f, 0.078f, 0.07f, 7, 0xD8D0C4)
                }
            }
            Kind.PARK -> {
                m.cylinder(fx + 0.5f, 0f, fz + 0.5f, 0.22f, 0.07f, 10, CONCRETE)
                m.cylinder(fx + 0.5f, 0f, fz + 0.5f, 0.18f, 0.085f, 10, 0x60B4E4)
                m.cylinder(fx + 0.5f, 0f, fz + 0.5f, 0.03f, 0.25f, 6, WHITE)
                tree(m, fx + 0.2f, fz + 0.22f, 0.85f)
                tree(m, fx + 0.8f, fz + 0.24f, 0.7f)
                tree(m, fx + 0.22f, fz + 0.8f, 0.75f)
                block(0.66f, 0.74f, 0.86f, 0.8f, 0f, 0.09f, 0x8D6E4F)
            }
            Kind.POWER -> {
                block(0.12f, 0.45f, 0.62f, 0.88f, 0f, 0.46f, 0xAA7869)
                m.windows(fx + 0.12f, fz + 0.45f, fx + 0.62f, fz + 0.88f, 0.18f, 0.32f, 0xFFE9A8)
                m.cylinder(fx + 0.74f, 0f, fz + 0.3f, 0.17f, 0.85f, 10, 0xC4C4CA)
                m.cylinder(fx + 0.74f, 0.85f, fz + 0.3f, 0.185f, 0.09f, 10, 0xD9534F)
                m.cylinder(fx + 0.3f, 0f, fz + 0.24f, 0.07f, 1.15f, 8, 0xB5B5BB)
                // Знак напряжения
                block(0.72f, 0.66f, 0.88f, 0.82f, 0f, 0.26f, 0xF5D033)
            }
            Kind.PUMP -> {
                for ((px, pz) in listOf(0.32f to 0.32f, 0.68f to 0.32f, 0.32f to 0.68f, 0.68f to 0.68f))
                    m.cylinder(fx + px, 0f, fz + pz, 0.03f, 0.62f, 5, 0x78828C)
                m.cylinder(fx + 0.5f, 0.55f, fz + 0.5f, 0.28f, 0.38f, 12, 0x5AAFDC)
                m.cone(fx + 0.5f, 0.93f, fz + 0.5f, 0.31f, 0.18f, 12, WHITE)
                block(0.1f, 0.74f, 0.3f, 0.9f, 0f, 0.18f, CONCRETE)
            }
            Kind.FIRE -> {
                tower(0.14f, 0.24f, 0.66f, 0.78f, 0f, 0.55f, 0xD6463A)
                tower(0.66f, 0.24f, 0.86f, 0.48f, 0f, 1.1f, 0xB93A30)
                m.cone(fx + 0.76f, 1.1f, fz + 0.36f, 0.18f, 0.2f, 4, WHITE, 0.5f)
                for (n in 0 until 2) block(0.19f + n * 0.23f, 0.76f, 0.36f + n * 0.23f, 0.795f, 0f, 0.27f, WHITE)
            }
            Kind.POLICE -> {
                tower(0.16f, 0.2f, 0.84f, 0.76f, 0f, 0.65f, 0x3C5CB4)
                block(0.13f, 0.17f, 0.87f, 0.79f, 0.65f, 0.71f, WHITE)
                block(0.36f, 0.42f, 0.49f, 0.52f, 0.71f, 0.8f, 0xE53935)
                block(0.51f, 0.42f, 0.64f, 0.52f, 0.71f, 0.8f, 0x1E88E5)
            }
            Kind.SCHOOL -> {
                tower(0.12f, 0.16f, 0.88f, 0.5f, 0f, 0.6f, 0xDE9644)
                tower(0.12f, 0.5f, 0.38f, 0.86f, 0f, 0.45f, 0xE8AA5C)
                m.cone(fx + 0.5f, 0.6f, fz + 0.33f, 0.2f, 0.28f, 4, 0x8E4A32, 0.5f)
                m.cylinder(fx + 0.72f, 0f, fz + 0.72f, 0.012f, 0.75f, 4, WHITE)
                block(0.73f, 0.715f, 0.9f, 0.725f, 0.6f, 0.73f, 0xE53935)
            }
            Kind.HOSPITAL -> {
                tower(0.14f, 0.18f, 0.86f, 0.74f, 0f, 1.15f, WHITE, 0x8CC8F0)
                // Красный крест на крыше
                block(0.44f, 0.3f, 0.56f, 0.62f, 1.15f, 1.19f, 0xE53935)
                block(0.34f, 0.4f, 0.66f, 0.52f, 1.15f, 1.2f, 0xE53935)
                block(0.35f, 0.72f, 0.65f, 0.9f, 0.28f, 0.34f, 0xE53935)
            }
            Kind.EMPTY, Kind.ROAD -> {}
        }
    }

    fun tree(m: Mesh, x: Float, z: Float, k: Float) {
        m.cylinder(x, 0f, z, 0.035f * k, 0.18f * k, 5, 0x704E32)
        m.cone(x, 0.14f * k, z, 0.19f * k, 0.34f * k, 7, 0x2E7D46)
        m.cone(x, 0.32f * k, z, 0.14f * k, 0.3f * k, 7, 0x489650, 0.5f)
    }

    private fun road(m: Mesh, s: Snapshot, x: Int, y: Int) {
        val fx = x.toFloat()
        val fz = y.toFloat()
        val bridge = s.isWater(x, y)
        val n = s.isRoad(x, y - 1)
        val so = s.isRoad(x, y + 1)
        val w = s.isRoad(x - 1, y)
        val e = s.isRoad(x + 1, y)
        if (bridge) {
            m.box(fx, -0.06f, fz, fx + 1, 0.004f, fz + 1, 0x967C64)
            m.box(fx + 0.42f, WATER_Y, fz + 0.42f, fx + 0.58f, -0.06f, fz + 0.58f, 0x7A6552)
        }
        m.plane(fx, fz, fx + 1, fz + 1, 0.018f, SIDEWALK)
        fun asphalt(x0: Float, z0: Float, x1: Float, z1: Float) = m.plane(fx + x0, fz + z0, fx + x1, fz + z1, 0.034f, ASPHALT)
        asphalt(0.18f, 0.18f, 0.82f, 0.82f)
        if (n) asphalt(0.18f, 0f, 0.82f, 0.18f)
        if (so) asphalt(0.18f, 0.82f, 0.82f, 1f)
        if (w) asphalt(0f, 0.18f, 0.18f, 0.82f)
        if (e) asphalt(0.82f, 0.18f, 1f, 0.82f)
        // Разметка
        fun line(x0: Float, z0: Float, x1: Float, z1: Float) = m.plane(fx + x0, fz + z0, fx + x1, fz + z1, 0.05f, 0xF0DC78)
        if (n) line(0.485f, 0.04f, 0.515f, 0.3f)
        if (so) line(0.485f, 0.7f, 0.515f, 0.96f)
        if (w) line(0.04f, 0.485f, 0.3f, 0.515f)
        if (e) line(0.7f, 0.485f, 0.96f, 0.515f)
    }

    /** Строительный кран, пока здание растёт. */
    fun crane(m: Mesh, fx: Float, fz: Float, height: Float, time: Float) {
        val h = height + 0.5f
        m.box(fx + 0.87f, 0f, fz + 0.87f, fx + 0.93f, h, fz + 0.93f, 0xF5B82E)
        val reach = 0.45f + 0.15f * sin(time * 3f)
        m.box(fx + 0.9f - reach, h, fz + 0.88f, fx + 1.0f, h + 0.05f, fz + 0.92f, 0xF5B82E)
        m.box(fx + 0.91f - reach, h - 0.25f, fz + 0.895f, fx + 0.922f - reach, h, fz + 0.907f, 0x333333)
    }

    fun flames(m: Mesh, fx: Float, fz: Float, time: Float) {
        for ((n, p) in listOf(0.3f to 0.35f, 0.68f to 0.5f, 0.42f to 0.72f).withIndex()) {
            val wave = sin(time * 9f + n * 2.1f)
            val h = 0.65f + 0.2f * wave
            m.cone(fx + p.first, 0.1f, fz + p.second, 0.2f, h, 5, 0xF05A14, time + n)
            m.cone(fx + p.first, 0.15f, fz + p.second + 0.04f, 0.12f, h * 1.1f, 5, 0xFFCD28, -time)
            // Дым поднимается вверх
            val rise = (time * 0.8f + n * 0.33f) % 1f
            val r = 0.07f + rise * 0.1f
            m.box(fx + p.first - r, 0.9f + rise * 1.3f, fz + p.second - r, fx + p.first + r, 0.9f + rise * 1.3f + r * 1.5f, fz + p.second + r, 0x5A5A5E)
        }
    }

    /** Значок над зданием, которому чего-то не хватает. */
    fun warning(m: Mesh, fx: Float, fz: Float, kind: Int, level: Int, time: Float) {
        val color = when (kind) { Snapshot.WARN_ROAD -> 0xEF5350; Snapshot.WARN_POWER -> 0xFFE033; else -> 0x29B6F6 }
        val y = floatArrayOf(0.55f, 0.95f, 1.6f, 3.4f)[level] + 0.07f * sin(time * 4f)
        m.cone(fx + 0.5f, y + 0.14f, fz + 0.5f, 0.12f, 0.16f, 4, color)
        m.cone(fx + 0.5f, y + 0.14f, fz + 0.5f, 0.12f, -0.16f, 4, color)
    }
}
