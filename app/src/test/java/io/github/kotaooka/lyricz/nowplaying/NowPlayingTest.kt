package io.github.kotaooka.lyricz.nowplaying

import io.github.kotaooka.lyricz.lyrics.TrackQuery
import org.junit.Assert.assertEquals
import org.junit.Test

class NowPlayingTest {
    private fun track(playing: Boolean, speed: Float = 1f) = NowPlaying(
        packageName = "com.qobuz.music",
        title = "Paper Moons Over Lisbon",
        artist = "The Harbor Lights",
        album = "Low Tide Letters",
        durationMs = 214_000,
        positionMs = 60_000,
        positionUpdatedAtMs = 1_000_000,
        speed = speed,
        isPlaying = playing,
    )

    @Test
    fun `再生中は更新からの経過時間だけ位置が進む`() {
        assertEquals(63_000, track(playing = true).positionAt(1_003_000))
    }

    @Test
    fun `再生速度が倍なら倍進む`() {
        assertEquals(66_000, track(playing = true, speed = 2f).positionAt(1_003_000))
    }

    @Test
    fun `一時停止中は位置が止まったまま`() {
        assertEquals(60_000, track(playing = false).positionAt(1_500_000))
    }

    @Test
    fun `位置は曲の長さを超えない`() {
        assertEquals(214_000, track(playing = true).positionAt(9_000_000))
    }

    @Test
    fun `歌詞を探す条件に曲名とアーティストとアルバムと長さを渡す`() {
        assertEquals(
            TrackQuery("Paper Moons Over Lisbon", "The Harbor Lights", "Low Tide Letters", 214_000),
            track(playing = true).query,
        )
    }

    @Test
    fun `再生ボタンは表示と同じく再生中のときだけ一時停止を送り読み込み中などは再生を送る`() {
        assertEquals(android.view.KeyEvent.KEYCODE_MEDIA_PAUSE, PlayerKeys.toggle(isPlaying = true))
        assertEquals(android.view.KeyEvent.KEYCODE_MEDIA_PLAY, PlayerKeys.toggle(isPlaying = false))
    }
}
