package io.github.hypercar.carui

import android.view.MotionEvent
import org.junit.Assert.*
import org.junit.Test

class Mhi2qZoomTest {
    @Test fun optionalKnobUsesOnlyRotation() {
        assertEquals(0, Mhi2qZoom.knobDirection(CarConsoleKey.NEXT))
        assertEquals(1, Mhi2qZoom.knobDirection(CarConsoleKey.PREVIOUS))
        for (key in CarConsoleKey.entries - setOf(CarConsoleKey.NEXT, CarConsoleKey.PREVIOUS))
            assertNull(Mhi2qZoom.knobDirection(key))
    }

    @Test fun matchesLukaDirectionAndAndroidPointerOrder() {
        for ((w,h) in listOf(923 to 432, 651 to 432, 1024 to 480, 456 to 450, 160 to 120)) {
            for (dir in 0..1) {
                val f = Mhi2qZoom.frames(w,h,dir)
                assertEquals(listOf(0,5,2,2,2,2,2,6,1), f.map { it.masked })
                assertEquals(listOf(1,2,2,2,2,2,2,2,1), f.map { it.pointerCount })
                assertEquals(261, f[1].action)
                assertEquals(262, f[7].action)
                assertTrue(f.all { it.x in 0 until w && it.y == h/2 })
                assertEquals(dir == 0, f.first().x > f.last().x)
                assertEquals(h/2, f.first().y)
                assertEquals(MotionEvent.ACTION_CANCEL, f[3].cancelAfter()!!.masked)
                assertEquals(1, f[7].cancelAfter()!!.pointerCount)
                assertNull(f.last().cancelAfter())
            }
        }
    }

    @Test fun rejectsUnsupportedDirectionOrInvalidSurface() {
        assertTrue(Mhi2qZoom.frames(1024,480,-1).isEmpty())
        assertTrue(Mhi2qZoom.frames(1024,480,2).isEmpty())
        assertTrue(Mhi2qZoom.frames(0,480,0).isEmpty())
        assertTrue(Mhi2qZoom.frames(240,90,0).isEmpty())
    }
}
