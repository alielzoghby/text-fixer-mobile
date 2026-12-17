package com.alielzoghby.textfixer.nativebridge

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast

/**
 * "✨ Fix" / "✨ Translate" in the text selection menu of any app (ACTION_PROCESS_TEXT).
 * In a text box the selection is replaced; in read-only text the result is shown with Copy.
 */
class ProcessTextActivity : Activity() {
  private val main = Handler(Looper.getMainLooper())

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val text = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
    val readOnly = intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)
    val translate = intent.component?.className?.endsWith("TranslateTextAlias") == true
    if (text.isNullOrBlank()) {
      finish()
      return
    }
    Toast.makeText(this, if (translate) "Translating…" else "Fixing…", Toast.LENGTH_SHORT).show()
    Thread {
      try {
        val core = text.trim()
        val out = if (translate) Api.translate(this, core) else Api.fix(this, core)
        // Keep the spaces / line breaks around the selection, so the words stay apart.
        val lead = text.substring(0, text.length - text.trimStart().length)
        val trail = text.substring(text.trimEnd().length)
        main.post { done(lead + out + trail, readOnly) }
      } catch (e: Exception) {
        main.post {
          Toast.makeText(this, "Text Fixer: ${e.message}", Toast.LENGTH_LONG).show()
          setResult(RESULT_CANCELED)
          finish()
        }
      }
    }.start()
  }

  private fun done(result: String, readOnly: Boolean) {
    if (isFinishing) return
    if (!readOnly) {
      setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, result))
      finish()
      return
    }
    AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
      .setMessage(result.trim())
      .setPositiveButton("Copy") { _, _ ->
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Text Fixer", result.trim()))
        finish()
      }
      .setNegativeButton("Close") { _, _ -> finish() }
      .setOnCancelListener { finish() }
      .show()
  }
}
