package app.hanage.AppLock.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.hanage.AppLock.data.AppPreferences
import app.hanage.AppLock.service.BlockMonitorService
import app.hanage.AppLock.util.AlarmScheduler

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) return

        // Direct Boot 中は Credential Encrypted ストレージ未復号の場合があるため安全にガードする
        runCatching {
            val prefs = AppPreferences(context)
            val rules = prefs.pruneExpiredRules()
            if (rules.isNotEmpty()) {
                rules.forEach { AlarmScheduler.scheduleRuleAlarms(context, it) }
                BlockMonitorService.start(context, isRestart = true)
            }
        }
    }
}
