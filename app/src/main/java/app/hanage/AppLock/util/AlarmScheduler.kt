package app.hanage.AppLock.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import app.hanage.AppLock.data.BlockRule
import app.hanage.AppLock.receiver.BlockAlarmReceiver

object AlarmScheduler {

    const val ACTION_BLOCK_ALARM = "app.hanage.AppLock.ACTION_BLOCK_ALARM"
    const val ACTION_RESTART_MONITOR = "app.hanage.AppLock.ACTION_RESTART_MONITOR"
    const val EXTRA_PACKAGE_NAME = "extra_package_name"
    const val EXTRA_EVENT_TYPE = "extra_event_type"
    const val EXTRA_RESUME = "extra_resume"
    const val EVENT_START = "start"
    const val EVENT_END = "end"

    const val DEFAULT_RESTART_DELAY_MS = 500L
    private const val RESTART_REQUEST_CODE = 9911

    fun scheduleRuleAlarms(context: Context, rule: BlockRule) {
        // 新しいルールの開始/終了時刻がすでに過去でも、以前の予約済みアラームが残留しないよう先にキャンセルする
        cancelRuleAlarms(context, rule.packageName)

        val now = System.currentTimeMillis()
        val elapsedNow = SystemClock.elapsedRealtime()
        val bootCount = BlockRule.readBootCount(context)
        val useElapsed = rule.isStrict &&
            rule.strictBootCount != BlockRule.NO_BOOT_COUNT &&
            rule.strictBootCount == bootCount &&
            rule.strictEndElapsedMillis != BlockRule.NO_ELAPSED

        if (useElapsed) {
            if (rule.strictStartElapsedMillis != BlockRule.NO_ELAPSED &&
                rule.strictStartElapsedMillis > elapsedNow
            ) {
                scheduleExact(
                    context = context,
                    alarmType = AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtMillis = rule.strictStartElapsedMillis,
                    packageName = rule.packageName,
                    eventType = EVENT_START
                )
            }
            if (rule.strictEndElapsedMillis > elapsedNow) {
                scheduleExact(
                    context = context,
                    alarmType = AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtMillis = rule.strictEndElapsedMillis,
                    packageName = rule.packageName,
                    eventType = EVENT_END
                )
            }
        } else {
            if (rule.startTimeMillis > now) {
                scheduleExact(
                    context = context,
                    alarmType = AlarmManager.RTC_WAKEUP,
                    triggerAtMillis = rule.startTimeMillis,
                    packageName = rule.packageName,
                    eventType = EVENT_START
                )
            }
            if (rule.endTimeMillis > now) {
                scheduleExact(
                    context = context,
                    alarmType = AlarmManager.RTC_WAKEUP,
                    triggerAtMillis = rule.endTimeMillis,
                    packageName = rule.packageName,
                    eventType = EVENT_END
                )
            }
        }
    }

    fun cancelRuleAlarms(context: Context, packageName: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        listOf(EVENT_START, EVENT_END).forEach { type ->
            val pi = buildPendingIntent(
                context = context,
                packageName = packageName,
                eventType = type,
                flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }
    }

    /**
     * タスクキルや予期しない停止時に、AlarmManager 経由で即座に監視サービスを自己再起動する。
     */
    fun scheduleServiceRestart(context: Context, delayMs: Long = DEFAULT_RESTART_DELAY_MS) {
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = buildRestartPendingIntent(
            context = appContext,
            flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        ) ?: return

        val triggerAt = SystemClock.elapsedRealtime() + delayMs.coerceAtLeast(100L)
        scheduleExactWithFallback(am, AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
    }

    fun cancelServiceRestart(context: Context) {
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = buildRestartPendingIntent(
            context = appContext,
            flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    private fun scheduleExact(
        context: Context,
        alarmType: Int,
        triggerAtMillis: Long,
        packageName: String,
        eventType: String
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = buildPendingIntent(
            context = context,
            packageName = packageName,
            eventType = eventType,
            flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        ) ?: return

        scheduleExactWithFallback(am, alarmType, triggerAtMillis, pi)
    }

    private fun scheduleExactWithFallback(
        am: AlarmManager,
        alarmType: Int,
        triggerAtMillis: Long,
        pi: PendingIntent
    ) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }

        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(alarmType, triggerAtMillis, pi)
            } else {
                am.setAndAllowWhileIdle(alarmType, triggerAtMillis, pi)
            }
        } catch (_: SecurityException) {
            // 正確なアラームの許可が外されている場合は、精度の低い予約で代替する
            am.setAndAllowWhileIdle(alarmType, triggerAtMillis, pi)
        }
    }

    private fun buildPendingIntent(
        context: Context,
        packageName: String,
        eventType: String,
        flags: Int
    ): PendingIntent? {
        // action + data URI を一意にすることで hashCode 衝突を防ぎ、cancel 時の完全一致を保証する
        val intent = Intent(context, BlockAlarmReceiver::class.java).apply {
            action = ACTION_BLOCK_ALARM
            data = Uri.parse("applock://alarm/$eventType/${Uri.encode(packageName)}")
            putExtra(EXTRA_PACKAGE_NAME, packageName)
            putExtra(EXTRA_EVENT_TYPE, eventType)
        }
        val requestCode = "$eventType:$packageName".hashCode()
        return PendingIntent.getBroadcast(context, requestCode, intent, flags)
    }

    private fun buildRestartPendingIntent(
        context: Context,
        flags: Int
    ): PendingIntent? {
        val intent = Intent(context, BlockAlarmReceiver::class.java).apply {
            action = ACTION_RESTART_MONITOR
            data = Uri.parse("applock://restart/monitor")
            putExtra(EXTRA_RESUME, true)
        }
        return PendingIntent.getBroadcast(context, RESTART_REQUEST_CODE, intent, flags)
    }
}
