package io.github.kotaooka.lyricz.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class FloatingSetupTest {
    @Test
    fun `重ねて表示の許可が無ければ説明を出す`() {
        assertEquals(FloatingStep.Guide, FloatingSetup.next(canDraw = false, sdk = 36, notificationsAllowed = true, askedBefore = false))
    }

    @Test
    fun `Android 13以降で通知が許可されておらずまだ聞いていなければ通知の許可を求める`() {
        assertEquals(FloatingStep.AskNotifications, FloatingSetup.next(canDraw = true, sdk = 33, notificationsAllowed = false, askedBefore = false))
    }

    @Test
    fun `通知の許可は1度聞いたら次からは聞かずに開く`() {
        assertEquals(FloatingStep.Start, FloatingSetup.next(canDraw = true, sdk = 36, notificationsAllowed = false, askedBefore = true))
    }

    @Test
    fun `Android 12以前は通知の許可を求めずに開く`() {
        assertEquals(FloatingStep.Start, FloatingSetup.next(canDraw = true, sdk = 32, notificationsAllowed = false, askedBefore = false))
    }

    @Test
    fun `両方そろっていれば開く`() {
        assertEquals(FloatingStep.Start, FloatingSetup.next(canDraw = true, sdk = 36, notificationsAllowed = true, askedBefore = false))
    }

    @Test
    fun `許可の画面からすぐ戻れば小窓を開き許可が無ければやめ時間がたってからなら何もしない`() {
        assertEquals(PermissionReturn.Start, FloatingSetup.afterPermission(canDraw = true, elapsedMs = 30_000))
        assertEquals(PermissionReturn.Cancel, FloatingSetup.afterPermission(canDraw = false, elapsedMs = 30_000))
        assertEquals(PermissionReturn.Ignore, FloatingSetup.afterPermission(canDraw = true, elapsedMs = 10 * 60_000))
        assertEquals(PermissionReturn.Cancel, FloatingSetup.afterPermission(canDraw = false, elapsedMs = 10 * 60_000))
    }
}
