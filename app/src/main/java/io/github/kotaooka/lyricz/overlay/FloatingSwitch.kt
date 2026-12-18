package io.github.kotaooka.lyricz.overlay

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FloatingSwitch {
    private val _windowShown = MutableStateFlow(true)
    val windowShown: StateFlow<Boolean> = _windowShown.asStateFlow()

    private var screens = 0
    private var starting = false
    private var skip = false

    fun skipNextLeave() {
        skip = true
    }

    fun leaving(allowed: Boolean): Boolean {
        starting = allowed && !skip
        return starting
    }

    fun claimed() {
        starting = false
    }

    fun returned(): Boolean {
        val stop = starting
        starting = false
        skip = false
        return stop
    }

    fun screenShown() {
        screens++
        _windowShown.value = false
    }

    fun screenHidden() {
        screens = (screens - 1).coerceAtLeast(0)
        starting = false
        _windowShown.value = screens == 0
    }

    companion object {
        fun startsOnLeave(enabled: Boolean, canDraw: Boolean, hasTrack: Boolean, screenOn: Boolean, rotating: Boolean): Boolean =
            enabled && canDraw && hasTrack && screenOn && !rotating
    }
}
