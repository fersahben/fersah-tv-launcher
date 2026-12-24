package com.example.hizlitv

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Lightweight Home-key guard inspired by CleanYourTV:
 * - Short press HOME -> always returns cleanly to Hizli TV
 * - Long press HOME (> 500ms) -> opens Hizli TV Control Center from anywhere
 * Zero screen reading (canRetrieveWindowContent=false).
 */
class HomeKeyService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var homeDown = false
    private var longPressHandled = false

    private val longPressRunnable = Runnable {
        if (homeDown) {
            longPressHandled = true
            launchHizliTv(openControlCenter = true)
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_HOME) return false

        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount == 0) {
                    homeDown = true
                    longPressHandled = false
                    handler.removeCallbacks(longPressRunnable)
                    handler.postDelayed(longPressRunnable, 520L)
                }
                return true
            }
            KeyEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                val wasDown = homeDown
                homeDown = false
                if (wasDown && !longPressHandled) {
                    launchHizliTv(openControlCenter = false)
                }
                return true
            }
        }
        return false
    }

    private fun launchHizliTv(openControlCenter: Boolean) {
        try {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                if (openControlCenter) {
                    putExtra(MainActivity.EXTRA_OPEN_CC, true)
                }
            }
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Not reading window content
    }

    override fun onInterrupt() {
        handler.removeCallbacks(longPressRunnable)
    }
}
