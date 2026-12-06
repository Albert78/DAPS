package de.dh.daps.ui.common.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.hardware.SensorManager
import android.view.OrientationEventListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

fun Context.findActivity(): Activity? {
    var currentContext = this
    while (currentContext is ContextWrapper) {
        if (currentContext is Activity) return currentContext
        currentContext = currentContext.baseContext
    }
    return null
}

/**
 * Listens to physical device orientation via hardware accelerometer sensor,
 * regardless of whether system Auto-Rotate setting is enabled or disabled.
 *
 * Returns `null` initially until the first hardware sensor reading is received,
 * preventing race conditions and false initial orientation detections during screen transitions.
 */
@Composable
fun rememberPhysicalOrientation(): Int? {
    val context = LocalContext.current
    var physicalOrientation by remember {
        mutableStateOf<Int?>(null)
    }

    DisposableEffect(context) {
        val listener = object : OrientationEventListener(context, SensorManager.SENSOR_DELAY_UI) {
            override fun onOrientationChanged(degrees: Int) {
                if (degrees == ORIENTATION_UNKNOWN) return
                val newOrientation = when (degrees) {
                    in 65..115, in 245..295 -> Configuration.ORIENTATION_LANDSCAPE
                    in 0..35, in 325..359, in 145..215 -> Configuration.ORIENTATION_PORTRAIT
                    else -> physicalOrientation
                }
                if (newOrientation != physicalOrientation) {
                    physicalOrientation = newOrientation
                }
            }
        }
        if (listener.canDetectOrientation()) {
            listener.enable()
        }
        onDispose {
            listener.disable()
        }
    }
    return physicalOrientation
}

/**
 * Temporarily locks or sets the requested orientation on the host Activity,
 * restoring the previous requested orientation when disposing.
 */
@Composable
fun LockScreenOrientation(requestedOrientation: Int) {
    val context = LocalContext.current
    DisposableEffect(requestedOrientation) {
        val activity = context.findActivity() ?: return@DisposableEffect onDispose {}
        val originalOrientation = activity.requestedOrientation
        activity.requestedOrientation = requestedOrientation
        onDispose {
            activity.requestedOrientation = originalOrientation
        }
    }
}