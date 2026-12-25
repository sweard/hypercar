package io.github.hypercar.core

import io.github.hypercar.carui.DisplayRect
import io.github.hypercar.spike.InstrumentMapCapture
import kotlin.math.roundToInt

/** The background fills the view, but its focal point belongs on the instrument's visible axis. */
internal class ClusterMapLayout(background: DisplayRect, val safe: DisplayRect, mhi2qSelf: Boolean = false) {
    private companion object {
        // luka-dev altscreen_hook.c, Sport viewAreas for Standard, Balanced and Compact.
        val sportSafe = mapOf(
            DisplayRect(0, 0, 1440, 542) to DisplayRect(108, 88, 348, 294),
            DisplayRect(0, 0, 1792, 672) to DisplayRect(134, 108, 432, 364),
            DisplayRect(0, 0, 1920, 720) to DisplayRect(144, 116, 464, 392),
        )
    }

    // Sport masks the middle of the full video canvas. With a full-width crop there
    // is no horizontal travel to move the car into the left pane. Center the local
    // draw area on that pane and extend it under NavStatus up to the clock row (6).
    val view = if (mhi2qSelf && sportSafe[background] == safe) {
        background.copy(width = safe.x * 2 + safe.width, height = (background.height * 5f / 6).roundToInt())
    } else background

    private val baseSize = minOf(safe.height * .36f, safe.width * .22f)
    val compassRadius = baseSize * .42f
    private val normalHeight = minOf(baseSize, maxOf(48f, baseSize * .76f))
    // Leave room for distance, turn, road and arrival time in a narrow inset.
    val bannerHeight = if (safe.width < view.width) minOf(normalHeight, maxOf(48f, safe.width / 8f)) else normalHeight
    // An inset lower edge puts a bottom banner over the car on the full-height map.
    private val topBanner = safe.bottom < view.bottom
    val bannerTop = if (topBanner) safe.y.toFloat() else safe.bottom - bannerHeight
    val bannerBottom = if (topBanner) safe.y + bannerHeight else safe.bottom.toFloat()
    val compassY = (if (topBanner) bannerBottom else safe.y.toFloat()) + compassRadius * 1.25f
    val textSize = bannerHeight * .47f
    data class BannerText(val size: Float, val padding: Float, val labelWidth: Float, val etaX: Float)

    fun fitBanner(label: String, eta: String?, measure: (String, Float) -> Float): BannerText {
        val padding = bannerHeight * .16f
        val minSize = if (bannerHeight < normalHeight) textSize * 5f / 6f else textSize
        val gap = if (eta == null) 0f else padding
        var size = textSize
        // Use a few stable sizes as the distance changes. Remeasure both fields
        // at each size because Android rounds glyph advances to device pixels.
        while (true) {
            val etaWidth = eta?.let { measure(it, size) } ?: 0f
            val etaX = safe.right - padding - etaWidth
            val width = (etaX - safe.x - padding - gap).coerceAtLeast(0f)
            if (size <= minSize || measure(label, size) <= width) {
                return BannerText(size, padding, width, etaX)
            }
            size = maxOf(minSize, size - textSize / 12f)
        }
    }

    private val centerX = (safe.x - view.x + safe.width / 2f) / view.width

    fun capture(width: Int, height: Int, fullscreenGuidance: Boolean, mhi2q: Boolean = false): InstrumentMapCapture? =
        InstrumentMapCapture.plan(width, height, view.width, view.height, fillBackground = true,
            topForHeight = { cropHeight ->
                // Move the sampled rectangle down, lifting the AMap marker above the VC road strip.
                // Preserve scale and never extend the crop past the virtual display.
                val spare = height - cropHeight
                if (mhi2q) minOf(spare, spare / 2 + (cropHeight * 0.11f).roundToInt()) else spare / 2
            }) { cropWidth ->
            val spare = width - cropWidth
            // In wide UCar guidance the left panel takes roughly a quarter of the source
            // (map midpoint near x=1710 on 2736x800). Never exclude it on a card or in cruise.
            val panel = if (fullscreenGuidance && safe.width < view.width && spare >= width / 4f)
                width / 4f else 0f
            if (panel == 0f && centerX == .5f) spare / 2
            else ((width + panel) / 2f - cropWidth * centerX).roundToInt().coerceIn(0, spare)
        }
}
