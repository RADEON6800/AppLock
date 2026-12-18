package app.hanage.AppLock.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import app.hanage.AppLock.data.AppPreferences
import app.hanage.AppLock.overlay.BlockOverlayManager
import app.hanage.AppLock.util.AlarmScheduler

class AppBlockerAccessibilityService : AccessibilityService() {

    private lateinit var prefs: AppPreferences

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = AppPreferences(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val evt = event ?: return
        if (evt.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            evt.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) return

        if (!::prefs.isInitialized) {
            prefs = AppPreferences(this)
        }

        val packageName = evt.packageName?.toString() ?: return
        if (packageName == this.packageName) return

        val rule = prefs.getActiveRuleFor(packageName)
        if (rule != null) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            BlockOverlayManager.show(this, rule)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (!::prefs.isInitialized) {
            prefs = AppPreferences(this)
        }
        // タスクキル時、ルールが残っていれば監視サービスの自己再起動も保険として予約する
        if (prefs.pruneExpiredRules().isNotEmpty()) {
            AlarmScheduler.scheduleServiceRestart(applicationContext)
        }
    }

    override fun onInterrupt() {
        // No-op
    }
}
