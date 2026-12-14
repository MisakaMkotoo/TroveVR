package com.exodidio.tune

import android.content.Context
import android.media.AudioManager
import kotlin.math.roundToInt

internal fun currentSystemMusicVolume(context: Context): Float {
    val manager = context.getSystemService(AudioManager::class.java) ?: return 0f
    return normalizeSystemMusicVolume(
        current = manager.getStreamVolume(AudioManager.STREAM_MUSIC),
        maximum = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
    )
}

internal fun setSystemMusicVolume(context: Context, volume: Float) {
    val manager = context.getSystemService(AudioManager::class.java) ?: return
    val maximum = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    manager.setStreamVolume(AudioManager.STREAM_MUSIC, (maximum * volume.coerceIn(0f, 1f)).roundToInt(), 0)
}

internal fun normalizeSystemMusicVolume(current: Int, maximum: Int): Float =
    current.coerceIn(0, maximum.coerceAtLeast(1)).toFloat() / maximum.coerceAtLeast(1)

internal fun adjustSystemMusicVolume(current: Float, maximum: Int, direction: Int): Float =
    normalizeSystemMusicVolume(
        current = (current.coerceIn(0f, 1f) * maximum.coerceAtLeast(1)).roundToInt() + direction,
        maximum = maximum,
    )
