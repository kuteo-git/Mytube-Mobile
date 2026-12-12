package com.mytube.app.domain.player

import kotlin.math.abs

/** What the lock screen was told, and when (wall clock, seconds). */
data class LockScreenClock(
    val positionSeconds: Double,
    val playing: Boolean,
    val durationSeconds: Double,
    val atSeconds: Double,
)

/**
 * Whether the lock screen has to be told again.
 *
 * iOS carries its clock on from the rate it was given, so it needs telling
 * when the rate or the length changes, or when its clock has drifted from the
 * player's (a seek, a stall). Told on every tick instead, it was a message to
 * the system four times a second for as long as anything played: a tenth of
 * the app's CPU in the background, with the tick (simulator, 2.5% against
 * 2.25%).
 */
fun lockScreenStale(told: LockScreenClock?, now: LockScreenClock): Boolean {
    if (told == null) return true
    if (told.playing != now.playing || told.durationSeconds != now.durationSeconds) return true
    val carried = told.positionSeconds + if (told.playing) now.atSeconds - told.atSeconds else 0.0
    return abs(carried - now.positionSeconds) > LOCK_SCREEN_DRIFT_SECONDS
}

private const val LOCK_SCREEN_DRIFT_SECONDS = 1.0
