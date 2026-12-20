package com.opensolr.keys

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View

class HomeActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Bars.underBars(window)
        setContentView(R.layout.activity_home)
        LiquidMotion.bindHome(this)

        val cards = listOf<Int>(
                                            )

        for (card in cards) {
            findViewById<View>(card).setOnClickListener {
                startActivity(
                    Intent(this, SettingsActivity::class.java)
                )
            }
        }
        findViewById<View>(R.id.card_emojis).setOnClickListener {
    startActivity(
        Intent(this, EmojiSettingsActivity::class.java)
    )
        }
                findViewById<View>(R.id.card_appearance).setOnClickListener {
            startActivity(
                Intent(this, AppearanceActivity::class.java)
            )
        }
        findViewById<View>(R.id.card_keyboards).setOnClickListener {
            startActivity(
                Intent(this, KeyboardsLanguagesActivity::class.java)
            )
        }

        

        findViewById<View>(R.id.card_typing).setOnClickListener {
            startActivity(Intent(this, TypingSuggestionsActivity::class.java))
        }

        findViewById<View>(R.id.card_backup).setOnClickListener {
            startActivity(Intent(this, BackupRestoreActivity::class.java))
        }

        findViewById<View>(R.id.card_about).setOnClickListener {
            startActivity(Intent(this, AboutLuvetteActivity::class.java))
        }

    }
}
