package com.oppzippy.openscq30.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.OrientationEventListener
import android.view.Surface
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

internal fun portraitRequest(angle: Int, naturalPortrait: Boolean): Int? {
    if (angle !in 0..359) return null
    val upright = if (naturalPortrait) 0 else 270
    return when ((angle - upright + 360) % 360) {
        in 0..25, in 335..359 -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        in 155..205 -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
        else -> null
    }
}

// Some phones suppress 180° for sensorPortrait. Request only stable, near-vertical poses.
@Suppress("DEPRECATION")
internal fun Activity.followPortrait(owner: LifecycleOwner) {
    val rotation = windowManager.defaultDisplay.rotation
    val portrait = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val natural = portrait == (rotation == Surface.ROTATION_0 || rotation == Surface.ROTATION_180)
    val sensor = object : OrientationEventListener(this) {
        override fun onOrientationChanged(orientation: Int) {
            val next = portraitRequest(orientation, natural) ?: return
            if (requestedOrientation != next && !isInMultiWindowMode && !isFinishing) {
                requestedOrientation = next
            }
        }
    }
    if (sensor.canDetectOrientation()) {
        owner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) = sensor.enable()
            override fun onPause(owner: LifecycleOwner) = sensor.disable()
        })
    }
}
