package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconStyleTest {
    @Test fun theSquircleIsIosContinuousCorner() {
        // Measured on the iOS 27 reference: radius 0.2237 of the icon, continuous corners.
        assertTrue(IconShape.Squircle.continuous)
        assertEquals(List(4) { 0.2237f }, IconShape.Squircle.corners)
    }

    @Test fun theOtherShapesUseArcs() {
        assertEquals(List(4) { 0.5f }, IconShape.Circle.corners)
        assertTrue(IconShape.entries.filter { it != IconShape.Squircle }.none { it.continuous })
        // A teardrop has one tighter corner, bottom-right.
        assertEquals(listOf(0.5f, 0.5f, 0.16f, 0.5f), IconShape.Teardrop.corners)
        assertTrue(IconShape.entries.all { s -> s.corners.all { it in 0f..0.5f } })
    }

    @Test fun anUnknownShapeFallsBackToTheSquircle() {
        assertEquals(IconShape.Squircle, IconShape.fromId(null))
        assertEquals(IconShape.Squircle, IconShape.fromId("hexagon"))
        IconShape.entries.forEach { assertEquals(it, IconShape.fromId(it.id)) }
    }
}
