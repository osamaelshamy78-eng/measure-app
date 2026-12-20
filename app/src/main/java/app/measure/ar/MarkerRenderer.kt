package app.measure.ar

import android.opengl.GLES20
import app.measure.geometry.Vec3
import app.measure.geometry.disc
import app.measure.geometry.segmentToScreen
import app.measure.geometry.thickSegment
import app.measure.geometry.worldToScreen
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Draws placed points and sides in GL, in the same frame as the camera image, so they stay
 * glued to the scene instead of trailing the camera by a frame or two.
 */
class MarkerRenderer {
    private var program = 0
    private var positionAttr = 0
    private var colorUniform = 0
    private var buffer: FloatBuffer = alloc(1024)

    fun create() {
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, compile(GLES20.GL_VERTEX_SHADER, VERTEX))
        GLES20.glAttachShader(program, compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT))
        GLES20.glLinkProgram(program)
        positionAttr = GLES20.glGetAttribLocation(program, "a_Position")
        colorUniform = GLES20.glGetUniformLocation(program, "u_Color")
    }

    fun draw(points: List<Vec3>, links: List<Pair<Int, Int>>, view: FloatArray, proj: FloatArray, width: Int, height: Int) {
        if (points.isEmpty()) return
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glUseProgram(program)

        // The anchors may be a frame behind the links.
        val sides = links.filter { (a, b) -> a < points.size && b < points.size }.map { (a, b) -> points[a] to points[b] }
        val lines = ArrayList<FloatArray>()
        for ((a, b) in sides) {
            val (p, q) = segmentToScreen(a, b, view, proj, width, height) ?: continue
            lines += thickSegment(p.x, p.y, q.x, q.y, LINE_PX, width, height)
        }
        fill(lines, YELLOW)

        val outer = ArrayList<FloatArray>()
        val inner = ArrayList<FloatArray>()
        for (p in points) {
            val s = worldToScreen(p, view, proj, width, height)
            if (!s.visible) continue
            outer += disc(s.x, s.y, 14f, width, height)
            inner += disc(s.x, s.y, 9f, width, height)
        }
        fill(outer, WHITE)
        fill(inner, YELLOW)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun fill(parts: List<FloatArray>, color: FloatArray) {
        val count = parts.sumOf { it.size }
        if (count == 0) return
        if (buffer.capacity() < count) buffer = alloc(count * 2)
        buffer.clear()
        parts.forEach { buffer.put(it) }
        buffer.position(0)
        GLES20.glUniform4fv(colorUniform, 1, color, 0)
        GLES20.glVertexAttribPointer(positionAttr, 2, GLES20.GL_FLOAT, false, 0, buffer)
        GLES20.glEnableVertexAttribArray(positionAttr)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count / 2)
        GLES20.glDisableVertexAttribArray(positionAttr)
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0)
        check(ok[0] != 0) { "shader compile failed: " + GLES20.glGetShaderInfoLog(shader) }
        return shader
    }

    private companion object {
        const val LINE_PX = 8f
        val YELLOW = floatArrayOf(1f, 0.70f, 0f, 1f)
        val WHITE = floatArrayOf(1f, 1f, 1f, 1f)
        const val VERTEX = """
            attribute vec4 a_Position;
            void main() { gl_Position = a_Position; }
        """
        const val FRAGMENT = """
            precision mediump float;
            uniform vec4 u_Color;
            void main() { gl_FragColor = u_Color; }
        """

        fun alloc(floats: Int): FloatBuffer =
            ByteBuffer.allocateDirect(floats * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    }
}
