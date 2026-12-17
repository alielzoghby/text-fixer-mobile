package com.alielzoghby.textfixer.nativebridge

import android.content.Context
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/** Calls to the ai-text server (same API as the Windows app). Blocking: call off the main thread. */
object Api {
  // The server retries Gemini and switches models for up to ~55 s, so wait a bit longer.
  private const val TIMEOUT_MS = 75_000

  class ApiException(message: String) : Exception(message)

  /** action: "fix" or a quick action (shorten, formal, friendlier, arabic). */
  fun fix(context: Context, text: String, action: String = "fix"): String {
    val body = JSONObject().put("text", text).put("tone", Prefs.tone(context))
    if (action != "fix") body.put("action", action)
    return post(context, "fix-text", body).optString("result").trim().ifEmpty {
      throw ApiException("The server sent an empty answer.")
    }
  }

  fun translate(context: Context, text: String): String {
    val body = JSONObject().put("text", text).put("targetLanguage", Prefs.translateTo(context))
    return post(context, "translate-text", body).optString("translation").trim().ifEmpty {
      throw ApiException("The server sent an empty answer.")
    }
  }

  /** GET /models: checks the address and the key. Returns the default text model. */
  fun check(context: Context): String {
    val json = request(context, "models", null)
    return json.optString("text").ifEmpty { "ok" }
  }

  private fun post(context: Context, path: String, body: JSONObject): JSONObject = request(context, path, body)

  private fun request(context: Context, path: String, body: JSONObject?): JSONObject {
    val url = URL("${Prefs.baseUrl(context)}/$path")
    val conn = url.openConnection() as HttpURLConnection
    try {
      conn.connectTimeout = 15_000
      conn.readTimeout = TIMEOUT_MS
      conn.setRequestProperty("Accept", "application/json")
      val key = Prefs.apiKey(context)
      if (key.isNotEmpty()) conn.setRequestProperty("X-API-Key", key)
      if (body != null) {
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
      }
      val code = conn.responseCode
      val stream = if (code in 200..299) conn.inputStream else conn.errorStream
      val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
      val json = try { JSONObject(text) } catch (e: Exception) { JSONObject() }
      if (code !in 200..299) {
        val message = when (code) {
          401 -> "The server refused the API key: check it in the Text Fixer app."
          else -> json.optString("message").ifEmpty { "Request failed" }
        }
        throw ApiException("$message ($code)")
      }
      return json
    } catch (e: SocketTimeoutException) {
      throw ApiException("The server took too long to answer. Please try again.")
    } catch (e: IOException) {
      throw ApiException("Can't reach the server (${e.message ?: "no connection"})")
    } finally {
      conn.disconnect()
    }
  }
}
