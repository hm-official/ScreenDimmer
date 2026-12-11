package com.hm.dimmer

import android.content.Context

object Prefs {
    const val DEFAULT_LEVEL = 50

    private fun sp(c: Context) = c.getSharedPreferences("dimmer", Context.MODE_PRIVATE)

    fun level(c: Context): Int = sp(c).getInt("level", DEFAULT_LEVEL)
    fun setLevel(c: Context, v: Int) = sp(c).edit().putInt("level", v).apply()

    fun enabled(c: Context): Boolean = sp(c).getBoolean("enabled", false)
    fun setEnabled(c: Context, v: Boolean) = sp(c).edit().putBoolean("enabled", v).apply()

    fun reset(c: Context) = sp(c).edit().clear().apply()
}
