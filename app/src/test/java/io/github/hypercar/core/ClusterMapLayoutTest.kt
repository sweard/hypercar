package io.github.hypercar.core

import io.github.hypercar.carui.DisplayRect
import io.github.hypercar.spike.InstrumentMapCapture
import org.junit.Assert.*
import org.junit.Test
import java.nio.IntBuffer

class ClusterMapLayoutTest {
    @Test fun mhi2qSportKeepsCardAndGuidanceFocusInsideTheLeftPaneAtAllThreeScales() {
        for ((canvas, pane, draw) in listOf(
            Triple(DisplayRect(0, 0, 1440, 542), DisplayRect(108, 88, 348, 294), DisplayRect(0, 0, 564, 452)),
            Triple(DisplayRect(0, 0, 1792, 672), DisplayRect(134, 108, 432, 364), DisplayRect(0, 0, 700, 560)),
            Triple(DisplayRect(0, 0, 1920, 720), DisplayRect(144, 116, 464, 392), DisplayRect(0, 0, 752, 600)),
        )) {
            val sport = ClusterMapLayout(canvas, pane, mhi2qSelf = true)
            assertEquals(draw, sport.view)
            assertEquals(pane, sport.safe)
            assertEquals(pane.y.toFloat(), sport.bannerTop, 0f)
            for ((w, h) in listOf(1024 to 480, 923 to 432, 651 to 432)) {
                for (guidance in listOf(false, true)) {
                    val plan = checkNotNull(sport.capture(w, h, guidance, mhi2q = true))
                    fun x(fraction: Float) = draw.x + (w * fraction - plan.left) * draw.width / plan.width
                    fun y(fraction: Float) = draw.y + (h * fraction - plan.top) * draw.height / plan.height
                    // Check both the map midpoint and the shifted focus beside a directions panel.
                    val focus = if (guidance && w != 651) .625f else .5f
                    assertEquals(pane.x + pane.width / 2f, x(focus), 1f)
                    assertTrue(x(.5f) in (pane.x + 16f)..(pane.right - 16f))
                    assertTrue(y(.6f) > sport.bannerBottom && y(.8f) < pane.bottom - 16f)
                    val fallback = checkNotNull(plan.fallback(w, h))
                    assertEquals(DisplayRect(plan.left, plan.top, plan.width, plan.height), fallback.visibleCrop(w, h))
                }
            }
        }
    }

    @Test fun mhi2qSportSwitchRestoresFullCropAndLeavesOtherPresentationsAlone() {
        val canvas = DisplayRect(0, 0, 1920, 720)
        val full = DisplayRect(440, 116, 1040, 392)
        val sport = DisplayRect(144, 116, 464, 392)
        val classic = DisplayRect(716, 116, 480, 392)
        fun crop(safe: DisplayRect): DisplayRect {
            val vc = ClusterMapLayout(canvas, safe, mhi2qSelf = true)
            val plan = checkNotNull(vc.capture(1024, 480, fullscreenGuidance = true, mhi2q = true))
            return DisplayRect(plan.left, plan.top, plan.width, plan.height)
        }
        val previous = DisplayRect(0, 90, 1024, 384)
        assertEquals(previous, crop(full))
        assertEquals(DisplayRect(340, 0, 601, 480), crop(sport))
        assertEquals(previous, crop(full))
        assertEquals(previous, crop(classic))
        assertEquals(canvas, ClusterMapLayout(canvas, sport).view)
        assertEquals(canvas, ClusterMapLayout(canvas, sport.copy(x = 0), mhi2qSelf = true).view)
        assertEquals(sport, ClusterMapLayout(sport, sport, mhi2qSelf = true).view)
    }

    @Test fun mhi2qLiftsMarkerInRealS4LayoutsAndKeepsFallbackAligned() {
        val vc = ClusterMapLayout(DisplayRect(0, 0, 1920, 720), DisplayRect(440, 116, 1040, 392))
        for ((w, h, top) in listOf(Triple(1024,480,90), Triple(923,432,81), Triple(651,432,121))) {
            val normal = checkNotNull(vc.capture(w, h, false))
            for (route in listOf(true,false)) {
                val plan = checkNotNull(vc.capture(w, h, route, mhi2q = true))
                assertEquals(top, plan.top)
                assertEquals(normal.width, plan.width)
                assertEquals(normal.height, plan.height)
                assertTrue(plan.top > normal.top && plan.top + plan.height <= h)
                val mirrored = checkNotNull(InstrumentMapCapture.plan(w,h,1920,720,true,
                    topForHeight = { plan.top }) { plan.left })
                assertEquals(plan.top, mirrored.top)
                val fallback = checkNotNull(plan.fallback(w,h))
                assertEquals(plan.top, checkNotNull(fallback.visibleCrop(w,h)).y)
            }
        }
        assertEquals(0, vc.capture(1280,480,false,true)!!.top)
        assertEquals(1, vc.capture(1280,481,false,true)!!.top)
        assertNull(InstrumentMapCapture.plan(1024,480,1920,720,true,topForHeight = { 97 }))
        assertNull(InstrumentMapCapture.plan(1024,480,1920,720,true,topForHeight = { -1 }))
    }

