package io.github.kotaooka.lyricz.tile

enum class TileAction {
    OpenSheet, StartFloating, StopFloating;

    companion object {
        fun of(opensFloating: Boolean, floatingRunning: Boolean): TileAction = when {
            !opensFloating -> OpenSheet
            floatingRunning -> StopFloating
            else -> StartFloating
        }

        fun active(opensFloating: Boolean, floatingRunning: Boolean): Boolean = opensFloating && floatingRunning
    }
}
