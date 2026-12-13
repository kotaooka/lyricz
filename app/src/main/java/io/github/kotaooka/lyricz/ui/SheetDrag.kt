package io.github.kotaooka.lyricz.ui

enum class SheetSettle { Expand, Dismiss, Stay }

object SheetDrag {
    private const val EXPAND_FRACTION = 0.12f
    private const val DISMISS_FRACTION = 0.25f

    fun settle(offset: Float, velocity: Float, sheetPx: Float, flingPx: Float = 1000f): SheetSettle = when {
        velocity < -flingPx -> if (offset > 0f) SheetSettle.Stay else SheetSettle.Expand
        velocity > flingPx -> if (offset < 0f) SheetSettle.Stay else SheetSettle.Dismiss
        offset < -sheetPx * EXPAND_FRACTION -> SheetSettle.Expand
        offset > sheetPx * DISMISS_FRACTION -> SheetSettle.Dismiss
        else -> SheetSettle.Stay
    }

    fun beforeScroll(offset: Float, delta: Float, maxGrow: Float): Float = when {
        delta < 0f -> delta.coerceAtLeast(-maxGrow - offset).coerceAtMost(0f)
        offset < 0f -> delta.coerceAtMost(-offset)
        else -> 0f
    }

    fun afterScroll(delta: Float): Float = delta.coerceAtLeast(0f)
}
