package com.alielzoghby.textfixer.nativebridge

import android.content.Context
import android.content.SharedPreferences

/**
 * Settings shared by the app screen, the selection menu and the floating button.
 * Kept in the app's private storage (other apps can't read it).
 */
object Prefs {
  private const val FILE = "text_fixer"
  const val DEFAULT_BASE_URL = "https://ai-text-iota.vercel.app/api"

  private fun prefs(context: Context): SharedPreferences =
    context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

  fun baseUrl(context: Context): String =
    (prefs(context).getString("baseUrl", null) ?: DEFAULT_BASE_URL).trimEnd('/')

  fun apiKey(context: Context): String = prefs(context).getString("apiKey", null) ?: ""
  fun tone(context: Context): String = prefs(context).getString("tone", null) ?: "professional"
  fun translateTo(context: Context): String = prefs(context).getString("translateTo", null) ?: "Arabic"
  fun bubbleEnabled(context: Context): Boolean = prefs(context).getBoolean("bubbleEnabled", false)

  fun read(context: Context): Map<String, Any> = mapOf(
    "baseUrl" to baseUrl(context),
    "hasApiKey" to apiKey(context).isNotEmpty(),
    "tone" to tone(context),
    "translateTo" to translateTo(context),
    "bubbleEnabled" to bubbleEnabled(context)
  )

  /** Only the keys present in `values` change; an empty apiKey keeps the saved one. */
  fun write(context: Context, values: Map<String, Any?>) {
    val editor = prefs(context).edit()
    (values["baseUrl"] as? String)?.trim()?.takeIf { it.isNotEmpty() }?.let { editor.putString("baseUrl", it) }
    (values["apiKey"] as? String)?.trim()?.takeIf { it.isNotEmpty() }?.let { editor.putString("apiKey", it) }
    (values["tone"] as? String)?.let { editor.putString("tone", it) }
    (values["translateTo"] as? String)?.trim()?.takeIf { it.isNotEmpty() }?.let { editor.putString("translateTo", it) }
    (values["bubbleEnabled"] as? Boolean)?.let { editor.putBoolean("bubbleEnabled", it) }
    editor.apply()
  }
}
