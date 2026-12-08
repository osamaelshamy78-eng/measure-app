package app.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Test

class LowPassTest {
    @Test fun firstValuePassesThrough() = assertEquals(1.0, LowPass(0.25).filter(1.0), 0.0)

    @Test fun stepIsSmoothed() {
        val f = LowPass(0.25)
        f.filter(1.0)
        assertEquals(1.25, f.filter(2.0), 1e-12)
        assertEquals(1.4375, f.filter(2.0), 1e-12)
    }

    @Test fun resetMakesNextValuePassThrough() {
        val f = LowPass(0.25)
        f.filter(1.0)
        f.reset()
        assertEquals(5.0, f.filter(5.0), 0.0)
    }
}
