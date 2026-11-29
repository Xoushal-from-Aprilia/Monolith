package com.monolith.app.ui

import android.os.SystemClock
import androidx.navigation.NavHostController

/** when the app last went back a screen (uptime ms) */
internal object NavGuard {
    @Volatile var lastPop = 0L
    /** a second "back" within this time is the same "back" fired twice, not the user asking again */
    const val WINDOW = 600L
}

/**
 * Goes back one screen, safely. Two "back"s in a row used to close two screens: a screen that is leaving still
 * draws for a moment during its exit animation, and if it then noticed its data was gone (the photo just sent,
 * the group just left) it went back once more, closing the chat below or, from the first screen, leaving the
 * app with no screen at all (all black, stuck). So: never from the first screen, and only once per moment.
 */
fun NavHostController.back(): Boolean {
    if (previousBackStackEntry == null) return false
    val t = SystemClock.uptimeMillis()
    if (t - NavGuard.lastPop < NavGuard.WINDOW) return false
    NavGuard.lastPop = t
    return popBackStack()
}

/** back to [route] (usually "home"), counted as a "back" too */
fun NavHostController.backTo(route: String): Boolean {
    NavGuard.lastPop = SystemClock.uptimeMillis()
    return popBackStack(route, inclusive = false)
}
