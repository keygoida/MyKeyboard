package com.example.mykeyboard

import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class KeyboardService : InputMethodService() {

    private enum class Mode { RU, EN, SYM }

    private var mode = Mode.RU
    private var shift = false
    private lateinit var prefs: Prefs
    private lateinit var outer: FrameLayout
    private lateinit var root: LinearLayout
    private val handler = Handler(Looper.getMainLooper())

    private var cBg = Color.BLACK
    private var cKey = Color.DKGRAY
    private var cSpecial = Color.DKGRAY
    private var cAccent = Color.BLUE
    private var cText = Color.WHITE

    private val repeatRunnable = object : Runnable {
        override fun run() {
            backspace()
            handler.postDelayed(this, 50)
        }
    }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        if (::root.isInitialized) {
            render()
            applyNavBar()
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        prefs.sp.registerOnSharedPreferenceChangeListener(prefListener)
    }

    override fun onDestroy() {
        prefs.sp.unregisterOnSharedPreferenceChangeListener(prefListener)
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        outer = FrameLayout(this)
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        outer.addView(
            root,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        render()
        applyNavBar()
        return outer
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        shift = false
        if (::root.isInitialized) {
            render()
            applyNavBar()
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::root.isInitialized) render()
    }

    private fun luminance(c: Int): Double =
        (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0

    private fun applyNavBar() {
        val w = window?.window ?: return
        w.navigationBarColor = cBg
        if (Build.VERSION.SDK_INT >= 26) {
            val flags = w.decorView.systemUiVisibility
            val light = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            w.decorView.systemUiVisibility =
                if (luminance(cBg) > 0.6) flags or light else flags and light.inv()
        }
    }

    private fun render() {
        cBg = prefs.color("c_bg")
        cKey = prefs.color("c_key")
        cSpecial = prefs.color("c_special")
        cAccent = prefs.color("c_accent")
        cText = prefs.color("c_text")

        outer.setBackgroundColor(cBg)

        val screenW = resources.displayMetrics.widthPixels
        val pct = prefs.widthPct
        val w = if (pct >= 100) FrameLayout.LayoutParams.MATCH_PARENT else screenW * pct / 100
        val grav = when (prefs.align) {
            0 -> Gravity.START
            2 -> Gravity.END
            else -> Gravity.CENTER_HORIZONTAL
        }
        root.layoutParams = FrameLayout.LayoutParams(w, FrameLayout.LayoutParams.WRAP_CONTENT, grav)
        root.setPadding(dp(3), dp(6), dp(3), dp(prefs.bottomPad))
        root.removeAllViews()

        when (mode) {
            Mode.RU -> {
                if (prefs.numberRow) addRow(letters("1234567890"))
                addRow(letters("йцукенгшщзхъ"))
                addRow(letters("фывапролджэ"))
                addRow(listOf(shiftKey()) + letters("ячсмитьбюё") + listOf(backspaceKey()))
            }
            Mode.EN -> {
                if (prefs.numberRow) addRow(letters("1234567890"))
                addRow(letters("qwertyuiop"))
                addRow(letters("asdfghjkl"))
                addRow(listOf(shiftKey()) + letters("zxcvbnm") + listOf(backspaceKey()))
            }
            Mode.SYM -> {
                addRow(letters("1234567890"))
                addRow(letters("@#$%&-+()/"))
                addRow(letters("=*\"':;!?") + listOf(backspaceKey()))
                addRow(letters("_~^<>[]{}\\|"))
            }
        }

        val bottom = mutableListOf<View>()
        bottom += key(if (mode == Mode.SYM) "АБВ" else "?123", cSpecial, 1.5f) {
            mode = if (mode == Mode.SYM) Mode.RU else Mode.SYM
            shift = false
            render()
        }
        bottom += key(if (mode == Mode.EN) "EN" else "RU", cSpecial, 1.2f) {
            mode = if (mode == Mode.RU) Mode.EN else Mode.RU
            shift = false
            render()
        }
        bottom += key(",", cKey, 1f) { type(",") }
        bottom += key("пробел", cKey, 4f) { type(" ") }
        bottom += key(".", cKey, 1f) { type(".") }
        bottom += key("⏎", cAccent, 1.5f) { enter() }
        addRow(bottom)
    }

    private fun letters(chars: String): List<View> =
        chars.map { c ->
            val label = if (shift && mode != Mode.SYM) c.uppercaseChar().toString() else c.toString()
            key(label, cKey, 1f) {
                type(label)
                if (shift && mode != Mode.SYM) {
                    shift = false
                    render()
                }
            }
        }

    private fun shiftKey(): View =
        key(if (shift) "⬆" else "⇧", if (shift) cAccent else cSpecial, 1.4f) {
            shift = !shift
            render()
        }

    private fun backspaceKey(): View {
        val v = key("⌫", cSpecial, 1.4f, null)
        v.setOnTouchListener { view, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    view.alpha = 0.6f
                    haptic(view)
                    backspace()
                    handler.postDelayed(repeatRunnable, 400)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.alpha = 1f
                    handler.removeCallbacks(repeatRunnable)
                }
            }
            true
        }
        return v
    }

    private fun haptic(v: View) {
        if (prefs.vibrate) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    private fun key(label: String, color: Int, weight: Float, onDown: (() -> Unit)?): TextView {
        val tv = TextView(this).apply {
            text = label
            setTextColor(cText)
            textSize = if (label.length > 1) prefs.textSize * 0.7f else prefs.textSize.toFloat()
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(color)
                cornerRadius = dp(prefs.corner).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(prefs.keyHeight), weight).apply {
                val g = dp(prefs.gap)
                setMargins(g, g, g, g)
            }
        }
        if (onDown != null) {
            tv.setOnTouchListener { v, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.alpha = 0.6f
                        haptic(v)
                        onDown()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.alpha = 1f
                }
                true
            }
        }
        return tv
    }

    private fun addRow(keys: List<View>) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        keys.forEach { row.addView(it) }
        root.addView(row)
    }

    private fun type(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    private fun backspace() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) ic.commitText("", 1) else ic.deleteSurroundingText(1, 0)
    }

    private fun enter() {
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val action = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val noEnterAction = ((info?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (noEnterAction || action == EditorInfo.IME_ACTION_NONE || action == EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        } else {
            ic.performEditorAction(action)
        }
    }
}
