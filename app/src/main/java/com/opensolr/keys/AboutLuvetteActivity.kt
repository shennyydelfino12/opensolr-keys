package com.opensolr.keys

import android.app.Activity
import android.os.Bundle
import android.view.View

class AboutLuvetteActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Bars.underBars(window)
        setContentView(R.layout.activity_about)

        findViewById<View>(R.id.about_back).setOnClickListener {
            finish()
        }

    }
}
