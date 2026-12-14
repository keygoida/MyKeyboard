package com.example.mykeyboard

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private val colorFields = LinkedHashMap<String, EditText>()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private class Preset(val name: String, val colors: List<String>)

    private val presets = listOf(
        Preset("Тёмная", listOf("#1C1C1E", "#3A3A3C", "#2C2C2E", "#0A84FF", "#FFFFFF")),
        Preset("AMOLED", listOf("#000000", "#1F1F1F", "#111111", "#0A84FF", "#FFFFFF")),
        Preset("Светлая", listOf("#D1D3D9", "#FFFFFF", "#AEB3BE", "#0A84FF", "#000000")),
        Preset("Фиолетовая", listOf("#1A1033", "#3B2A6B", "#2A1B52", "#A855F7", "#FFFFFF")),
        Preset("Зелёная", listOf("#0F1F17", "#24412F", "#182B20", "#22C55E", "#FFFFFF"))
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), 0)
        }

        // поле для проверки клавиатуры, всегда сверху
        page.addView(EditText(this).apply { hint = "Тест ввода: нажми сюда" })

        val scroll = ScrollView(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(24))
        }
        scroll.addView(box)
        page.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        header(box, "Установка")
        box.addView(Button(this).apply {
            text = "1. Включить клавиатуру"
            setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        })
        box.addView(Button(this).apply {
            text = "2. Выбрать клавиатуру"
            setOnClickListener {
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            }
        })

        header(box, "Размеры")
        slider(box, "Высота клавиш", "keyHeight", 30, 90, 48, " dp")
        slider(box, "Расстояние между клавишами", "gap", 0, 10, 3, " dp")
        slider(box, "Ширина клавиатуры", "widthPct", 40, 100, 100, " %")
        slider(box, "Размер текста", "textSize", 12, 32, 20, " sp")
        slider(box, "Скругление клавиш", "corner", 0, 28, 8, " dp")
        slider(box, "Отступ снизу", "bottomPad", 0, 60, 6, " dp")

        header(box, "Положение (если ширина меньше 100%)")
        val group = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        listOf("Слева", "Центр", "Справа").forEachIndexed { idx, name ->
            group.addView(RadioButton(this).apply {
                text = name
                id = 100 + idx
            })
        }
        group.check(100 + prefs.align)
        group.setOnCheckedChangeListener { _, checked ->
            prefs.sp.edit().putInt("align", checked - 100).apply()
        }
        box.addView(group)

        header(box, "Поведение")
        box.addView(Switch(this).apply {
            text = "Вибрация при нажатии"
            isChecked = prefs.vibrate
            setOnCheckedChangeListener { _, v -> prefs.sp.edit().putBoolean("vibrate", v).apply() }
        })
        box.addView(Switch(this).apply {
            text = "Ряд цифр сверху"
            isChecked = prefs.numberRow
            setOnCheckedChangeListener { _, v -> prefs.sp.edit().putBoolean("numberRow", v).apply() }
        })

        header(box, "Цвета")
        val presetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        presets.forEach { p ->
            presetRow.addView(Button(this).apply {
                text = p.name
                textSize = 11f
                setOnClickListener { applyPreset(p) }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        val hs = android.widget.HorizontalScrollView(this)
        hs.addView(presetRow)
        box.addView(hs)

        val names = mapOf(
            "c_bg" to "Фон клавиатуры",
            "c_key" to "Обычные клавиши",
            "c_special" to "Служебные клавиши",
            "c_accent" to "Акцент (Enter, Shift)",
            "c_text" to "Цвет текста"
        )
        names.forEach { (k, title) ->
            box.addView(TextView(this).apply { text = title })
            val et = EditText(this).apply {
                setText(prefs.colorStr(k))
                setSingleLine()
            }
            colorFields[k] = et
            box.addView(et)
        }
        box.addView(Button(this).apply {
            text = "Применить цвета"
            setOnClickListener { applyColors() }
        })

        header(box, "Сброс")
        box.addView(Button(this).apply {
            text = "Вернуть всё по умолчанию"
            setOnClickListener {
                prefs.sp.edit().clear().apply()
                recreate()
            }
        })

        setContentView(page)
    }

    private fun header(parent: LinearLayout, text: String) {
        parent.addView(TextView(this).apply {
            this.text = text
            textSize = 18f
            setPadding(0, dp(20), 0, dp(6))
        })
    }

    private fun slider(parent: LinearLayout, title: String, key: String, lo: Int, hi: Int, def: Int, unit: String) {
        val value = prefs.sp.getInt(key, def)
        val label = TextView(this).apply { text = "$title: $value$unit" }
        val bar = SeekBar(this)
        bar.max = hi - lo
        bar.progress = value - lo
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                val v = p + lo
                label.text = "$title: $v$unit"
                if (fromUser) prefs.sp.edit().putInt(key, v).apply()
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        parent.addView(label)
        parent.addView(bar)
    }

    private fun applyPreset(p: Preset) {
        val keys = Prefs.COLOR_DEFAULTS.keys.toList()
        val ed = prefs.sp.edit()
        keys.forEachIndexed { i, k ->
            ed.putString(k, p.colors[i])
            colorFields[k]?.setText(p.colors[i])
        }
        ed.apply()
    }

    private fun applyColors() {
        val result = LinkedHashMap<String, String>()
        for ((k, et) in colorFields) {
            var s = et.text.toString().trim()
            if (!s.startsWith("#")) s = "#$s"
            try {
                Color.parseColor(s)
            } catch (e: Exception) {
                Toast.makeText(this, "Неверный код цвета: $s", Toast.LENGTH_LONG).show()
                return
            }
            result[k] = s
        }
        val ed = prefs.sp.edit()
        result.forEach { (k, v) -> ed.putString(k, v) }
        ed.apply()
        Toast.makeText(this, "Готово", Toast.LENGTH_SHORT).show()
    }
}
