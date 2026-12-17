package com.alielzoghby.textfixer.nativebridge

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import expo.modules.kotlin.exception.Exceptions
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

/** What the app screen (JavaScript) can do: settings, the accessibility switch, a test call. */
class TextFixerNativeModule : Module() {
  private val context: Context
    get() = appContext.reactContext ?: throw Exceptions.AppContextLost()

  override fun definition() = ModuleDefinition {
    Name("TextFixerNative")

    Function("getSettings") {
      Prefs.read(context)
    }

    Function("saveSettings") { values: Map<String, Any> ->
      Prefs.write(context, values)
      Prefs.read(context)
    }

    /** Is the floating button's accessibility service turned on in Android settings? */
    Function("isBubbleServiceOn") {
      val wanted = ComponentName(context, BubbleService::class.java).flattenToString()
      val on = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
      on.split(':').any { it.equals(wanted, ignoreCase = true) }
    }

    Function("openAccessibilitySettings") {
      context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    AsyncFunction("checkServer") {
      Api.check(context)
    }

    AsyncFunction("fixText") { text: String, action: String ->
      if (action == "translate") Api.translate(context, text) else Api.fix(context, text, action)
    }
  }
}