    private val view = DisplayRect(0, 0, 1920, 900)
    private val safe = DisplayRect(514, 192, 612, 526)
    private val layout = ClusterMapLayout(view, safe)

    private fun InstrumentMapCapture.projectX(x: Float) = (x - left) * 1920f / width

    @Test fun bothMapCardsPlaceSourceCenterAboveThePromptWithoutShrinkingTheBackground() {
        val carWith = checkNotNull(layout.capture(1927, 766, fullscreenGuidance = false))
        assertEquals(820f, carWith.projectX(963.5f), 1f)
        assertEquals(1634 * 766 * 4, carWith.byteCount)
        val home = checkNotNull(layout.capture(1806, 695, fullscreenGuidance = false))
        assertEquals(820f, home.projectX(903f), 1f)
        assertEquals(1482 * 695 * 4, home.byteCount)
    }

    @Test fun wideGuidanceCentersTheMapBesideTheDirectionsPanelAndCruiseRestoresTheWholeMapCenter() {
        val guidance = checkNotNull(layout.capture(2736, 800, fullscreenGuidance = true))
        assertEquals(820f, guidance.projectX(1710f), 1f)
        assertEquals(1706 * 800 * 4, guidance.byteCount)
        val cruise = checkNotNull(layout.capture(2736, 800, fullscreenGuidance = false))
        assertEquals(820f, cruise.projectX(1368f), 1f)
    }

    @Test fun fallbackRoundingDoesNotChangeTheGuidanceCenterAtThePanelThreshold() {
        val plan = checkNotNull(layout.capture(2048, 720, fullscreenGuidance = true))
        assertEquals(512, plan.left)
        val fallback = checkNotNull(plan.fallback(2048, 720))
        for (height in listOf(337, 338)) {
            val crop = fallback.visibleCrop(960, height)
            assertEquals(DisplayRect(240, 0, 720, height), crop)
        }
    }

    @Test fun fallbackRejectsBlackMapEvenWhenThePanelAndRowMarginsAreVisible() {
        val plan = checkNotNull(layout.capture(2736, 800, fullscreenGuidance = true))
        val fallback = checkNotNull(plan.fallback(2736, 800))
        val crop = checkNotNull(fallback.visibleCrop(960, 281))
        assertEquals(DisplayRect(344, 0, 599, 281), crop)
        val pixels = IntBuffer.allocate(960 * 540)
        for (row in 0 until 281) {
            pixels.put(row * 960, -1)
            pixels.put(row * 960 + crop.x - 1, -1)
            pixels.put(row * 960 + crop.right, -1)
        }
        assertFalse(fallback.hasMapPixels(pixels, 960, 281))
        pixels.put(280 * 960 + crop.right - 1, -1)
        assertTrue(fallback.hasMapPixels(pixels, 960, 281))
        assertEquals(0, pixels.position())
    }

    @Test fun verticalFallbackIgnoresExcludedRowsButAcceptsMapVariationBetweenRows() {
        val plan = checkNotNull(layout.capture(1280, 960, fullscreenGuidance = false))
        val fallback = checkNotNull(plan.fallback(1280, 960))
        val crop = checkNotNull(fallback.visibleCrop(720, 540))
        val pixels = IntBuffer.allocate(720 * 540)
        pixels.put(crop.y * 720 - 1, -1)
        pixels.put(crop.bottom * 720, -1)
        assertFalse(fallback.hasMapPixels(pixels, 720, 540))
        for (x in 0 until 720) pixels.put(crop.y * 720 + x, -1)
        assertTrue(fallback.hasMapPixels(pixels, 720, 540))
    }

