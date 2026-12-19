package de.appbot.automation

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AppBotAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var recording = false
    private val recordedActions = mutableListOf<MacroAction>()
    private var lastRecordedAt = 0L

    val isRecording: Boolean
        get() = recording

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val actualEvent = event ?: return
        if (!recording) return

        // Re-opening AppBot ends the capture path; the launcher/recents click
        // used to return to AppBot is navigation for saving, not part of the macro.
        if (actualEvent.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            actualEvent.packageName?.toString() == packageName) {
            if (recordedActions.isNotEmpty()) recordedActions.removeAt(recordedActions.lastIndex)
            return
        }

        if (actualEvent.eventType != AccessibilityEvent.TYPE_VIEW_CLICKED) return
        if (actualEvent.packageName?.toString() == packageName) return

        val source = actualEvent.source ?: return
        val bounds = android.graphics.Rect()
        source.getBoundsInScreen(bounds)

        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        if (metrics.widthPixels <= 0 || metrics.heightPixels <= 0) return

        val label = source.text?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: source.contentDescription?.toString().orEmpty()
        val eventLabel = actualEvent.text.joinToString(" ").trim()
        val value = label.ifBlank { eventLabel }
        val viewId = source.viewIdResourceName.orEmpty()
        val centerX = bounds.exactCenterX().coerceAtLeast(0f)
        val centerY = bounds.exactCenterY().coerceAtLeast(0f)
        val now = SystemClock.uptimeMillis()
        val gap = if (recordedActions.isEmpty()) {
            900L
        } else {
            (now - lastRecordedAt).coerceIn(150L, 10_000L)
        }
        lastRecordedAt = now

        recordedActions += MacroAction(
            type = ActionType.RECORDED_CLICK,
            value = value.ifBlank { source.className?.toString().orEmpty() },
            x = (centerX / metrics.widthPixels).coerceIn(0f, 1f),
            y = (centerY / metrics.heightPixels).coerceIn(0f, 1f),
            durationMs = gap,
            packageName = actualEvent.packageName?.toString().orEmpty(),
            viewId = viewId
        )
    }

    override fun onInterrupt() {
        stopMacro()
    }

    override fun onServiceConnected() {
        instance = this
        super.onServiceConnected()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        stopMacro()
        recording = false
        recordedActions.clear()
        super.onDestroy()
    }

    /**
     * Starts a fresh recording and sends the user to the Android home screen.
     * Only accessibility click events from other apps are recorded.
     */
    fun startRecording(): Boolean {
        if (running || recording) return false
        recordedActions.clear()
        lastRecordedAt = SystemClock.uptimeMillis()
        recording = true
        performGlobalAction(GLOBAL_ACTION_HOME)
        return true
    }

    fun stopRecording(): List<MacroAction> {
        recording = false
        val result = recordedActions.toList()
        recordedActions.clear()
        lastRecordedAt = 0L
        return result
    }

    fun runMacro(macro: Macro) {
        if (running || recording || !macro.enabled || macro.actions.isEmpty()) return
        running = true
        performGlobalAction(GLOBAL_ACTION_HOME)
        handler.postDelayed({ runStep(macro.actions, 0) }, 1_000L)
    }

    fun stopMacro() {
        running = false
        handler.removeCallbacksAndMessages(null)
    }

    private fun runStep(actions: List<MacroAction>, index: Int) {
        if (!running) return
        if (index >= actions.size) {
            running = false
            return
        }
        val action = actions[index]
        val next = { delay: Long ->
            handler.postDelayed({ runStep(actions, index + 1) }, delay.coerceAtLeast(0))
        }
        when (action.type) {
            ActionType.LAUNCH_APP -> {
                val launch = packageManager.getLaunchIntentForPackage(action.value)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launch)
                }
                next(700)
            }
            ActionType.CLICK_TEXT -> {
                clickText(rootInActiveWindow, action.value)
                next(500)
            }
            ActionType.TYPE_TEXT -> {
                val node = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                node?.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,
                    android.os.Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, action.value)
                    })
                next(300)
            }
            ActionType.TAP -> {
                tap(action.x, action.y)
                next(300)
            }
            ActionType.SWIPE -> {
                swipe(action.x, action.y, action.x2, action.y2, action.durationMs)
                next(action.durationMs + 200)
            }
            ActionType.WAIT -> next(action.durationMs)
            ActionType.BACK -> {
                performGlobalAction(GLOBAL_ACTION_BACK)
                next(400)
            }
            ActionType.RECORDED_CLICK -> {
                val delay = action.durationMs.coerceIn(150L, 10_000L)
                handler.postDelayed({
                    if (!running) return@postDelayed
                    clickRecorded(action)
                    runStep(actions, index + 1)
                }, delay)
            }
        }
    }

    private fun clickText(root: AccessibilityNodeInfo?, text: String): Boolean {
        if (root == null) return false
        val matches = root.findAccessibilityNodeInfosByText(text)
        val node = matches.firstOrNull { it.isClickable }
            ?: matches.firstOrNull { it.parent?.isClickable == true }?.parent
        val result = node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
        matches.forEach { it.recycle() }
        return result
    }

    private fun clickRecorded(action: MacroAction): Boolean {
        val root = rootInActiveWindow
        if (root != null) {
            val candidates = mutableListOf<AccessibilityNodeInfo>()
            if (action.viewId.isNotBlank()) {
                runCatching { root.findAccessibilityNodeInfosByViewId(action.viewId) }
                    .getOrNull()?.let { candidates.addAll(it) }
            }
            if (candidates.isEmpty() && action.value.isNotBlank()) {
                runCatching { root.findAccessibilityNodeInfosByText(action.value) }
                    .getOrNull()?.let { candidates.addAll(it) }
            }

            val target = candidates.firstOrNull()
            if (target != null) {
                var clickable: AccessibilityNodeInfo? = target
                for (depth in 0 until 6) {
                    val current = clickable ?: break
                    if (current.isClickable) break
                    clickable = current.parent
                }
                val success = clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
                candidates.forEach { runCatching { it.recycle() } }
                if (success) return true
            } else {
                candidates.forEach { runCatching { it.recycle() } }
            }
        }

        // Fallback for controls whose accessibility node cannot be found again.
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        if (metrics.widthPixels <= 0 || metrics.heightPixels <= 0) return false
        tap(action.x * metrics.widthPixels, action.y * metrics.heightPixels)
        return true
    }

    private fun tap(x: Float, y: Float) {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
            .build()
        dispatchGesture(gesture, null, handler)
    }

    private fun swipe(x: Float, y: Float, x2: Float, y2: Float, duration: Long) {
        val path = Path().apply { moveTo(x, y); lineTo(x2, y2) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, duration.coerceAtLeast(100)))
            .build()
        dispatchGesture(gesture, null, handler)
    }

    companion object {
        @Volatile var instance: AppBotAccessibilityService? = null
            private set
    }
}
