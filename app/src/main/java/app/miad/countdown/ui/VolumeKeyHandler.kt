package app.miad.countdown.ui

import android.view.KeyEvent
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider

object VolumeKeyDispatcher {
    @Volatile
    var onVolumePress: (() -> Unit)? = null

    fun handleKeyEvent(event: KeyEvent?): Boolean {
        val cb = onVolumePress ?: return false
        if (event == null) return false
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                cb.invoke()
            }
            return true
        }
        return false
    }
}

/**
 * Intercepts hardware Volume Up / Volume Down presses (+1 counting) while a Focus screen or Dialog is open.
 * Automatically restores the original window callback & clears the dispatcher when disposed.
 */
@Composable
fun VolumeKeyCounterEffect(
    enabled: Boolean,
    onVolumePress: () -> Unit
) {
    val latestCallback by rememberUpdatedState(onVolumePress)
    val view = LocalView.current

    DisposableEffect(enabled, view) {
        if (!enabled) {
            onDispose { }
        } else {
            val handler: () -> Unit = { latestCallback() }
            VolumeKeyDispatcher.onVolumePress = handler

            val dialogWindow: Window? = (view.parent as? DialogWindowProvider)?.window
            val originalCallback: Window.Callback? = dialogWindow?.callback
            if (dialogWindow != null && originalCallback != null) {
                dialogWindow.callback = object : Window.Callback by originalCallback {
                    override fun dispatchKeyEvent(event: KeyEvent?): Boolean {
                        if (VolumeKeyDispatcher.handleKeyEvent(event)) return true
                        return originalCallback.dispatchKeyEvent(event)
                    }
                }
            }

            onDispose {
                if (VolumeKeyDispatcher.onVolumePress === handler) {
                    VolumeKeyDispatcher.onVolumePress = null
                }
                if (dialogWindow != null && originalCallback != null) {
                    dialogWindow.callback = originalCallback
                }
            }
        }
    }
}
