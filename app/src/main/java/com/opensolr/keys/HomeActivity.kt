package com.opensolr.keys

import android.app.Activity
import android.content.Intent
import android.os.Bundle

class HomeActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Bars.underBars(window)
        setContentView(R.layout.activity_home)
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }
}
