package com.alielzoghby.textfixer.nativebridge

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * The floating ✨ button (turned on in the app + Settings > Accessibility).
 * Tap: fix the selection, or the whole text box when nothing is selected.
 * Long press: Shorten / Friendlier / More formal / Translate / Restore original.
 * Text is only read and sent when you tap; it is replaced in the box through ACTION_SET_TEXT.
 */
class BubbleService : AccessibilityService() {
  private val main = Handler(Looper.getMainLooper())
  private var windowManager: WindowManager? = null
  private var bubble: TextView? = null
  private var panel: View? = null
  private var busy = false
  private var lastPos: Pair<Int, Int>? = null
  private var restore: Restore? = null

  /** The text before the last change, for "Restore original". */
  private data class Restore(val packageName: String, val original: String)

  private val refresh = Runnable { update() }

  override fun onServiceConnected() {
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event?.packageName?.toString() == packageName) return
    main.removeCallbacks(refresh)
    main.postDelayed(refresh, 120)
  }

  override fun onInterrupt() {}

  override fun onDestroy() {
    hideAll()
    super.onDestroy()
  }

  // ---------------------------------------------------------------- placement
  private fun focusedEditable(): AccessibilityNodeInfo? {
    val node = try {
      findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
    } catch (e: Exception) {
      null
    } ?: return null
    if (!node.isEditable || node.isPassword || node.packageName?.toString() == packageName) return null
    return node
  }

  private fun update() {
    if (!Prefs.bubbleEnabled(this)) {
      hideAll()
      return
    }
    if (busy || panel != null) return
    val node = focusedEditable()
    if (node == null) {
      hideBubble()
      return
    }
    val r = Rect()
    node.getBoundsInScreen(r)
    if (r.width() <= 0 || r.height() <= 0) {
      hideBubble()
      return
    }
    val size = dp(40)
    val screenW = resources.displayMetrics.widthPixels
    val x = (r.right - size - dp(6)).coerceIn(0, screenW - size)
    // Just above the box (the keyboard is usually right under it); below it when there's no room.
    val y = if (r.top - size - dp(4) > dp(24)) r.top - size - dp(4) else r.bottom + dp(4)
    showBubble(x, y)
  }

  private fun overlayParams(x: Int, y: Int, width: Int, height: Int) = WindowManager.LayoutParams(
    width, height,
    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
      WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
      WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
      WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
    PixelFormat.TRANSLUCENT
  ).apply {
    gravity = Gravity.TOP or Gravity.START
    this.x = x
    this.y = y
  }

  private fun showBubble(x: Int, y: Int) {
    val wm = windowManager ?: return
    val size = dp(40)
    val current = bubble
    if (current == null) {
      val view = TextView(this)
      view.text = "✨"
      view.gravity = Gravity.CENTER
      view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
      view.setTextColor(Color.WHITE)
      val circle = GradientDrawable()
      circle.shape = GradientDrawable.OVAL
      circle.setColor(Color.parseColor("#5B5FC7"))
      view.background = circle
      view.elevation = dp(4).toFloat()
      view.setOnClickListener { runAction("fix") }
      view.setOnLongClickListener {
        showPanel()
        true
      }
      wm.addView(view, overlayParams(x, y, size, size))
      bubble = view
      lastPos = Pair(x, y)
    } else if (lastPos != Pair(x, y)) {
      wm.updateViewLayout(current, overlayParams(x, y, size, size))
      lastPos = Pair(x, y)
    }
  }

  private fun setBubble(symbol: String, color: String = "#5B5FC7") {
    bubble?.apply {
      text = symbol
      (background as? GradientDrawable)?.setColor(Color.parseColor(color))
    }
  }

  private fun resetLater() = main.postDelayed({ if (!busy) setBubble("✨") }, 1500)

  private fun hideBubble() {
    bubble?.let { runCatching { windowManager?.removeView(it) } }
    bubble = null
    lastPos = null
  }

  private fun hidePanel() {
    panel?.let { runCatching { windowManager?.removeView(it) } }
    panel = null
  }

  private fun hideAll() {
    hidePanel()
    hideBubble()
  }

  // ---------------------------------------------------------------- long-press menu
  private fun showPanel() {
    val wm = windowManager ?: return
    hidePanel()
    val items: List<Pair<String, () -> Unit>> = listOf(
      Pair("Shorten", { runAction("shorten") }),
      Pair("Friendlier", { runAction("friendlier") }),
      Pair("More formal", { runAction("formal") }),
      Pair("Translate", { runAction("translate") }),
      Pair("Restore original", { restoreOriginal() }),
      Pair("Close", {})
    )
    val box = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      background = GradientDrawable().apply {
        cornerRadius = dp(10).toFloat()
        setColor(Color.parseColor("#2B2B3A"))
      }
      elevation = dp(6).toFloat()
      setPadding(dp(4), dp(4), dp(4), dp(4))
      setOnTouchListener { _, event ->
        if (event.action == MotionEvent.ACTION_OUTSIDE) hidePanel()
        false
      }
    }
    for ((label, action) in items) {
      val enabled = label != "Restore original" || restore != null
      box.addView(TextView(this).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setTextColor(if (enabled) Color.WHITE else Color.GRAY)
        setPadding(dp(16), dp(10), dp(24), dp(10))
        isEnabled = enabled
        setOnClickListener {
          hidePanel()
          action()
        }
      })
    }
    val (bx, by) = lastPos ?: (dp(16) to dp(200))
    val width = dp(190)
    val screenW = resources.displayMetrics.widthPixels
    val x = (bx + dp(40) - width).coerceIn(0, screenW - width)
    val y = (by - dp(6 * 44 + 12)).coerceAtLeast(dp(24))
    panel = box
    wm.addView(box, overlayParams(x, y, width, WindowManager.LayoutParams.WRAP_CONTENT))
  }

  // ---------------------------------------------------------------- the fix
  private fun runAction(action: String) {
    if (busy) return
    val node = focusedEditable()
    if (node == null) {
      toast("Tap in a text box first")
      return
    }
    val full = node.text?.toString() ?: ""
    val hint = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && node.isShowingHintText
    if (full.isBlank() || hint) {
      toast("Nothing to fix")
      return
    }
    var s = node.textSelectionStart
    var e = node.textSelectionEnd
    if (s > e) {
      val t = s
      s = e
      e = t
    }
    // A selection -> just that part. Otherwise the whole box.
    val part = s >= 0 && e > s && e <= full.length && full.substring(s, e).isNotBlank()
    val start = if (part) s else 0
    val end = if (part) e else full.length
    val chunk = full.substring(start, end)
    busy = true
    setBubble("…", "#8A8886")
    Thread {
      try {
        val core = chunk.trim()
        val out = if (action == "translate") Api.translate(this, core) else Api.fix(this, core, action)
        val lead = chunk.substring(0, chunk.length - chunk.trimStart().length)
        val trail = chunk.substring(chunk.trimEnd().length)
        val replaced = full.substring(0, start) + lead + out + trail + full.substring(end)
        main.post { apply(node, full, replaced, start + lead.length + out.length) }
      } catch (ex: Exception) {
        main.post {
          busy = false
          setBubble("✗", "#C4314B")
          toast("Text Fixer: ${ex.message}")
          resetLater()
        }
      }
    }.start()
  }

  private fun apply(node: AccessibilityNodeInfo, original: String, replaced: String, cursor: Int) {
    busy = false
    node.refresh()
    val now = node.text?.toString() ?: ""
    if (now != original) {
      // You kept typing (or moved to another box): don't overwrite, leave the result on the clipboard.
      copy(replaced)
      setBubble("📋", "#C19C00")
      toast("The text changed meanwhile - the fixed text is on the clipboard")
      resetLater()
      return
    }
    if (setText(node, replaced, cursor)) {
      restore = Restore(node.packageName?.toString() ?: "", original)
      setBubble("✓", "#237B4B")
    } else {
      copy(replaced)
      setBubble("📋", "#C19C00")
      toast("This app doesn't let me change the text - the fixed text is on the clipboard")
    }
    resetLater()
  }

  private fun setText(node: AccessibilityNodeInfo, text: String, cursor: Int): Boolean {
    val args = Bundle().apply {
      putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
    }
    if (!node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return false
    val at = cursor.coerceIn(0, text.length)
    node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, Bundle().apply {
      putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, at)
      putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, at)
    })
    return true
  }

  private fun restoreOriginal() {
    val saved = restore ?: return
    val node = focusedEditable()
    if (node == null || node.packageName?.toString() != saved.packageName || !setText(node, saved.original, saved.original.length)) {
      copy(saved.original)
      toast("Couldn't put it back - the original text is on the clipboard")
      return
    }
    restore = null
    setBubble("↶", "#237B4B")
    resetLater()
  }

  // ---------------------------------------------------------------- helpers
  private fun copy(text: String) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Text Fixer", text))
  }

  private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

  private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
