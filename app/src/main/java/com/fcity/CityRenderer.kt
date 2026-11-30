package com.fcity

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** Полупрозрачный предпросмотр постройки под пальцем. */
data class Ghost(val x: Int, val y: Int, val kind: Kind?, val allowed: Boolean)

/** Рисует город. Поля с пометкой Volatile заполняет UI-поток. */
class CityRenderer : GLSurfaceView.Renderer {
    @Volatile var snapshot: Snapshot? = null
    @Volatile var camera = Camera(20f, 20f)
    @Volatile var ghost: Ghost? = null

    private class Chunk {
        var buffer = 0
        var vertices = 0
        var signature = 0L
        var built = false
    }

    private var program = 0
    private var aPos = 0
    private var aNormal = 0
    private var aColor = 0
    private var uMatrix = 0
    private var uEye = 0
    private var uFog = 0
    private var uFogRange = 0
    private var uAlpha = 0
    private var aspect = 1f

    private var chunks = emptyArray<Chunk>()
    private var current: Snapshot? = null
    /** Клетки, где идёт стройка: индекс → время начала. */
    private val building = HashMap<Int, Float>()
    private val traffic = Traffic()
    private val scratch = Mesh()
    private val moving = Mesh()
    private val overlay = Mesh()
    private var floats = allocate(1 shl 16)
    private val start = SystemClock.elapsedRealtime()
    private var lastTime = 0f

