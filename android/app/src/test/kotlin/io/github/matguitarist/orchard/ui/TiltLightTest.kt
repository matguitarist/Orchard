package io.github.matguitarist.orchard.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class TiltLightTest {
    private val up = (-PI / 2).toFloat()

    @Test fun uprightLightsFromAbove() {
        assertEquals(up, TiltLight.lightAngle(0f, 9.81f), 0.001f)
    }

    @Test fun flatStillLightsFromAbove() {
        assertEquals(up, TiltLight.lightAngle(0f, 0f), 0.001f)
    }

    @Test fun tiltingSwingsTheLightSideways() {
        val left = TiltLight.lightAngle(-3f, 9.81f)
        val right = TiltLight.lightAngle(3f, 9.81f)
        assertTrue(left < up && right > up)
    }

    @Test fun turnTakesTheShortWay() {
        assertEquals(0.2f, TiltLight.turn(3.0f, 3.2f), 0.0001f)
        assertEquals(0.2f, TiltLight.turn((PI - 0.1).toFloat(), (-PI + 0.1).toFloat()), 0.0001f)
    }

    @Test fun aStillPhoneSettlesAndStopsRedrawing() {
        val light = TiltLight()
        repeat(60) { light.feed(5f, 8f) }
        val target = TiltLight.lightAngle(5f, 8f)
        assertEquals(cos(target), light.x, 0.03f)
        assertEquals(sin(target), light.y, 0.03f)
        val x = light.x
        light.feed(5.01f, 8f)
        assertEquals(x, light.x, 0f)
    }
}
