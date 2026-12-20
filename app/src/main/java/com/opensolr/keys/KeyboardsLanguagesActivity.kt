package com.opensolr.keys

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.CheckBox

class KeyboardsLanguagesActivity : Activity() {
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Bars.underBars(window)
        setContentView(R.layout.activity_keyboards_languages)
        LiquidMotion.enter(this)
        LiquidMotion.press(this, R.id.enable_keyboard, R.id.choose_keyboard)
        prefs = Prefs(this)

        findViewById<View>(R.id.keyboards_languages_back)
            .setOnClickListener { finish() }

        findViewById<View>(R.id.enable_keyboard).setOnClickListener {
            Outside.start(this, Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        findViewById<View>(R.id.choose_keyboard).setOnClickListener {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .showInputMethodPicker()
        }

        val en = findViewById<CheckBox>(R.id.language_en)
        val ro = findViewById<CheckBox>(R.id.language_ro)
        en.isChecked = "en" in prefs.langs
        ro.isChecked = "ro" in prefs.langs

        val save = {
            val langs = LinkedHashSet<String>()
            if (en.isChecked) langs.add("en")
            if (ro.isChecked) langs.add("ro")
            prefs.langs = langs
        }
        en.setOnCheckedChangeListener { _, _ -> save() }
        ro.setOnCheckedChangeListener { _, _ -> save() }
    }
}
