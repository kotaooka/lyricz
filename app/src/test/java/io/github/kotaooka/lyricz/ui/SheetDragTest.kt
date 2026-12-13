package io.github.kotaooka.lyricz.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SheetDragTest {
    private val sheet = 1440f
    private val maxGrow = 960f

    @Test
    fun `シートの高さの1割強上に引いて離すと全画面になる`() {
        assertEquals(SheetSettle.Expand, SheetDrag.settle(offset = -200f, velocity = 0f, sheetPx = sheet))
    }

    @Test
    fun `少しだけ上に引いて離すと元の高さに戻る`() {
        assertEquals(SheetSettle.Stay, SheetDrag.settle(offset = -100f, velocity = 0f, sheetPx = sheet))
    }

    @Test
    fun `短く上に払うと全画面になる`() {
        assertEquals(SheetSettle.Expand, SheetDrag.settle(offset = -40f, velocity = -1500f, sheetPx = sheet))
    }

    @Test
    fun `4分の1ほど下に引いて離すと閉じる`() {
        assertEquals(SheetSettle.Dismiss, SheetDrag.settle(offset = 400f, velocity = 0f, sheetPx = sheet))
    }

    @Test
    fun `短く下に払うと閉じる`() {
        assertEquals(SheetSettle.Dismiss, SheetDrag.settle(offset = 40f, velocity = 1500f, sheetPx = sheet))
    }

    @Test
    fun `上に引いてから下に払うと全画面にしない`() {
        assertEquals(SheetSettle.Stay, SheetDrag.settle(offset = -200f, velocity = 1500f, sheetPx = sheet))
    }

    @Test
    fun `歌詞の上で指を上に動かすと歌詞より先にシートが伸びる`() {
        assertEquals(-30f, SheetDrag.beforeScroll(offset = 0f, delta = -30f, maxGrow = maxGrow))
    }

    @Test
    fun `伸びきったらそれ以上は歌詞に回す`() {
        assertEquals(-10f, SheetDrag.beforeScroll(offset = -950f, delta = -30f, maxGrow = maxGrow))
    }

    @Test
    fun `伸ばした後に指を下に戻すと先にシートが縮む`() {
        assertEquals(50f, SheetDrag.beforeScroll(offset = -50f, delta = 80f, maxGrow = maxGrow))
    }

    @Test
    fun `元の高さで指を下に動かすとまず歌詞をスクロールする`() {
        assertEquals(0f, SheetDrag.beforeScroll(offset = 0f, delta = 30f, maxGrow = maxGrow))
    }

    @Test
    fun `歌詞が先頭まで戻った残りでシートが下がる`() {
        assertEquals(30f, SheetDrag.afterScroll(delta = 30f))
    }

    @Test
    fun `歌詞が上に余った分はシートを動かさない`() {
        assertEquals(0f, SheetDrag.afterScroll(delta = -30f))
    }

    @Test
    fun `下に引いてから上に払うと全画面にせず元に戻す`() {
        assertEquals(SheetSettle.Stay, SheetDrag.settle(offset = 200f, velocity = -1500f, sheetPx = sheet))
    }
}
