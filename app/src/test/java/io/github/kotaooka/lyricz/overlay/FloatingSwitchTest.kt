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
    fun `離れかけて画面が隠れる前に戻ったら始めた小窓を止める`() {
        val switch = FloatingSwitch()
        assertEquals(true, switch.leaving(true))
        assertEquals(true, switch.returned())
        assertEquals(false, switch.returned())
    }

    @Test
    fun `画面が隠れた後に戻ったときは小窓を止めない`() {
        val switch = FloatingSwitch()
        switch.screenShown()
        switch.leaving(true)
        switch.screenHidden()
        assertEquals(false, switch.returned())
    }

    @Test
    fun `ファイル選びや許可の画面を開くときは一度だけ小窓を始めない`() {
        val switch = FloatingSwitch()
        switch.skipNextLeave()
        assertEquals(false, switch.leaving(true))
        assertEquals(false, switch.returned())
        assertEquals(true, switch.leaving(true))
        assertEquals(false, FloatingSwitch().leaving(false))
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

    @Test
    fun `離れかけて始めた小窓をタイルやボタンで開き直したら戻っても止めない`() {
        val switch = FloatingSwitch()
        switch.leaving(true)
        switch.claimed()
        assertEquals(false, switch.returned())
    }
}
