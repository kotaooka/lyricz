package io.github.kotaooka.lyricz.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class FloatingSwitchTest {
    private fun leave(
        enabled: Boolean = true,
        canDraw: Boolean = true,
        hasTrack: Boolean = true,
        screenOn: Boolean = true,
        rotating: Boolean = false,
    ) = FloatingSwitch.startsOnLeave(enabled, canDraw, hasTrack, screenOn, rotating)

    @Test
    fun `歌詞の画面が 1 つでも見えている間は小窓を隠し全部離れると出す`() {
        val switch = FloatingSwitch()
        assertEquals(true, switch.windowShown.value)
        switch.screenShown()
        assertEquals(false, switch.windowShown.value)
        switch.screenShown()
        switch.screenHidden()
        assertEquals(false, switch.windowShown.value)
        switch.screenHidden()
        assertEquals(true, switch.windowShown.value)
    }

    @Test
    fun `設定がオンで曲があり許可があればアプリを離れたときに小窓を始める`() {
        assertEquals(true, leave())
    }

    @Test
    fun `設定がオフか許可や曲が無いか画面を消したか回転しただけなら始めない`() {
        assertEquals(false, leave(enabled = false))
        assertEquals(false, leave(canDraw = false))
        assertEquals(false, leave(hasTrack = false))
        assertEquals(false, leave(screenOn = false))
        assertEquals(false, leave(rotating = true))
    }
}
