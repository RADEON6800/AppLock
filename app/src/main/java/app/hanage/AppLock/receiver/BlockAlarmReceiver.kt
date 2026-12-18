package app.hanage.AppLock.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.hanage.AppLock.data.AppPreferences
import app.hanage.AppLock.overlay.BlockOverlayManager
import app.hanage.AppLock.service.BlockMonitorService
import app.hanage.AppLock.util.AlarmScheduler

class BlockAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = AppPreferences(context)
        val remaining = prefs.pruneExpiredRules()
        val action = intent?.action
        val eventType = intent?.getStringExtra(AlarmScheduler.EXTRA_EVENT_TYPE)
        val packageName = intent?.getStringExtra(AlarmScheduler.EXTRA_PACKAGE_NAME)

        if (action == AlarmScheduler.ACTION_RESTART_MONITOR) {
            // タスクキル後の自己再起動。有効または予約中のルールが残っていればアラームと監視サービスを復元する
            if (remaining.isNotEmpty()) {
                remaining.forEach { AlarmScheduler.scheduleRuleAlarms(context, it) }
                BlockMonitorService.start(context, isRestart = true)
            } else {
                AlarmScheduler.cancelServiceRestart(context)
                BlockOverlayManager.dismiss(context)
                BlockMonitorService.stop(context)
            }
            return
        }

        if (eventType == AlarmScheduler.EVENT_END && packageName != null) {
            val activeRule = remaining.firstOrNull { it.packageName == packageName }
            if (activeRule == null) {
                BlockOverlayManager.dismissIfPackageMatches(context, packageName)
            } else {
                // 時刻変更などで終了アラームが早発火した場合は再スケジュールして監視を継続する
                AlarmScheduler.scheduleRuleAlarms(context, activeRule)
            }
        }

        if (eventType == AlarmScheduler.EVENT_START || remaining.isNotEmpty()) {
            BlockMonitorService.start(context)
        } else {
            AlarmScheduler.cancelServiceRestart(context)
            BlockOverlayManager.dismiss(context)
            BlockMonitorService.stop(context)
        }
    }
}
