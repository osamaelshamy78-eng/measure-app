package app.measure.geometry

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.abs
import kotlin.math.floor

/** Renders a textured surface from several places and checks that the spot's real distance is found. */
class PatchDepthTest {
    private val w = 640
    private val h = 480

    private fun noise(x: Int, y: Int): Double {
        var n = x * 374761393 + y * 668265263
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) and 255).toDouble()
    }

    private fun smooth(x: Double, y: Double): Double {
        val i = floor(x).toInt(); val j = floor(y).toInt()
        val a = x - i; val b = y - j
        return (noise(i, j) * (1 - a) + noise(i + 1, j) * a) * (1 - b) + (noise(i, j + 1) * (1 - a) + noise(i + 1, j + 1) * a) * b
    }

    /** Faint marks a couple of centimetres across, like veined tiles. */
    private fun marks(x: Double, y: Double) = 150 + (smooth(x * 45, y * 45) - 128) * 0.22 + (smooth(x * 12, y * 12) - 128) * 0.15

    private fun look(from: Vec3, at: Vec3, plane: Plane, r: Random, texture: (Double, Double) -> Double): CameraView {
        val back = (from - at).normalized()
        val right = Vec3.UP.cross(back).normalized()
        val up = back.cross(right)
        val (a, b) = plane.basis()
        val empty = CameraView(ByteArray(0), w, h, 500.0, 500.0, 320.0, 240.0, from, right, up, back)
        val gray = ByteArray(w * h) { i ->
            val d = empty.through((i % w).toDouble(), (i / w).toDouble())
            val p = rayPlane(Ray(from, d), plane)
            val g = if (p == null) 90.0 else (p - plane.point).let { texture(it.dot(a), it.dot(b)) }
            (g + r.nextGaussian() * 2).toInt().coerceIn(0, 255).toByte()
        }
        // The phone's own idea of where it is wobbles by a couple of millimetres.
        val wobble = Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()) * 0.002
        return CameraView(gray, w, h, 500.0, 500.0, 320.0, 240.0, from + wobble, right, up, back)
    }

    private fun find(plane: Plane, spot: Vec3, eye: Vec3, wrongBy: Double, texture: (Double, Double) -> Double = ::marks): Vec3? {
        val r = Random(4)
        val key = look(eye, spot, plane, r, texture)
        val guess = key.origin + (spot - key.origin) * wrongBy
        val depth = PatchDepth(key, guess, Vec3.UP)
        for (i in 1..6) {
            val from = eye + Vec3(0.035 * i, 0.01 * i, 0.0)
            depth.add(look(from, spot + Vec3(0.03 * i, 0.0, 0.0), plane, r, texture))
        }
        return depth.spot()
    }

    private val floorPlane = Plane(Vec3.ZERO, Vec3.UP)

    @Test fun findsTheSpotOnTheFloorFromABadGuess() {
        for (wrongBy in listOf(0.6, 0.8, 1.0, 1.4, 1.9)) {
            val p = find(floorPlane, Vec3.ZERO, Vec3(0.0, 1.2, 1.2), wrongBy)
            assertTrue("guess x$wrongBy gave $p", p != null && p.length() < 0.06)
        }
    }

    @Test fun findsTheSpotOnAWallOrAnySlant() {
        for (n in listOf(Vec3(0.0, 0.0, 1.0), Vec3(0.3, 0.2, 1.0), Vec3(-0.4, 0.5, 1.0))) {
            val p = find(Plane(Vec3.ZERO, n), Vec3.ZERO, Vec3(0.1, 0.2, 1.5), 1.5)
            assertTrue("slant $n gave $p", p != null && p.length() < 0.06)
        }
    }

    @Test fun aPlainSurfaceIsNotGuessed() =
        assertNull(find(floorPlane, Vec3.ZERO, Vec3(0.0, 1.2, 1.2), 1.3) { _, _ -> 180.0 })

    @Test fun repeatedStripesAreNotGuessed() {
        val p = find(floorPlane, Vec3.ZERO, Vec3(0.0, 1.2, 1.2), 1.3) { x, _ -> if (abs((x * 40) % 2.0) < 1) 120.0 else 180.0 }
        assertTrue("stripes gave $p", p == null || p.length() < 0.08)
    }

    @Test fun turningOnTheSpotTellsNothing() {
        val r = Random(2)
        val eye = Vec3(0.0, 1.2, 1.2)
        val key = look(eye, Vec3.ZERO, floorPlane, r, ::marks)
        val depth = PatchDepth(key, Vec3(0.0, 0.2, 0.2), Vec3.UP)
        repeat(6) { depth.add(look(eye, Vec3(0.02 * it, 0.0, 0.0), floorPlane, r, ::marks)) }
        assertNull(depth.spot())
    }
}
