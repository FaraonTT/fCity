package com.fcity

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Набор треугольников: на вершину 9 чисел — позиция, нормаль, цвет. */
class Mesh {
    var data = FloatArray(1024)
        private set
    var size = 0
        private set
    val vertexCount get() = size / STRIDE

    /** Преобразование по высоте — для анимации стройки. */
    var scaleY = 1f

    fun clear() {
        size = 0
        scaleY = 1f
    }

    private fun vertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, color: Int) {
        if (size + STRIDE > data.size) data = data.copyOf(data.size * 2)
        data[size++] = x
        data[size++] = if (y > 0f) y * scaleY else y
        data[size++] = z
        data[size++] = nx
        data[size++] = ny
        data[size++] = nz
        data[size++] = (color shr 16 and 255) / 255f
        data[size++] = (color shr 8 and 255) / 255f
        data[size++] = (color and 255) / 255f
    }

    /** Треугольник; нормаль вычисляется и разворачивается наружу от точки (ix, iy, iz). */
    fun triangle(a: FloatArray, b: FloatArray, c: FloatArray, color: Int, ix: Float, iy: Float, iz: Float) {
        val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
        val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val l = sqrt(nx * nx + ny * ny + nz * nz)
        if (l < 1e-9f) return
        val sign = if (nx * (a[0] - ix) + ny * (a[1] - iy) + nz * (a[2] - iz) < 0) -1f else 1f
        nx *= sign / l; ny *= sign / l; nz *= sign / l
        for (p in arrayOf(a, b, c)) vertex(p[0], p[1], p[2], nx, ny, nz, color)
    }

    /** Горизонтальный прямоугольник на высоте y. */
    fun plane(x0: Float, z0: Float, x1: Float, z1: Float, y: Float, color: Int) {
        vertex(x0, y, z0, 0f, 1f, 0f, color); vertex(x0, y, z1, 0f, 1f, 0f, color); vertex(x1, y, z1, 0f, 1f, 0f, color)
        vertex(x0, y, z0, 0f, 1f, 0f, color); vertex(x1, y, z1, 0f, 1f, 0f, color); vertex(x1, y, z0, 0f, 1f, 0f, color)
    }

    private fun face(
        color: Int, nx: Float, nz: Float,
        ax: Float, az: Float, bx: Float, bz: Float, y0: Float, y1: Float,
    ) {
        vertex(ax, y0, az, nx, 0f, nz, color); vertex(bx, y0, bz, nx, 0f, nz, color); vertex(bx, y1, bz, nx, 0f, nz, color)
        vertex(ax, y0, az, nx, 0f, nz, color); vertex(bx, y1, bz, nx, 0f, nz, color); vertex(ax, y1, az, nx, 0f, nz, color)
    }

    /** Параллелепипед без дна. */
    fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, color: Int) {
        face(color, 0f, 1f, x0, z1, x1, z1, y0, y1)
        face(color, 0f, -1f, x1, z0, x0, z0, y0, y1)
        face(color, 1f, 0f, x1, z1, x1, z0, y0, y1)
        face(color, -1f, 0f, x0, z0, x0, z1, y0, y1)
        plane(x0, z0, x1, z1, y1, color)
    }

    /** Полоса окон по всем четырём стенам параллелепипеда. */
    fun windows(x0: Float, z0: Float, x1: Float, z1: Float, y0: Float, y1: Float, color: Int) {
        val e = 0.006f
        val m = (x1 - x0) * 0.12f
        face(color, 0f, 1f, x0 + m, z1 + e, x1 - m, z1 + e, y0, y1)
        face(color, 0f, -1f, x1 - m, z0 - e, x0 + m, z0 - e, y0, y1)
        face(color, 1f, 0f, x1 + e, z1 - m, x1 + e, z0 + m, y0, y1)
        face(color, -1f, 0f, x0 - e, z0 + m, x0 - e, z1 - m, y0, y1)
    }

    /** Многогранник с вершиной: sides = 4 даёт крышу-пирамиду, 7 — крону дерева. */
    fun cone(x: Float, y: Float, z: Float, radius: Float, height: Float, sides: Int, color: Int, turn: Float = 0f) {
        val top = floatArrayOf(x, y + height, z)
        for (i in 0 until sides) {
            val a = (i + turn) * TAU / sides
            val b = (i + 1 + turn) * TAU / sides
            triangle(
                floatArrayOf(x + cos(a) * radius, y, z + sin(a) * radius),
                floatArrayOf(x + cos(b) * radius, y, z + sin(b) * radius),
                top, color, x, y + height * 0.25f, z,
            )
        }
    }

    fun cylinder(x: Float, y: Float, z: Float, radius: Float, height: Float, sides: Int, color: Int) {
        val top = y + height
        for (i in 0 until sides) {
            val a = i * TAU / sides
            val b = (i + 1) * TAU / sides
            val ax = x + cos(a) * radius; val az = z + sin(a) * radius
            val bx = x + cos(b) * radius; val bz = z + sin(b) * radius
            val n = (a + b) / 2
            face(color, cos(n), sin(n), ax, az, bx, bz, y, top)
            triangle(floatArrayOf(ax, top, az), floatArrayOf(bx, top, bz), floatArrayOf(x, top, z), color, x, y, z)
        }
    }

    companion object {
        const val STRIDE = 9
        private const val TAU = 6.2831855f
    }
}
