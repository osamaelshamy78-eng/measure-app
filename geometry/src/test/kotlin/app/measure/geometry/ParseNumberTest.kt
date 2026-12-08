package app.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParseNumberTest {
    @Test fun plainNumber() = assertEquals(3.5, parseUserNumber("3.5")!!, 0.0)
    @Test fun commaDecimal() = assertEquals(3.5, parseUserNumber("3,5")!!, 0.0)
    @Test fun arabicDigitsAndSeparator() = assertEquals(3.5, parseUserNumber("٣٫٥")!!, 0.0)
    @Test fun persianDigits() = assertEquals(12.0, parseUserNumber("۱۲")!!, 0.0)
    @Test fun surroundingSpaces() = assertEquals(4.0, parseUserNumber("  4 ")!!, 0.0)
    @Test fun emptyIsNull() = assertNull(parseUserNumber(""))
    @Test fun lettersAreNull() = assertNull(parseUserNumber("abc"))
    @Test fun infinityIsNull() = assertNull(parseUserNumber("Infinity"))
}
