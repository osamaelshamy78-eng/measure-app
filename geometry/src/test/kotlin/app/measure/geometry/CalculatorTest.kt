package app.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalculatorTest {
    @Test fun rightTriangle() = assertEquals(6.0, triangleArea(3.0, 4.0, 5.0)!!, 1e-12)
    @Test fun impossibleTriangleIsNull() = assertNull(triangleArea(1.0, 2.0, 10.0))
    @Test fun degenerateTriangleIsNull() = assertNull(triangleArea(1.0, 1.0, 2.0))
    @Test fun negativeSideIsNull() = assertNull(triangleArea(-3.0, 4.0, 5.0))
    @Test fun rectangle() = assertEquals(14.0, rectArea(4.0, 3.5)!!, 1e-12)
    @Test fun zeroSideRectangleIsNull() = assertNull(rectArea(0.0, 3.0))
}
