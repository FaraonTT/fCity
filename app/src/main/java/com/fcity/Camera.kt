package com.fcity

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Орбитальная камера. Клетка карты (x, y) занимает квадрат [x, x+1] × [y, y+1]
 * в плоскости XZ, ось Y смотрит вверх. Матрицы хранятся по столбцам, как в OpenGL.
 */
data class Camera(
    val targetX: Float,
    val targetZ: Float,
    val yaw: Float = 45f,
    val pitch: Float = 48f,
    val distance: Float = 22f,
) {
    private fun eyeOffset(): FloatArray {
        val a = Math.toRadians(yaw.toDouble())
        val p = Math.toRadians(pitch.toDouble())
        return floatArrayOf(
            (cos(p) * sin(a)).toFloat() * distance,
            sin(p).toFloat() * distance,
            (cos(p) * cos(a)).toFloat() * distance,
        )
    }

    fun eye(): FloatArray {
        val o = eyeOffset()
        return floatArrayOf(targetX + o[0], o[1], targetZ + o[2])
    }

    /** Базис камеры: вправо, вверх, вперёд. */
    private fun basis(): Array<FloatArray> {
        val o = eyeOffset()
        val f = normalize(floatArrayOf(-o[0], -o[1], -o[2]))
        val r = normalize(cross(f, floatArrayOf(0f, 1f, 0f)))
        val u = cross(r, f)
        return arrayOf(r, u, f)
    }

    /** Матрица «проекция × вид». */
    fun matrix(aspect: Float): FloatArray {
        val (r, u, f) = basis()
        val e = eye()
        val view = floatArrayOf(
            r[0], u[0], -f[0], 0f,
            r[1], u[1], -f[1], 0f,
            r[2], u[2], -f[2], 0f,
            -dot(r, e), -dot(u, e), dot(f, e), 1f,
        )
        val near = maxOf(0.3f, distance * 0.1f)
        val far = distance + 120f
        val t = 1f / tan(Math.toRadians(FOV / 2.0)).toFloat()
        val proj = floatArrayOf(
            t / aspect, 0f, 0f, 0f,
            0f, t, 0f, 0f,
            0f, 0f, (far + near) / (near - far), -1f,
            0f, 0f, 2f * far * near / (near - far), 0f,
        )
        return multiply(proj, view)
    }

    /** Точка земли (x, z) под пикселем экрана; null, если луч уходит в небо. */
    fun pick(sx: Float, sy: Float, width: Int, height: Int): Pair<Float, Float>? {
        if (width <= 0 || height <= 0) return null
        val (r, u, f) = basis()
        val t = tan(Math.toRadians(FOV / 2.0)).toFloat()
        val nx = (2f * sx / width - 1f) * t * width / height
        val ny = (1f - 2f * sy / height) * t
        val dir = FloatArray(3) { f[it] + r[it] * nx + u[it] * ny }
        if (dir[1] > -0.02f) return null
        val e = eye()
        val k = -e[1] / dir[1]
        return (e[0] + dir[0] * k) to (e[2] + dir[2] * k)
    }

    companion object {
        const val FOV = 45.0
        const val MIN_DISTANCE = 6f
        const val MAX_DISTANCE = 65f
        const val MIN_PITCH = 25f
        const val MAX_PITCH = 85f

        fun multiply(a: FloatArray, b: FloatArray) = FloatArray(16) { i ->
            val col = i / 4
            val row = i % 4
            var s = 0f
            for (k in 0..3) s += a[k * 4 + row] * b[col * 4 + k]
            s
        }

        private fun dot(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

        private fun cross(a: FloatArray, b: FloatArray) = floatArrayOf(
            a[1] * b[2] - a[2] * b[1],
            a[2] * b[0] - a[0] * b[2],
            a[0] * b[1] - a[1] * b[0],
        )

        private fun normalize(v: FloatArray): FloatArray {
            val l = sqrt(dot(v, v))
            return floatArrayOf(v[0] / l, v[1] / l, v[2] / l)
        }
    }
}
