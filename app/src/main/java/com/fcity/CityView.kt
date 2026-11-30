package com.fcity

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.floor
import kotlin.math.sin

sealed class Tool {
    object Look : Tool()
    object Bulldoze : Tool()
    data class Build(val kind: Kind) : Tool()
}

/** Изометрическая карта: рисование, камера и касания. */
@SuppressLint("ViewConstructor")
class CityView(context: Context, var city: City) : View(context) {
    var tool: Tool = Tool.Look
    var onTap: (Int, Int) -> Unit = { _, _ -> }
    var onPaint: (Int, Int) -> Unit = { _, _ -> }

    private val hw = 48f
    private val hh = 24f
    private var zoom = 0f
    private var camX = 0f
    private var camY = 0f
    private var lastCell = -1
    private var painting = false
    private var multiTouch = false
    private var focusX = 0f
    private var focusY = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    fun centerCamera() {
        camX = 0f
        camY = city.size * hh
        invalidate()
    }

    private val scaler = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            val old = zoom
            zoom = (zoom * d.scaleFactor).coerceIn(0.35f, 4f)
            // Точка под пальцами остаётся на месте
            camX += (d.focusX - width / 2f) * (1 / old - 1 / zoom)
            camY += (d.focusY - height / 2f) * (1 / old - 1 / zoom)
            invalidate()
            return true
        }
    })

    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            cellAt(e.x, e.y)?.let { (x, y) -> onTap(x, y) }
            return true
        }

        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
            if (tool == Tool.Look && !multiTouch) pan(-dx, -dy)
            return true
        }
    })

    private fun pan(dx: Float, dy: Float) {
        val limitX = city.size * hw
        camX = (camX - dx / zoom).coerceIn(-limitX, limitX)
        camY = (camY - dy / zoom).coerceIn(0f, city.size * hh * 2)
        invalidate()
    }

    private fun cellAt(sx: Float, sy: Float): Pair<Int, Int>? {
        val wx = (sx - width / 2f) / zoom + camX
        val wy = (sy - height / 2f) / zoom + camY
        val x = floor((wx / hw + wy / hh) / 2).toInt()
        val y = floor((wy / hh - wx / hw) / 2).toInt()
        return if (city.inside(x, y)) x to y else null
    }

    /** Дороги и снос можно «рисовать» пальцем; здания ставятся по одному тапу. */
    private fun canDrag(): Boolean {
        val t = tool
        return t == Tool.Bulldoze || (t is Tool.Build && (t.kind == Kind.ROAD || t.kind.isZone))
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        scaler.onTouchEvent(e)
        val fx = (0 until e.pointerCount).sumOf { e.getX(it).toDouble() }.toFloat() / e.pointerCount
        val fy = (0 until e.pointerCount).sumOf { e.getY(it).toDouble() }.toFloat() / e.pointerCount
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                multiTouch = false
                painting = false
                lastCell = -1
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                multiTouch = true
                focusX = fx
                focusY = fy
            }
            MotionEvent.ACTION_POINTER_UP -> {
                // Пересчитываем центр без поднятого пальца, чтобы камера не прыгала
                var sx = 0f
                var sy = 0f
                for (p in 0 until e.pointerCount) if (p != e.actionIndex) { sx += e.getX(p); sy += e.getY(p) }
                focusX = sx / (e.pointerCount - 1)
                focusY = sy / (e.pointerCount - 1)
            }
            MotionEvent.ACTION_MOVE -> {
                if (e.pointerCount > 1) {
                    pan(fx - focusX, fy - focusY)
                    focusX = fx
                    focusY = fy
                } else if (!multiTouch && canDrag()) {
                    val slop = 12 * resources.displayMetrics.density
                    val startX = downX
                    val startY = downY
                    if (!painting && (e.x - startX) * (e.x - startX) + (e.y - startY) * (e.y - startY) > slop * slop) {
                        painting = true
                        paintCell(startX, startY)
                    }
                    if (painting) paintCell(e.x, e.y)
                }
            }
        }
        if (e.actionMasked == MotionEvent.ACTION_DOWN) { downX = e.x; downY = e.y }
        if (!painting) gestures.onTouchEvent(e)
        return true
    }

    private var downX = 0f
    private var downY = 0f

    private fun paintCell(sx: Float, sy: Float) {
        val (x, y) = cellAt(sx, sy) ?: return
        val i = city.idx(x, y)
        if (i != lastCell) {
            lastCell = i
            onPaint(x, y)
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (zoom == 0f) {
            zoom = resources.displayMetrics.density * 0.65f
            centerCamera()
        }
        canvas.drawColor(Color.rgb(24, 40, 56))
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(zoom, zoom)
        canvas.translate(-camX, -camY)

        val marginX = width / 2f / zoom + hw * 2
        val marginY = height / 2f / zoom + 160f
        // Сначала дальние клетки (по диагоналям), потом ближние
        for (s in 0..2 * (city.size - 1)) {
            val cy = s * hh
            if (cy < camY - marginY || cy > camY + marginY) continue
            for (x in maxOf(0, s - city.size + 1)..minOf(s, city.size - 1)) {
                val y = s - x
                val cx = (x - y) * hw
                if (cx < camX - marginX || cx > camX + marginX) continue
                drawCell(canvas, x, y, cx, cy)
            }
        }
        canvas.restore()
    }

    private fun quad(c: Canvas, color: Int, vararg p: Float) {
        path.rewind()
        path.moveTo(p[0], p[1])
        var i = 2
        while (i < p.size) { path.lineTo(p[i], p[i + 1]); i += 2 }
        path.close()
        paint.style = Paint.Style.FILL
        paint.color = color
        c.drawPath(path, paint)
    }

    private fun shade(color: Int, f: Float) = Color.rgb(
        (Color.red(color) * f).toInt().coerceIn(0, 255),
        (Color.green(color) * f).toInt().coerceIn(0, 255),
        (Color.blue(color) * f).toInt().coerceIn(0, 255),
    )

    /** Ромб в долях клетки: центр (u,v) и половина стороны r. */
    private fun tile(c: Canvas, cx: Float, cy: Float, u: Float, v: Float, r: Float, color: Int, lift: Float = 0f) {
        fun px(a: Float, b: Float) = cx + (a - b) * hw
        fun py(a: Float, b: Float) = cy + (a + b) * hh - lift
        quad(
            c, color,
            px(u - r, v - r), py(u - r, v - r), px(u + r, v - r), py(u + r, v - r),
            px(u + r, v + r), py(u + r, v + r), px(u - r, v + r), py(u - r, v + r),
        )
    }

    /** Коробка здания высотой h с окнами. */
    private fun box(c: Canvas, cx: Float, cy: Float, u: Float, v: Float, r: Float, h: Float, color: Int, windows: Boolean = true, base: Float = 0f) {
        val ox = cx + (u - v) * hw
        val oy = cy + (u + v) * hh - base
        val w = r * 2 * hw
        val d = r * 2 * hh
        quad(c, shade(color, 0.72f), ox - w, oy, ox, oy + d, ox, oy + d - h, ox - w, oy - h)
        quad(c, shade(color, 0.9f), ox, oy + d, ox + w, oy, ox + w, oy - h, ox, oy + d - h)
        quad(c, shade(color, 1.12f), ox - w, oy - h, ox, oy - d - h, ox + w, oy - h, ox, oy + d - h)
        if (!windows) return
        var z = 6f
        while (z + 6f < h) {
            for (t in floatArrayOf(0.18f, 0.58f)) {
                val lx = ox - w + w * t
                val ly = oy + d * t - z
                quad(c, Color.rgb(204, 232, 255), lx, ly, lx + w * 0.22f, ly + d * 0.22f, lx + w * 0.22f, ly + d * 0.22f - 5f, lx, ly - 5f)
                val rx = ox + w * t
                val ry = oy + d - d * t - z
                quad(c, Color.rgb(224, 242, 255), rx, ry, rx + w * 0.22f, ry - d * 0.22f, rx + w * 0.22f, ry - d * 0.22f - 5f, rx, ry - 5f)
            }
            z += 11f
        }
    }

    private fun tree(c: Canvas, cx: Float, cy: Float, u: Float, v: Float) {
        val x = cx + (u - v) * hw
        val y = cy + (u + v) * hh
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(112, 78, 50)
        c.drawRect(x - 2f, y - 8f, x + 2f, y, paint)
        paint.color = Color.rgb(38, 112, 62)
        c.drawCircle(x, y - 13f, 9f, paint)
        paint.color = Color.rgb(72, 150, 80)
        c.drawCircle(x - 2f, y - 16f, 5f, paint)
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, size: Float, color: Int = Color.WHITE) {
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.textSize = size
        paint.textAlign = Paint.Align.CENTER
        paint.isFakeBoldText = true
        c.drawText(text, x, y, paint)
    }

    private fun drawCell(c: Canvas, x: Int, y: Int, cx: Float, cy: Float) {
        val i = city.idx(x, y)
        val k = city.kind[i]
        val water = city.terrain[i] == Terrain.WATER
        val ground = when {
            water -> if ((x * 7 + y * 3) % 5 == 0) Color.rgb(70, 150, 210) else Color.rgb(62, 140, 202)
            (x + y) % 2 == 0 -> Color.rgb(124, 184, 92)
            else -> Color.rgb(116, 176, 86)
        }
        tile(c, cx, cy, 0.5f, 0.5f, 0.5f, ground)

        if (k == Kind.EMPTY) {
            if (city.terrain[i] == Terrain.FOREST) {
                tree(c, cx, cy, 0.3f, 0.35f)
                tree(c, cx, cy, 0.75f, 0.3f)
                tree(c, cx, cy, 0.55f, 0.75f)
            }
            return
        }
        if (k == Kind.ROAD) { drawRoad(c, x, y, cx, cy, water); return }

        val lv = city.level[i]
        // Один и тот же вариант внешнего вида для клетки
        val variant = (x * 31 + y * 17) % 3
        when (k) {
            Kind.RES, Kind.COM, Kind.IND -> {
                val zoneColor = when (k) {
                    Kind.RES -> Color.rgb(86, 200, 110)
                    Kind.COM -> Color.rgb(80, 150, 235)
                    else -> Color.rgb(232, 184, 60)
                }
                tile(c, cx, cy, 0.5f, 0.5f, 0.45f, zoneColor)
                tile(c, cx, cy, 0.5f, 0.5f, 0.38f, shade(ground, 1.08f))
                if (lv == 0) {
                    tile(c, cx, cy, 0.5f, 0.5f, 0.12f, zoneColor)
                } else drawBuilding(c, k, lv, variant, cx, cy)
            }
            Kind.PARK -> {
                tile(c, cx, cy, 0.5f, 0.5f, 0.42f, Color.rgb(150, 208, 110))
                tile(c, cx, cy, 0.5f, 0.5f, 0.18f, Color.rgb(96, 180, 228))
                tree(c, cx, cy, 0.2f, 0.3f)
                tree(c, cx, cy, 0.8f, 0.35f)
                tree(c, cx, cy, 0.35f, 0.8f)
            }
            Kind.POWER -> {
                tile(c, cx, cy, 0.5f, 0.5f, 0.45f, Color.rgb(150, 150, 150))
                box(c, cx, cy, 0.4f, 0.55f, 0.27f, 24f, Color.rgb(170, 120, 105))
                box(c, cx, cy, 0.7f, 0.3f, 0.09f, 55f, Color.rgb(190, 190, 195), false)
                label(c, "⚡", cx, cy + 6f, 24f, Color.YELLOW)
            }
            Kind.PUMP -> {
                tile(c, cx, cy, 0.5f, 0.5f, 0.42f, Color.rgb(165, 175, 180))
                box(c, cx, cy, 0.5f, 0.5f, 0.1f, 28f, Color.rgb(120, 130, 140), false)
                box(c, cx, cy, 0.5f, 0.5f, 0.24f, 20f, Color.rgb(90, 175, 220), false, 28f)
            }
            else -> {
                val color = when (k) {
                    Kind.FIRE -> Color.rgb(214, 70, 58)
                    Kind.POLICE -> Color.rgb(60, 92, 180)
                    Kind.SCHOOL -> Color.rgb(222, 150, 68)
                    else -> Color.rgb(232, 232, 236)
                }
                tile(c, cx, cy, 0.5f, 0.5f, 0.45f, Color.rgb(180, 180, 175))
                box(c, cx, cy, 0.5f, 0.5f, 0.34f, 34f, color)
                val sign = when (k) { Kind.FIRE -> "П"; Kind.POLICE -> "★"; Kind.SCHOOL -> "Ш"; else -> "✚" }
                label(c, sign, cx, cy - 4f, 22f, if (k == Kind.HOSPITAL) Color.RED else Color.WHITE)
            }
        }

        if (city.fire[i] > 0) {
            val flicker = sin((System.currentTimeMillis() % 600) / 600.0 * Math.PI * 2).toFloat() * 4
            paint.color = Color.rgb(240, 90, 20)
            c.drawCircle(cx - 12f, cy + 12f, 13f + flicker, paint)
            c.drawCircle(cx + 12f, cy + 18f, 11f - flicker, paint)
            paint.color = Color.rgb(255, 205, 40)
            c.drawCircle(cx, cy + 16f, 9f + flicker / 2, paint)
            postInvalidateDelayed(80)
        } else if (k.isZone) {
            val warning = when {
                !city.hasRoad(x, y) -> "🛣"
                !city.powered[i] -> "⚡"
                !city.watered[i] && lv >= 1 -> "💧"
                else -> null
            }
            if (warning != null) label(c, warning, cx, cy + 2f - lv * 16f, 18f, Color.YELLOW)
        }
    }

    private fun drawBuilding(c: Canvas, k: Kind, lv: Int, variant: Int, cx: Float, cy: Float) {
        when (k) {
            Kind.RES -> {
                val colors = intArrayOf(Color.rgb(235, 215, 180), Color.rgb(222, 165, 140), Color.rgb(190, 205, 222))
                val color = colors[variant]
                if (lv == 1) {
                    box(c, cx, cy, 0.5f, 0.5f, 0.22f, 18f, color)
                    tile(c, cx, cy, 0.5f, 0.5f, 0.24f, Color.rgb(170, 74, 62), 20f)
                    tile(c, cx, cy, 0.5f, 0.5f, 0.11f, Color.rgb(196, 94, 78), 25f)
                } else {
                    val h = if (lv == 2) 38f + variant * 4 else 72f + variant * 10
                    box(c, cx, cy, 0.5f, 0.5f, 0.28f, h, color)
                    box(c, cx, cy, 0.5f, 0.5f, 0.1f, 6f, shade(color, 0.8f), false, h)
                }
            }
            Kind.COM -> {
                val colors = intArrayOf(Color.rgb(92, 158, 206), Color.rgb(110, 190, 186), Color.rgb(140, 130, 205))
                val h = floatArrayOf(0f, 22f, 52f, 96f)[lv] + variant * 4
                box(c, cx, cy, 0.5f, 0.5f, if (lv == 3) 0.27f else 0.32f, h, colors[variant])
                if (lv == 1) tile(c, cx, cy, 0.5f, 0.5f, 0.34f, Color.rgb(236, 100, 90), h + 3f)
                if (lv == 3) box(c, cx, cy, 0.5f, 0.5f, 0.14f, 20f, colors[variant], true, h)
            }
            else -> {
                val body = Color.rgb(176, 160, 136)
                box(c, cx, cy, 0.48f, 0.55f, 0.32f, 12f + lv * 8f, body, lv > 1)
                for (n in 0 until lv) {
                    box(c, cx, cy, 0.68f - n * 0.18f, 0.28f + n * 0.04f, 0.05f, 26f, Color.rgb(150, 90, 76), false, 10f + lv * 8f)
                }
            }
        }
    }

    private fun drawRoad(c: Canvas, x: Int, y: Int, cx: Float, cy: Float, bridge: Boolean) {
        val lift = if (bridge) 5f else 0f
        val asphalt = Color.rgb(84, 88, 96)
        val links = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).filter { (dx, dy) ->
            city.inside(x + dx, y + dy) && city.kind[city.idx(x + dx, y + dy)] == Kind.ROAD
        }
        if (bridge) tile(c, cx, cy, 0.5f, 0.5f, 0.36f, Color.rgb(150, 124, 100), 2f)
        tile(c, cx, cy, 0.5f, 0.5f, 0.3f, asphalt, lift)
        for ((dx, dy) in links) {
            tile(c, cx, cy, 0.5f + dx * 0.3f, 0.5f + dy * 0.3f, 0.2f, asphalt, lift)
            tile(c, cx, cy, 0.5f + dx * 0.3f, 0.5f + dy * 0.3f, 0.035f, Color.rgb(240, 220, 120), lift)
        }
    }
}
