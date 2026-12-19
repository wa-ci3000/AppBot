package de.appbot.automation

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AppBotAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var running = false

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() { stopMacro() }

    override fun onServiceConnected() {
        instance = this
        super.onServiceConnected()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        stopMacro()
        super.onDestroy()
    }

    fun runMacro(macro: Macro) {
        if (running || !macro.enabled) return
        running = true
        runStep(macro.actions, 0)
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
