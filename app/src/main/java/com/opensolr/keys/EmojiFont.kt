package com.opensolr.keys

import android.content.Context
import android.graphics.Typeface
import java.io.File

object EmojiFont {

    private const val FONT_FILE = "custom_emoji_font"
fun save(context: Context, uri: android.net.Uri): Boolean {
    val file = File(context.filesDir, FONT_FILE)
    val temp = File(context.cacheDir, "emoji_font_temp")

    return try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            temp.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return false

        // Check that Android can read the font
        Typeface.createFromFile(temp)

        // Save only after checking the font
        temp.copyTo(file, overwrite = true)
        true
    } catch (_: Exception) {
        false
    } finally {
        temp.delete()
    }
}
fun reset(context: Context): Boolean {
    val file = File(context.filesDir, FONT_FILE)
    return !file.exists() || file.delete()
}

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
