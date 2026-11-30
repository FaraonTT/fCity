package com.fcity

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot

sealed class Tool {
    object Look : Tool()
    object Bulldoze : Tool()
    data class Build(val kind: Kind) : Tool()
}

/**
 * 3D-карта и управление.
 * Один палец: в режиме обзора двигает камеру, при строительстве — строит.
 * Два пальца: перемещение, щипок — масштаб, поворот пальцев — вращение.
 */
@SuppressLint("ViewConstructor")
class CityView(context: Context, city: City) : GLSurfaceView(context) {
    var city: City = city
    var tool: Tool = Tool.Look
        set(value) {
            field = value
            renderer.ghost = null
        }
    var onTap: (Int, Int) -> Unit = { _, _ -> }
    var onPaint: (Int, Int) -> Unit = { _, _ -> }

    private val renderer = CityRenderer()
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var span = 0f
    private var angle = 0f
    private var multiTouch = false
    private var dragging = false
    private var lastCell: Pair<Int, Int>? = null

    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        centerCamera()
        sync()
    }

    /** Передаёт текущее состояние города на отрисовку. */
    fun sync() {
        renderer.snapshot = Snapshot.of(city)
    }

    fun centerCamera() {
        renderer.camera = Camera(city.size / 2f, city.size / 2f)
    }

    private fun moveCamera(c: Camera) {
        val max = city.size.toFloat()
        renderer.camera = c.copy(
            targetX = c.targetX.coerceIn(0f, max),
            targetZ = c.targetZ.coerceIn(0f, max),
            pitch = c.pitch.coerceIn(Camera.MIN_PITCH, Camera.MAX_PITCH),
            distance = c.distance.coerceIn(Camera.MIN_DISTANCE, Camera.MAX_DISTANCE),
        )
    }

    fun rotate(degrees: Float) = moveCamera(renderer.camera.let { it.copy(yaw = (it.yaw + degrees) % 360f) })
    fun tilt(degrees: Float) = moveCamera(renderer.camera.let { it.copy(pitch = it.pitch + degrees) })

    /** Сдвигает камеру так, чтобы точка земли следовала за пальцем. */
    private fun pan(fromX: Float, fromY: Float, toX: Float, toY: Float) {
        val c = renderer.camera
        val a = c.pick(fromX, fromY, width, height) ?: return
        val b = c.pick(toX, toY, width, height) ?: return
        moveCamera(
            c.copy(
                targetX = c.targetX + (a.first - b.first).coerceIn(-5f, 5f),
                targetZ = c.targetZ + (a.second - b.second).coerceIn(-5f, 5f),
            ),
        )
    }

    private fun cellAt(sx: Float, sy: Float): Pair<Int, Int>? {
        val p = renderer.camera.pick(sx, sy, width, height) ?: return null
        val x = floor(p.first).toInt()
        val y = floor(p.second).toInt()
        return if (city.inside(x, y)) x to y else null
    }

    /** Дороги, зоны и снос «рисуются» пальцем, остальное ставится по отпусканию. */
    private fun paints(): Boolean {
        val t = tool
        return t == Tool.Bulldoze || (t is Tool.Build && (t.kind == Kind.ROAD || t.kind.isZone))
    }

    private fun preview(cell: Pair<Int, Int>?) {
        val t = tool
        renderer.ghost = when {
            cell == null || t == Tool.Look -> null
            t is Tool.Build -> Ghost(cell.first, cell.second, t.kind, city.check(cell.first, cell.second, t.kind) == null)
            else -> Ghost(cell.first, cell.second, null, false)
        }
    }

    /** Строит все клетки на пути пальца без разрывов и диагональных щелей. */
    private fun paintTo(cell: Pair<Int, Int>) {
        var (x, y) = lastCell ?: cell.also { onPaint(it.first, it.second) }
        while (x != cell.first || y != cell.second) {
            if (abs(cell.first - x) >= abs(cell.second - y)) x += if (cell.first > x) 1 else -1
            else y += if (cell.second > y) 1 else -1
            onPaint(x, y)
        }
        lastCell = cell
    }

    private fun fingers(e: MotionEvent, skip: Int = -1): FloatArray {
        val ids = (0 until e.pointerCount).filter { it != skip }
        val a = ids[0]
        val b = ids.getOrElse(1) { a }
        val dx = e.getX(b) - e.getX(a)
        val dy = e.getY(b) - e.getY(a)
        return floatArrayOf((e.getX(a) + e.getX(b)) / 2, (e.getY(a) + e.getY(b)) / 2, hypot(dx, dy), atan2(dy, dx))
    }

    private fun remember(f: FloatArray) {
        lastX = f[0]
        lastY = f[1]
        span = f[2]
        angle = f[3]
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val slop = 10 * resources.displayMetrics.density
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                multiTouch = false
                dragging = false
                lastCell = null
                downX = e.x
                downY = e.y
                lastX = e.x
                lastY = e.y
                preview(cellAt(e.x, e.y))
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                multiTouch = true
                renderer.ghost = null
                remember(fingers(e))
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (e.pointerCount > 2) remember(fingers(e, e.actionIndex))
                else {
                    val rest = if (e.actionIndex == 0) 1 else 0
                    lastX = e.getX(rest)
                    lastY = e.getY(rest)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (e.pointerCount > 1) {
                    val f = fingers(e)
                    pan(lastX, lastY, f[0], f[1])
                    var turn = Math.toDegrees((f[3] - angle).toDouble()).toFloat()
                    if (turn > 180f) turn -= 360f
                    if (turn < -180f) turn += 360f
                    val c = renderer.camera
                    val zoom = if (f[2] > slop && span > slop) span / f[2] else 1f
                    moveCamera(c.copy(yaw = (c.yaw + turn) % 360f, distance = c.distance * zoom))
                    remember(f)
                } else if (!multiTouch) {
                    if (hypot(e.x - downX, e.y - downY) > slop) dragging = true
                    if (tool == Tool.Look) {
                        if (dragging) pan(lastX, lastY, e.x, e.y)
                    } else {
                        val cell = cellAt(e.x, e.y)
                        if (dragging && paints() && cell != null) {
                            if (lastCell == null) cellAt(downX, downY)?.let { paintTo(it) }
                            paintTo(cell)
                        }
                        preview(cell)
                    }
                    lastX = e.x
                    lastY = e.y
                }
            }
            MotionEvent.ACTION_UP -> {
                if (!multiTouch) {
                    val cell = cellAt(e.x, e.y)
                    // Здание ставится там, где отпустили палец; зоны и дороги — по тапу
                    if (cell != null && lastCell == null && (!dragging || (tool != Tool.Look && !paints()))) {
                        onTap(cell.first, cell.second)
                    }
                }
                renderer.ghost = null
            }
            MotionEvent.ACTION_CANCEL -> renderer.ghost = null
        }
        return true
    }
}