    private fun allocate(count: Int): FloatBuffer =
        ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    private fun load(mesh: Mesh): FloatBuffer {
        if (floats.capacity() < mesh.size) floats = allocate(mesh.size * 2)
        floats.clear()
        floats.put(mesh.data, 0, mesh.size)
        floats.position(0)
        return floats
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0)
        check(ok[0] != 0) { "Shader: " + GLES20.glGetShaderInfoLog(shader) }
        return shader
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, compile(GLES20.GL_VERTEX_SHADER, Shaders.VERTEX))
        GLES20.glAttachShader(program, compile(GLES20.GL_FRAGMENT_SHADER, Shaders.FRAGMENT))
        GLES20.glLinkProgram(program)
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNormal = GLES20.glGetAttribLocation(program, "aNormal")
        aColor = GLES20.glGetAttribLocation(program, "aColor")
        uMatrix = GLES20.glGetUniformLocation(program, "uMatrix")
        uEye = GLES20.glGetUniformLocation(program, "uEye")
        uFog = GLES20.glGetUniformLocation(program, "uFog")
        uFogRange = GLES20.glGetUniformLocation(program, "uFogRange")
        uAlpha = GLES20.glGetUniformLocation(program, "uAlpha")
        // После потери контекста все буферы нужно создать заново
        chunks = emptyArray()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = width.toFloat() / maxOf(1, height)
    }

    /** Замечает новые постройки и рост зданий, чтобы анимировать их. */
    private fun accept(s: Snapshot, time: Float) {
        val old = current
        current = s
        if (old == null || old.cityId != s.cityId || old.size != s.size) {
            building.clear()
            return
        }
        for (i in s.kind.indices) {
            val k = s.kind[i]
            if (k == Kind.EMPTY || k == Kind.ROAD) {
                building.remove(i)
            } else if (old.kind[i] != k || s.level[i] > old.level[i]) {
                building[i] = time
            }
        }
    }

    private fun updateChunks(s: Snapshot) {
        val perSide = (s.size + CHUNK - 1) / CHUNK
        if (chunks.size != perSide * perSide) chunks = Array(perSide * perSide) { Chunk() }
        for ((n, chunk) in chunks.withIndex()) {
            val x0 = n % perSide * CHUNK
            val y0 = n / perSide * CHUNK
            var signature = s.cityId
            // Соседние клетки входят в подпись: от них зависит стыковка дорог
            for (y in y0 - 1..y0 + CHUNK) for (x in x0 - 1..x0 + CHUNK) {
                if (!s.inside(x, y)) continue
                val i = y * s.size + x
                signature = signature * 31 + s.kind[i].ordinal * 64 + s.terrain[i].ordinal * 16 +
                    s.level[i] * 2 + if (i in building) 1 else 0
            }
            if (chunk.built && chunk.signature == signature) continue
            scratch.clear()
            for (y in y0 until minOf(y0 + CHUNK, s.size)) for (x in x0 until minOf(x0 + CHUNK, s.size)) {
                Models.ground(scratch, s, x, y)
                if (y * s.size + x !in building) Models.content(scratch, s, x, y)
            }
            if (chunk.buffer == 0) {
                val id = IntArray(1)
                GLES20.glGenBuffers(1, id, 0)
                chunk.buffer = id[0]
            }
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, chunk.buffer)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, scratch.size * 4, load(scratch), GLES20.GL_STATIC_DRAW)
            chunk.vertices = scratch.vertexCount
            chunk.signature = signature
            chunk.built = true
        }
    }

    private fun buildMoving(s: Snapshot, time: Float, dt: Float) {
        moving.clear()
        val finished = ArrayList<Int>()
        for ((i, since) in building) {
            val p = (time - since) / BUILD_SECONDS
            if (p >= 1f) { finished.add(i); continue }
            val x = i % s.size
            val y = i / s.size
            moving.scaleY = 0.06f + 0.94f * (p * p * (3 - 2 * p))
            Models.content(moving, s, x, y)
            moving.scaleY = 1f
            val top = floatArrayOf(0.3f, 0.6f, 1.2f, 2.7f)[if (s.kind[i].isZone) s.level[i] else 2]
            Models.crane(moving, x.toFloat(), y.toFloat(), top * p, time)
        }
        // Готовые здания в следующем кадре переедут в статичную сетку
        finished.forEach { building.remove(it) }
        if (finished.isNotEmpty()) {
            updateChunks(s)
        }
        for (i in s.kind.indices) {
            val x = (i % s.size).toFloat()
            val y = (i / s.size).toFloat()
            if (s.fire[i] > 0) Models.flames(moving, x, y, time)
            else if (s.warn[i] != Snapshot.WARN_NONE) Models.warning(moving, x, y, s.warn[i], s.level[i], time)
        }
        traffic.update(s, dt)
        traffic.draw(moving)
    }

    private fun buildGhost(s: Snapshot, g: Ghost) {
        overlay.clear()
        if (!s.inside(g.x, g.y)) return
        val x = g.x.toFloat()
        val y = g.y.toFloat()
        val tint = if (g.allowed) 0x5CFF7A else 0xFF4D4D
        overlay.plane(x, y, x + 1, y + 1, 0.07f, tint)
        val k = g.kind ?: return
        // Зона действия службы
        val r = k.radius
        for (dy in -r..r) for (dx in -r..r) {
            if ((dx != 0 || dy != 0) && kotlin.math.abs(dx) + kotlin.math.abs(dy) <= r && s.inside(g.x + dx, g.y + dy)) {
                overlay.plane(x + dx + 0.1f, y + dy + 0.1f, x + dx + 0.9f, y + dy + 0.9f, 0.065f, 0x7FD4FF)
            }
        }
        if (k == Kind.ROAD) overlay.box(x + 0.1f, 0f, y + 0.1f, x + 0.9f, 0.12f, y + 0.9f, tint)
        else Models.building(overlay, k, if (k.isZone) 1 else 0, (g.x * 31 + g.y * 17) % 3, x, y)
    }

    private fun attributes(buffer: FloatBuffer?) {
        val bytes = Mesh.STRIDE * 4
        for ((attribute, offset) in listOf(aPos to 0, aNormal to 3, aColor to 6)) {
            GLES20.glEnableVertexAttribArray(attribute)
            if (buffer == null) {
                GLES20.glVertexAttribPointer(attribute, 3, GLES20.GL_FLOAT, false, bytes, offset * 4)
            } else {
                buffer.position(offset)
                GLES20.glVertexAttribPointer(attribute, 3, GLES20.GL_FLOAT, false, bytes, buffer)
            }
        }
    }

    private fun draw(mesh: Mesh) {
        if (mesh.size == 0) return
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        attributes(load(mesh))
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClearColor(SKY_R, SKY_G, SKY_B, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val s = snapshot ?: return
        val time = (SystemClock.elapsedRealtime() - start) / 1000f
        val dt = (time - lastTime).coerceIn(0f, 0.1f)
        lastTime = time
        if (s !== current) accept(s, time)
        val cam = camera

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uMatrix, 1, false, cam.matrix(aspect), 0)
        val eye = cam.eye()
        GLES20.glUniform3f(uEye, eye[0], eye[1], eye[2])
        GLES20.glUniform3f(uFog, SKY_R, SKY_G, SKY_B)
        GLES20.glUniform2f(uFogRange, cam.distance + 14f, cam.distance + 70f)
        GLES20.glUniform1f(uAlpha, 1f)

        updateChunks(s)
        buildMoving(s, time, dt)
        for (chunk in chunks) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, chunk.buffer)
            attributes(null)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, chunk.vertices)
        }
        draw(moving)

        val g = ghost ?: return
        buildGhost(s, g)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glUniform1f(uAlpha, 0.55f)
        draw(overlay)
    }

    companion object {
        private const val CHUNK = 8
        private const val BUILD_SECONDS = 1.4f
        private const val SKY_R = 0.62f
        private const val SKY_G = 0.80f
        private const val SKY_B = 0.93f
    }
}
