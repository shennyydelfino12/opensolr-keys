package com.opensolr.keys

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View

class KeyboardsLanguagesActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Bars.underBars(window)
        setContentView(R.layout.activity_keyboards_languages)

        findViewById<View>(R.id.keyboards_back).setOnClickListener {
            finish()
        }

        findViewById<View>(R.id.keyboards_open_settings).setOnClickListener {
            startActivity(
                Intent(this, SettingsActivity::class.java)
            )
        }
    }
}
