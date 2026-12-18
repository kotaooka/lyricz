package io.github.kotaooka.lyricz.nowplaying

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionPickerTest {
    private val qobuzPlaying = SessionState("com.qobuz.music", isPlaying = true)
    private val qobuzPaused = SessionState("com.qobuz.music", isPlaying = false)
    private val otherPlaying = SessionState("com.example.player", isPlaying = true)
    private val otherPaused = SessionState("com.example.player", isPlaying = false)

    @Test
    fun `Qobuzが再生中ならほかのアプリが再生中でもQobuzを選ぶ`() {
        assertEquals(1, SessionPicker.pick(listOf(otherPlaying, qobuzPlaying)))
    }

    @Test
    fun `Qobuzが止まっていて他が再生中なら再生中のアプリを選ぶ`() {
        assertEquals(1, SessionPicker.pick(listOf(qobuzPaused, otherPlaying)))
    }

    @Test
    fun `どれも止まっていればQobuzを選ぶ`() {
        assertEquals(1, SessionPicker.pick(listOf(otherPaused, qobuzPaused)))
    }

    @Test
    fun `どれも止まっていてQobuzが無ければ選ばない`() {
        assertNull(SessionPicker.pick(listOf(otherPaused)))
    }

    @Test
    fun `音楽アプリが無ければ選ばない`() {
        assertNull(SessionPicker.pick(emptyList()))
    }

    @Test
    fun `表示していたアプリを一時停止しても選び続ける`() {
        assertEquals(0, SessionPicker.pick(listOf(otherPaused), shown = "com.example.player"))
    }

    @Test
    fun `表示していたアプリを一時停止したらQobuzが止まっていてもそちらを選ぶ`() {
        assertEquals(1, SessionPicker.pick(listOf(qobuzPaused, otherPaused), shown = "com.example.player"))
    }

    @Test
    fun `表示していたアプリが止まっていても他が再生中なら再生中を選ぶ`() {
        assertEquals(1, SessionPicker.pick(listOf(otherPaused, SessionState("com.example.radio", isPlaying = true)), shown = "com.example.player"))
    }

    @Test
    fun `曲名の無いセッションは再生中でも選ばず止めたQobuzを選ぶ`() {
        assertEquals(1, SessionPicker.pick(listOf(SessionState("com.example.ad", isPlaying = true, hasTitle = false), qobuzPaused)))
        assertNull(SessionPicker.pick(listOf(SessionState("com.qobuz.music", isPlaying = true, hasTitle = false))))
    }
}
