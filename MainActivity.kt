package com.hm.dimmer

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import java.lang.ref.WeakReference

class MainActivity : Activity() {

    private lateinit var sw: Switch
    private lateinit var seek: SeekBar
    private lateinit var label: TextView
    private lateinit var a11yStatus: TextView
    private var syncing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = WeakReference(this)
        val d = resources.displayMetrics.density
        val pad = (24 * d).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "স্ক্রিন ডিমার"
            textSize = 28f
            gravity = Gravity.CENTER_HORIZONTAL
        })
        root.addView(TextView(this).apply {
            text = "সিস্টেম ব্রাইটনেসের চেয়েও বেশি অন্ধকার করুন"
            textSize = 14f
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, pad / 2, 0, pad)
        })

        sw = Switch(this).apply { text = "ডিমার চালু"; textSize = 18f }
        root.addView(sw)

        label = TextView(this).apply { textSize = 18f; setPadding(0, pad, 0, pad / 3) }
        root.addView(label)

        seek = SeekBar(this).apply { max = 90 }
        root.addView(seek)

        root.addView(Button(this).apply {
            text = "Overlay পারমিশন সেটিং খুলুন"
            setOnClickListener { openOverlaySettings() }
        })

        root.addView(TextView(this).apply {
            text = "ভলিউম শর্টকাট (নিরাপত্তা)"
            textSize = 18f
            setPadding(0, pad, 0, pad / 3)
        })
        a11yStatus = TextView(this).apply { textSize = 14f }
        root.addView(a11yStatus)
        root.addView(TextView(this).apply {
            text = "• ভলিউম আপ + ডাউন একসাথে ৩ বার = অ্যাপ রিসেট\n" +
                    "• ভলিউম আপ + ডাউন একসাথে ২ বার = ডিমার বন্ধ + অ্যাপ বন্ধ, ফোনের নিজস্ব ব্রাইটনেস চালু\n" +
                    "(প্রতিবার চাপের পর ১ সেকেন্ডের মধ্যে পরেরবার চাপুন; ২ বারের কাজটি ১ সেকেন্ড পরে হয়)"
            textSize = 14f
            setPadding(0, pad / 3, 0, pad / 2)
        })
        root.addView(Button(this).apply {
            text = "Accessibility সেটিং খুলুন (শর্টকাট চালু করতে)"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        root.addView(TextView(this).apply {
            text = "সেটিং-এ \"ইনস্টল করা অ্যাপ\" বা \"Downloaded apps\" এর ভেতর \"স্ক্রিন ডিমার\" খুঁজে চালু করুন।\n\n" +
                    "Android 13-এ চালু করা না গেলে: Settings → Apps → স্ক্রিন ডিমার → উপরের ডানে ⋮ → \"Allow restricted settings\", তারপর আবার চেষ্টা করুন।\n\n" +
                    "নোটিফিকেশন শেডের এডিট অপশন থেকে \"স্ক্রিন ডিমার\" টাইল যোগ করলে এক ট্যাপে অন/অফ করা যাবে।"
            textSize = 13f
            setPadding(0, pad / 2, 0, pad)
        })

        setContentView(ScrollView(this).apply { addView(root) })

        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                label.text = "ডিমিং: $p%"
                if (!fromUser) return
                Prefs.setLevel(this@MainActivity, p)
                if (Prefs.enabled(this@MainActivity)) DimService.start(this@MainActivity)
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })

        sw.setOnCheckedChangeListener { _, on ->
            if (syncing) return@setOnCheckedChangeListener
            if (on) {
                if (!Settings.canDrawOverlays(this)) {
                    syncing = true; sw.isChecked = false; syncing = false
                    openOverlaySettings()
                } else {
                    DimService.start(this)
                }
            } else {
                DimService.stop(this)
            }
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        syncing = true
        seek.progress = Prefs.level(this)
        label.text = "ডিমিং: ${Prefs.level(this)}%"
        sw.isChecked = Prefs.enabled(this) && Settings.canDrawOverlays(this)
        syncing = false
        a11yStatus.text = if (isShortcutOn()) "অবস্থা: চালু ✅" else "অবস্থা: বন্ধ ❌ (নিচের বাটন থেকে চালু করুন)"
    }

    override fun onDestroy() {
        if (current?.get() === this) current = null
        super.onDestroy()
    }

    private fun isShortcutOn(): Boolean {
        val s = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        return s.contains("$packageName/") && s.contains("KeyComboService")
    }

    private fun openOverlaySettings() {
        startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        )
    }

    companion object {
        var current: WeakReference<MainActivity>? = null
    }
}
