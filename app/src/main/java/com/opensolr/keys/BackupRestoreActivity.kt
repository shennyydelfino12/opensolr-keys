package com.opensolr.keys

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView

class BackupRestoreActivity : Activity() {
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Bars.underBars(window)
        setContentView(R.layout.activity_backup)
        LiquidMotion.enter(this)
        LiquidMotion.press(this, R.id.export_settings, R.id.import_settings, R.id.reset_settings)
        prefs = Prefs(this)

        findViewById<View>(R.id.backup_back)
            .setOnClickListener { finish() }

        findViewById<View>(R.id.export_settings).setOnClickListener {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json")
                .putExtra(Intent.EXTRA_TITLE, "luvette-settings.json")
            Outside.pick(this, intent, REQ_EXPORT)
        }

        findViewById<View>(R.id.import_settings).setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES,
                    arrayOf("application/json", "text/plain",
                        "application/octet-stream"))
            Outside.pick(this, intent, REQ_IMPORT)
        }

        findViewById<View>(R.id.reset_settings).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Restore defaults?")
                .setMessage("This will reset your saved keyboard preferences.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Restore") { _, _ ->
                    prefs.restoreDefaults()
                    showStatus("Default preferences restored.")
                }
                .show()
        }
    }

    private fun showStatus(message: String) {
        findViewById<TextView>(R.id.backup_result).apply {
            text = message
            visibility = View.VISIBLE
        }
    }

    @Deprecated("Activity result API")
    override fun onActivityResult(
        requestCode: Int, resultCode: Int, data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (resultCode != RESULT_OK) return

        when (requestCode) {
            REQ_EXPORT -> {
                try {
                    contentResolver.openOutputStream(uri, "wt")!!.use {
                        it.write(prefs.export().toByteArray(Charsets.UTF_8))
                    }
                    showStatus("Settings exported.")
                } catch (e: Exception) {
                    showStatus("Could not export settings.")
                }
            }
            REQ_IMPORT -> {
                try {
                    val text = contentResolver.openInputStream(uri)!!.use {
                        val out = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (out.size() <= MAX_FILE) {
                            val n = it.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                        }
                        if (out.size() > MAX_FILE) null
                        else out.toString("UTF-8")
                    }
                    if (text == null) {
                        showStatus("File is too large.")
                    } else {
                        AlertDialog.Builder(this)
                            .setTitle("Import settings?")
                            .setMessage("Your current preferences may be replaced.")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Import") { _, _ ->
                                showStatus(
                                    if (prefs.import(text)) "Settings imported."
                                    else "Invalid settings file."
                                )
                            }
                            .show()
                    }
                } catch (e: Exception) {
                    showStatus("Could not read settings file.")
                }
            }
        }
    }

    private companion object {
        const val REQ_EXPORT = 1
        const val REQ_IMPORT = 2
        const val MAX_FILE = 8 * 1024 * 1024
    }
}
