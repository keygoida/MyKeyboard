package com.example.mykeyboard

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color

class Prefs(ctx: Context) {
    val sp: SharedPreferences = ctx.getSharedPreferences("kb_settings", Context.MODE_PRIVATE)

    companion object {
        val COLOR_DEFAULTS = linkedMapOf(
            "c_bg" to "#1C1C1E",
            "c_key" to "#3A3A3C",
            "c_special" to "#2C2C2E",
            "c_accent" to "#0A84FF",
            "c_text" to "#FFFFFF"
        )
    }

    private fun i(k: String, d: Int) = sp.getInt(k, d)
    private fun b(k: String, d: Boolean) = sp.getBoolean(k, d)

    val keyHeight get() = i("keyHeight", 48)
    val gap get() = i("gap", 3)
    val widthPct get() = i("widthPct", 100)
    val align get() = i("align", 1)
    val textSize get() = i("textSize", 20)
    val corner get() = i("corner", 8)
    val bottomPad get() = i("bottomPad", 6)
    val vibrate get() = b("vibrate", true)
    val numberRow get() = b("numberRow", true)

    fun colorStr(key: String): String = sp.getString(key, COLOR_DEFAULTS[key]) ?: COLOR_DEFAULTS[key]!!

    fun color(key: String): Int =
        try {
            Color.parseColor(colorStr(key))
        } catch (e: Exception) {
            Color.parseColor(COLOR_DEFAULTS[key])
        }
}
