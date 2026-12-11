package com.hm.dimmer

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

/**
 * ভলিউম আপ + ডাউন একসাথে চাপলে = ১ কম্বো।
 *  - ৩ কম্বো (দ্রুত পরপর) : অ্যাপ রিসেট
 *  - ২ কম্বো               : ডিমার বন্ধ + অ্যাপ বন্ধ -> ফোনের নিজস্ব হার্ডওয়্যার ব্রাইটনেস
 */
class KeyComboService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val downAt = HashMap<Int, Long>()
    private var comboHeld = false
    private var count = 0

    private val settle = Runnable {
        if (count == 2) exitToHardware()
        count = 0
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onKeyEvent(e: KeyEvent): Boolean {
        val k = e.keyCode
        if (k != KeyEvent.KEYCODE_VOLUME_UP && k != KeyEvent.KEYCODE_VOLUME_DOWN) return false

        if (e.action == KeyEvent.ACTION_DOWN) {
            if (e.repeatCount > 0) return comboHeld
            val now = System.currentTimeMillis()
            // "একসাথে" মানে ২ বাটনের মধ্যে সর্বোচ্চ PAIR_MS ব্যবধান
            downAt.entries.removeAll { now - it.value > PAIR_MS }
            downAt[k] = now
            if (downAt.size == 2 && !comboHeld) {
                comboHeld = true
                onCombo()
                return true
            }
            return comboHeld
        }

        if (e.action == KeyEvent.ACTION_UP) {
            downAt.remove(k)
            val consume = comboHeld
            if (downAt.isEmpty()) comboHeld = false
            return consume
        }
        return false
    }

    private fun onCombo() {
        count++
        handler.removeCallbacks(settle)
        buzz(30)
        if (count >= 3) {
            count = 0
            resetApp()
        } else {
            handler.postDelayed(settle, GAP_MS)
        }
    }

    private fun resetApp() {
        DimService.stop(this)
        Prefs.reset(this)
        MainActivity.current?.get()?.recreate()
        buzz(200)
        toast("অ্যাপ রিসেট হয়েছে")
    }

    private fun exitToHardware() {
        DimService.stop(this)
        MainActivity.current?.get()?.finishAndRemoveTask()
        buzz(80); handler.postDelayed({ buzz(80) }, 160)
        toast("ডিমার বন্ধ — ফোনের নিজস্ব ব্রাইটনেস চালু")
    }

    @Suppress("DEPRECATION")
    private fun buzz(ms: Long) {
        runCatching {
            val v = getSystemService(Vibrator::class.java)
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    companion object {
        private const val PAIR_MS = 600L   // দুই বাটনের মধ্যে সর্বোচ্চ ব্যবধান
        private const val GAP_MS = 1000L   // দুই কম্বোর মধ্যে সর্বোচ্চ ব্যবধান
    }
}
