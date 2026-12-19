package com.opensolr.keys

import android.content.Context
import android.graphics.Typeface
import java.io.File

object EmojiFont {

    private const val FONT_FILE = "custom_emoji_font"

    fun load(context: Context): Typeface {
        val file = File(context.filesDir, FONT_FILE)

        if (file.exists()) {
            try {
                return Typeface.createFromFile(file)
            } catch (_: Exception) {
                // Use default if the imported font cannot load
            }
        }

        return context.resources.getFont(R.font.twemoji)
    }
}
