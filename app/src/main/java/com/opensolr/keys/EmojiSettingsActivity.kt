package com.opensolr.keys

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import android.view.View

class EmojiSettingsActivity : Activity() {

    private val emojiRequest = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Bars.underBars(window)
        setContentView(R.layout.activity_emoji_settings)
        LiquidMotion.enter(this)

        findViewById<View>(R.id.emoji_back).setOnClickListener {
            finish()
        }

        findViewById<View>(R.id.emoji_import).setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*")

            startActivityForResult(intent, emojiRequest)
        }

        findViewById<View>(R.id.emoji_reset).setOnClickListener {
            val success = EmojiFont.reset(this)

            Toast.makeText(
                this,
                if (success)
                    "Default emojis restored! Reopen the keyboard."
                else
                    "Could not reset emoji font.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    @Deprecated("Uses the existing Activity result API")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode != emojiRequest ||
            resultCode != RESULT_OK) return

        val uri = data?.data ?: return
        val success = EmojiFont.save(this, uri)

        Toast.makeText(
            this,
            if (success)
                "Emoji font imported! Reopen the keyboard."
            else
                "Could not import this font.",
            Toast.LENGTH_LONG
        ).show()
    }
}