    @Test fun offsetViewsUseLocalCoordinatesAndNeverReadPastEitherEdge() {
        val shifted = ClusterMapLayout(view.copy(x = 100), safe.copy(x = 614))
        assertEquals(820f, checkNotNull(shifted.capture(2736, 800, false)).projectX(1368f), 1f)
        val left = ClusterMapLayout(view, safe.copy(x = 0))
        val right = ClusterMapLayout(view, safe.copy(x = 1308))
        assertEquals(80, checkNotNull(left.capture(2000, 900, false)).left)
        assertEquals(0, checkNotNull(right.capture(2000, 900, false)).left)
        val ordinary = checkNotNull(ClusterMapLayout(view, view).capture(2736, 800, true))
        assertEquals(960f, ordinary.projectX(1368f), 1f)
        val tall = checkNotNull(layout.capture(1280, 960, true))
        assertEquals(listOf(0, 180, 1280, 600), listOf(tall.left, tall.top, tall.width, tall.height))
    }

    @Test fun smallerPromptLeavesMoreMapVisibleAndRoomForBothTurnAndEta() {
        // The 612px inset must fit a three-digit distance, turn, six-character road and ETA.
        assertTrue(layout.bannerHeight in 74f..82f)
        assertTrue(layout.textSize in 34f..37f)
        assertTrue(15f * layout.textSize + 3 * layout.bannerHeight * .16f <= safe.width)
        val full = ClusterMapLayout(view, view)
        assertEquals(246.24f, full.bannerHeight, .01f)
        assertEquals(115.73f, full.textSize, .01f)
        val tiny = ClusterMapLayout(view, DisplayRect(0, 0, 64, 48))
        assertTrue(tiny.bannerHeight <= 48f)
        assertTrue(tiny.textSize >= 6f)
    }

    @Test fun insetBannerRemeasuresEtaAndUsesTheWholeRowWhenEtaIsHidden() {
        val measure = { text: String, size: Float -> if (text == "18:21") 2.6f * size else text.length * size }
        val label = "路".repeat(15)
        val fit = layout.fitBanner(label, "18:21", measure)
        assertTrue(fit.size < layout.textSize)
        assertTrue(measure(label, fit.size) <= fit.labelWidth)
        assertEquals(safe.right.toFloat(), fit.etaX + measure("18:21", fit.size) + fit.padding, .01f)
        assertEquals(fit.etaX, safe.x + fit.padding * 2 + fit.labelWidth, .01f)

        val noEta = layout.fitBanner(label, null, measure)
        assertEquals(layout.textSize, noEta.size, .01f)
        assertEquals(safe.width.toFloat(), noEta.labelWidth + 2 * noEta.padding, .01f)
        val long = layout.fitBanner("路".repeat(80), "18:21", measure)
        assertTrue(long.size in 29f..31f)
        assertTrue(long.labelWidth > 0 && long.labelWidth < long.etaX - safe.x)
        val ordinary = ClusterMapLayout(view, view)
        assertEquals(ordinary.textSize, ordinary.fitBanner(label, "18:21", measure).size, .01f)
    }

    @Test fun insetSafeAreaKeepsThePromptAndCompassClearOfTheRecenteredCar() {
        // Both full guidance and the map card put the vehicle in the lower part of the view.
        assertEquals(safe.y.toFloat(), layout.bannerTop, 0f)
        assertTrue(layout.bannerBottom < 667f - 40f)
        assertTrue(layout.compassY - layout.compassRadius > layout.bannerBottom)
        assertTrue(layout.compassY + layout.compassRadius < safe.bottom)
        for (y in listOf(667f, 687f)) assertTrue(y > layout.compassY + layout.compassRadius)
    }

    @Test fun ordinaryLayoutKeepsTheBottomBannerAndAllOverlaysStayInBounds() {
        val ordinary = ClusterMapLayout(view, view)
        assertEquals(view.bottom.toFloat(), ordinary.bannerBottom, 0.01f)
        for (area in listOf(view, safe, DisplayRect(100, 50, 64, 48), DisplayRect(30, 25, 1000, 48))) {
            val map = ClusterMapLayout(view, area)
            assertTrue(map.bannerTop >= area.y && map.bannerBottom <= area.bottom)
            val top = map.compassY - map.compassRadius
            val bottom = map.compassY + map.compassRadius
            assertTrue(top >= area.y && bottom <= area.bottom)
            assertTrue(top >= map.bannerBottom || bottom <= map.bannerTop)
        }
    }
}
