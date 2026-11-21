package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class CalcTest {
    private fun eval(q: String) = Calc.evaluate(q)

    @Test fun arithmetic() {
        assertEquals(14.0, eval("2+3*4")!!, 1e-9)
        assertEquals(20.0, eval("(2+3)*4")!!, 1e-9)
        assertEquals(2.5, eval("5/2")!!, 1e-9)
        assertEquals(1024.0, eval("2^10")!!, 1e-9)
        assertEquals(-3.0, eval("-5 + 2")!!, 1e-9)
    }

    @Test fun signsPeopleType() {
        assertEquals(12.0, eval("3 x 4")!!, 1e-9)
        assertEquals(12.0, eval("3×4")!!, 1e-9)
        assertEquals(3.0, eval("6 ÷ 2")!!, 1e-9)
        assertEquals(3.0, eval("1,5 * 2")!!, 1e-9)
    }

    @Test fun percent() {
        assertEquals(12.0, eval("15% of 80")!!, 1e-9)
        assertEquals(12.0, eval("15 % de 80")!!, 1e-9)
        assertEquals(92.0, eval("80 + 15%")!!, 1e-9)
        assertEquals(68.0, eval("80 - 15%")!!, 1e-9)
        assertEquals(12.0, eval("80 * 15%")!!, 1e-9)
    }

    @Test fun notSums() {
        assertNull(eval("42"))
        assertNull(eval("maps"))
        assertNull(eval("2+"))
        assertNull(eval("1/0"))
        assertNull(eval("x"))
        assertNull(eval("covid-19 news"))
    }

    @Test fun formatsForTheLanguage() {
        assertEquals("1,234.5", Calc.format(1234.5, Locale.US))
        assertEquals("0.3333333333", Calc.format(1.0 / 3, Locale.US))
        assertEquals("1 234,5", Calc.format(1234.5, Locale.FRANCE))
    }
}
