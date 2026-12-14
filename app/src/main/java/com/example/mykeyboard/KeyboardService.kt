package com.example.mykeyboard

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.HapticFeedbackConstants
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.TextView

class KeyboardService : InputMethodService() {

    private enum class Mode { RU, EN, SYM }

    private var mode = Mode.RU
    private var shift = false
    private lateinit var root: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private val repeatRunnable = object : Runnable {
        override fun run() {
            backspace()
            handler.postDelayed(this, 50)
        }
    }

    private val colorBg = Color.parseColor("#1C1C1E")
    private val colorKey = Color.parseColor("#3A3A3C")
    private val colorSpecial = Color.parseColor("#2C2C2E")
    private val colorAccent = Color.parseColor("#0A84FF")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreateInputView(): View {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colorBg)
            setPadding(dp(3), dp(6), dp(3), dp(6))
        }
        render()
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        shift = false
        if (::root.isInitialized) render()
    }

    private fun render() {
        root.removeAllViews()

        when (mode) {
            Mode.RU -> {
                addRow(numberRow())
                addRow(letters("йцукенгшщзхъ"))
                addRow(letters("фывапролджэ"))
                addRow(listOf(shiftKey()) + letters("ячсмитьбюё") + listOf(backspaceKey()))
            }
            Mode.EN -> {
                addRow(numberRow())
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

        val bottom = mutableListOf<Pair<View, Float>>()
        bottom += key(if (mode == Mode.SYM) "АБВ" else "?123", colorSpecial, 1.5f) {
            mode = if (mode == Mode.SYM) Mode.RU else Mode.SYM
            shift = false
            render()
        } to 1.5f
        bottom += key(if (mode == Mode.EN) "EN" else "RU", colorSpecial, 1.2f) {
            mode = if (mode == Mode.RU) Mode.EN else Mode.RU
            shift = false
            render()
        } to 1.2f
        bottom += key(",", colorKey, 1f) { type(",") } to 1f
        bottom += key("пробел", colorKey, 4f) { type(" ") } to 4f
        bottom += key(".", colorKey, 1f) { type(".") } to 1f
        bottom += key("⏎", colorAccent, 1.5f) { enter() } to 1.5f
        addWeightedRow(bottom)
    }

    private fun numberRow() = letters("1234567890")

    private fun letters(chars: String): List<View> =
        chars.map { c ->
            val label = if (shift && mode != Mode.SYM) c.uppercaseChar().toString() else c.toString()
            key(label, colorKey, 1f) {
                type(label)
                if (shift && mode != Mode.SYM) {
                    shift = false
                    render()
                }
            }
        }

    private fun shiftKey(): View =
        key(if (shift) "⬆" else "⇧", if (shift) colorAccent else colorSpecial, 1.4f) {
            shift = !shift
            render()
        }

    private fun backspaceKey(): View {
        val v = key("⌫", colorSpecial, 1.4f, null)
        v.setOnTouchListener { view, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    view.alpha = 0.6f
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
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

    private fun key(label: String, color: Int, weight: Float, onDown: (() -> Unit)?): TextView {
        val tv = TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = if (label.length > 1) 14f else 20f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(color)
                cornerRadius = dp(8).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(48), weight).apply {
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }
        }
        if (onDown != null) {
            tv.setOnTouchListener { v, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.alpha = 0.6f
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onDown()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.alpha = 1f
                }
                true
            }
        }
        return tv
    }

    private fun key(label: String, color: Int, weight: Float, onDown: () -> Unit): TextView =
        key(label, color, weight, onDown as (() -> Unit)?)

    private fun addRow(keys: List<View>) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        keys.forEach { row.addView(it) }
        root.addView(row)
    }

    private fun addWeightedRow(items: List<Pair<View, Float>>) = addRow(items.map { it.first })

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
