package io.github.kotaooka.lyricz.overlay

enum class FloatingStep { Guide, AskNotifications, Start }

object FloatingSetup {
    fun next(canDraw: Boolean, sdk: Int, notificationsAllowed: Boolean, askedBefore: Boolean): FloatingStep = when {
        !canDraw -> FloatingStep.Guide
        sdk >= 33 && !notificationsAllowed && !askedBefore -> FloatingStep.AskNotifications
        else -> FloatingStep.Start
    }
}
