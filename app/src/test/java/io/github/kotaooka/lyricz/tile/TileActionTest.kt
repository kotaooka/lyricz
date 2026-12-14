package io.github.kotaooka.lyricz.tile

import org.junit.Assert.assertEquals
import org.junit.Test

class TileActionTest {
    @Test
    fun `シートにする設定ではいつもシートを開く`() {
        assertEquals(TileAction.OpenSheet, TileAction.of(opensFloating = false, floatingRunning = false))
        assertEquals(TileAction.OpenSheet, TileAction.of(opensFloating = false, floatingRunning = true))
    }

    @Test
    fun `小窓にする設定で小窓が閉じていれば小窓を開く`() {
        assertEquals(TileAction.StartFloating, TileAction.of(opensFloating = true, floatingRunning = false))
    }

    @Test
    fun `小窓にする設定で小窓が開いていれば閉じる`() {
        assertEquals(TileAction.StopFloating, TileAction.of(opensFloating = true, floatingRunning = true))
    }

    @Test
    fun `小窓にする設定で小窓が開いている間だけタイルをオンに見せる`() {
        assertEquals(true, TileAction.active(opensFloating = true, floatingRunning = true))
        assertEquals(false, TileAction.active(opensFloating = true, floatingRunning = false))
        assertEquals(false, TileAction.active(opensFloating = false, floatingRunning = true))
    }
}
