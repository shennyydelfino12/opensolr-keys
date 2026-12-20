package com.opensolr.keys

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Switch

class TypingSuggestionsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Bars.underBars(window)
        setContentView(R.layout.activity_typing)
        LiquidMotion.enter(this)
        LiquidMotion.press(this, R.id.learned_words)
        val prefs = Prefs(this)

        findViewById<View>(R.id.typing_back)
            .setOnClickListener { finish() }

        findViewById<View>(R.id.learned_words).setOnClickListener {
            startActivity(Intent(this, WordsActivity::class.java))
        }

        fun toggle(id: Int, initial: Boolean, change: (Boolean) -> Unit) {
            val view = findViewById<Switch>(id)
            view.isChecked = initial
            view.setOnCheckedChangeListener { _, checked -> change(checked) }
        }

        toggle(R.id.typing_balloon, prefs.balloonOn) {
            prefs.balloonOn = it
        }
        toggle(R.id.typing_haptic, prefs.haptic) {
            prefs.haptic = it
        }
        toggle(R.id.typing_sound, prefs.sound) {
            prefs.sound = it
        }
    }
}
