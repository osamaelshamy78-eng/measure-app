package app.measure.geometry

/** Exponential smoothing for the displayed length, so the number does not flicker. */
class LowPass(private val alpha: Double = Thresholds.SMOOTH_ALPHA) {
    private var value: Double? = null

    fun filter(v: Double): Double {
        val next = value?.let { it + alpha * (v - it) } ?: v
        value = next
        return next
    }

    fun reset() {
        value = null
    }
}
