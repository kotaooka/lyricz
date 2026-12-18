package io.github.kotaooka.lyricz.overlay

enum class FloatingStep { Guide, AskNotifications, Start }

enum class PermissionReturn { Start, Cancel, Ignore }

object FloatingSetup {
    fun next(canDraw: Boolean, sdk: Int, notificationsAllowed: Boolean, askedBefore: Boolean): FloatingStep = when {
        !canDraw -> FloatingStep.Guide
        sdk >= 33 && !notificationsAllowed && !askedBefore -> FloatingStep.AskNotifications
        else -> FloatingStep.Start
    }

    fun afterPermission(canDraw: Boolean, elapsedMs: Long): PermissionReturn = when {
        !canDraw -> PermissionReturn.Cancel
        elapsedMs <= PERMISSION_RETURN_MS -> PermissionReturn.Start
        else -> PermissionReturn.Ignore
    }

    private const val PERMISSION_RETURN_MS = 3 * 60_000L
}
