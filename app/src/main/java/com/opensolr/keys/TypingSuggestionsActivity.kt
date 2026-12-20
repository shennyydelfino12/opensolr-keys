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
        setupLuvetteSliders()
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

    private fun setupLuvetteSliders() {
        val prefs = Prefs(this)

        fun slider(
            id: Int,
            labelId: Int,
            initial: Int,
            display: (Int) -> String,
            save: (Int) -> Unit
        ) {
            val bar = findViewById<android.widget.SeekBar>(id)
            val label = findViewById<android.widget.TextView>(labelId)

            bar.progress = initial.coerceIn(0, bar.max)
            label.text = display(bar.progress)

            bar.setOnSeekBarChangeListener(
                object : android.widget.SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(
                        seekBar: android.widget.SeekBar,
                        progress: Int,
                        fromUser: Boolean
                    ) {
                        if (!fromUser) return
                        save(progress)
                        label.text = display(progress)
                    }

                    override fun onStartTrackingTouch(
                        seekBar: android.widget.SeekBar
                    ) {}

                    override fun onStopTrackingTouch(
                        seekBar: android.widget.SeekBar
                    ) {}
                }
            )
        }

        slider(R.id.typing_size_slider, R.id.typing_size_value,
            prefs.sizePercent - 80, { "${it + 80}%" }) {
            prefs.sizePercent = it + 80
        }

        slider(R.id.typing_offset_slider, R.id.typing_offset_value,
            prefs.bottomOffsetDp, { "$it dp" }) {
            prefs.bottomOffsetDp = it
        }

        slider(R.id.typing_longpress_slider, R.id.typing_longpress_value,
            prefs.longPressMs / 50 - 1, { "${(it + 1) * 50} ms" }) {
            prefs.longPressMs = (it + 1) * 50
        }

        slider(R.id.typing_preview_slider, R.id.typing_preview_value,
            prefs.previewMs / 10 - 1, { "${(it + 1) * 10} ms" }) {
            prefs.previewMs = (it + 1) * 10
        }

        slider(R.id.typing_balloon_slider, R.id.typing_balloon_value,
            prefs.balloonPercent - 80, { "${it + 80}%" }) {
            prefs.balloonPercent = it + 80
        }

        slider(R.id.typing_haptic_strength_slider,
            R.id.typing_haptic_strength_value,
            prefs.hapticLevel, { "Level ${it + 1} / 4" }) {
            prefs.hapticLevel = it
        }

        slider(R.id.typing_volume_slider, R.id.typing_volume_value,
            prefs.volume - 1, { "${it + 1}%" }) {
            prefs.volume = it + 1
        }
    }

}
