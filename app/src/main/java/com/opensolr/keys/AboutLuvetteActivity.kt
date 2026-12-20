package com.opensolr.keys

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.TextView

class AboutLuvetteActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Bars.underBars(window)
        setContentView(R.layout.activity_about)
        LiquidMotion.enter(this)
        LiquidMotion.press(this, R.id.check_updates)

        findViewById<View>(R.id.about_back)
            .setOnClickListener { finish() }

        findViewById<TextView>(R.id.about_version).text =
            "Version " + BuildConfig.VERSION_NAME

        findViewById<View>(R.id.check_updates).setOnClickListener {
            Updates.open(this)
        }
    }
}
