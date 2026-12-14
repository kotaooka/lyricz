package io.github.kotaooka.lyricz

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class DebugPlayerActivity : Activity() {
    private lateinit var session: MediaSession
    private lateinit var label: TextView
    private var title = DemoSong.TITLE
    private var playing = true
    private var basePosition = 58_000L
    private var baseAt = SystemClock.elapsedRealtime()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = MediaSession(this, "lyricz-debug").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { if (!playing) togglePlay() }
                override fun onPause() { if (playing) togglePlay() }
                override fun onSeekTo(pos: Long) = seekTo(pos)
                override fun onSkipToNext() = switchBy(1)
                override fun onSkipToPrevious() = switchBy(-1)
            })
            isActive = true
        }
        label = TextView(this).apply { textSize = 16f }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            addView(label)
            addButton("時刻つきの架空の曲") { switchTo(DemoSong.TITLE) }
            addButton("時刻なしの架空の曲") { switchTo(DemoSong.PLAIN_TITLE) }
            addButton("見つからない架空の曲") { switchTo(DemoSong.MISSING_TITLE) }
            addButton("韓国語と英語の架空の曲") { switchTo(DemoSong.MIXED_TITLE) }
            addButton("英語とスペイン語の架空の曲") { switchTo(DemoSong.SPANISH_TITLE) }
            addButton("再生／一時停止") { togglePlay() }
            addButton("10 秒進める") { seekBy(10_000) }
            addButton("最初へ") { seekTo(0) }
        }
        setContentView(layout)
        publish()
    }

    private fun LinearLayout.addButton(text: String, onClick: () -> Unit) {
        addView(Button(context).apply {
            this.text = text
            setOnClickListener { onClick() }
        })
    }

    private fun currentPosition(): Long =
        if (playing) basePosition + (SystemClock.elapsedRealtime() - baseAt) else basePosition

    private fun switchTo(newTitle: String) {
        title = newTitle
        seekTo(58_000)
    }

    private fun switchBy(step: Int) {
        val titles = DemoSong.TITLES
        switchTo(titles[(titles.indexOf(title) + step + titles.size) % titles.size])
    }

    private fun togglePlay() {
        basePosition = currentPosition()
        baseAt = SystemClock.elapsedRealtime()
        playing = !playing
        publish()
    }

    private fun seekBy(delta: Long) = seekTo(currentPosition() + delta)

    private fun seekTo(position: Long) {
        basePosition = position.coerceIn(0, DemoSong.DURATION_MS)
        baseAt = SystemClock.elapsedRealtime()
        publish()
    }

    private fun publish() {
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, DemoSong.ARTIST)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, DemoSong.ALBUM)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, DemoSong.DURATION_MS)
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork())
                .build(),
        )
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SEEK_TO or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, basePosition, if (playing) 1f else 0f, baseAt)
                .build(),
        )
        label.text = "テスト用の再生：$title（${if (playing) "再生中" else "一時停止"}）"
    }

    private fun artwork(): Bitmap {
        val size = 600
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val u = size / 100f
        c.drawColor(0xFF2E1F14.toInt())
        p.color = 0xFFF4EEE4.toInt(); c.drawCircle(50 * u, 54 * u, 36 * u, p)
        p.color = 0xFFFFFFFF.toInt(); c.drawCircle(42 * u, 50 * u, 20 * u, p)
        p.color = 0xFFC9781F.toInt()
        c.drawPath(Path().apply { moveTo(50 * u, 26 * u); quadTo(84 * u, 34 * u, 80 * u, 62 * u); quadTo(70 * u, 84 * u, 44 * u, 82 * u); quadTo(60 * u, 66 * u, 56 * u, 50 * u); quadTo(54 * u, 36 * u, 50 * u, 26 * u); close() }, p)
        p.color = 0xFFE9873A.toInt(); c.drawCircle(66 * u, 50 * u, 5 * u, p); c.drawCircle(62 * u, 68 * u, 4 * u, p)
        p.color = 0xFF8A4B14.toInt(); c.drawCircle(72 * u, 60 * u, 3.5f * u, p)
        return bitmap
    }

    override fun onDestroy() {
        session.release()
        super.onDestroy()
    }
}
