package app.hanage.AppLock.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.hanage.AppLock.MainActivity
import app.hanage.AppLock.R
import app.hanage.AppLock.data.AppPreferences
import app.hanage.AppLock.overlay.BlockOverlayManager
import app.hanage.AppLock.util.AlarmScheduler
import app.hanage.AppLock.util.PermissionHelper

class BlockMonitorService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: AppPreferences
    private var lastForegroundPkg: String? = null
    private var lastNotificationActiveCount: Int = -1
    private var isMonitoring: Boolean = false
    private var restartScheduled: Boolean = false
    private var abortedBySystemRestriction: Boolean = false
    private var pendingHomeLaunch: Runnable? = null

    private val pollRunnable = object : Runnable {
        override fun run() {
            checkForegroundApp()
            if (isMonitoring) {
                handler.postDelayed(this, POLL_INTERVAL_MS)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        prefs = AppPreferences(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP) {
            AlarmScheduler.cancelServiceRestart(applicationContext)
            BlockOverlayManager.dismiss(applicationContext)
            cancelPendingHomeLaunch()
            isMonitoring = false
            abortedBySystemRestriction = false
            handler.removeCallbacks(pollRunnable)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        restartScheduled = false
        abortedBySystemRestriction = false

        val rules = prefs.pruneExpiredRules()
        val now = System.currentTimeMillis()
        val activeCount = rules.count { it.isActive(this, now) }
        lastNotificationActiveCount = activeCount

        // startForegroundService() 経由の起動時は必ず 5〜10 秒以内に startForeground() を呼ぶ必要がある
        val startedFg = runCatching {
            startForeground(NOTIFICATION_ID, buildNotification(activeCount))
        }.isSuccess
        if (!startedFg) {
            abortedBySystemRestriction = true
            isMonitoring = false
            handler.removeCallbacks(pollRunnable)
            stopSelf()
            return START_NOT_STICKY
        }

        if (rules.isEmpty()) {
            AlarmScheduler.cancelServiceRestart(applicationContext)
            BlockOverlayManager.dismiss(applicationContext)
            cancelPendingHomeLaunch()
            isMonitoring = false
            handler.removeCallbacks(pollRunnable)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        // システムに殺された後の START_STICKY（intent=null）や、タスクキル直後の自己再起動ケース。
        // すでに監視中であれば直前パッケージ等の状態を維持したまま監視を継続する。
        val isResume = action == null ||
            action == ACTION_RESTART ||
            intent?.getBooleanExtra(EXTRA_RESUME, false) == true
        if (!isResume || !isMonitoring) {
            isMonitoring = true
            handler.removeCallbacks(pollRunnable)
            handler.post(pollRunnable)
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // タスクキル（最近使ったアプリからのスワイプ）時、有効または予約中のルールが残っていれば
        // AlarmManager 経由で即座に自分自身（BlockAlarmReceiver）を再起動し、監視を継続させる。
        if (prefs.pruneExpiredRules().isNotEmpty()) {
            restartScheduled = true
            AlarmScheduler.scheduleServiceRestart(applicationContext, RESTART_DELAY_MS)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(pollRunnable)
        cancelPendingHomeLaunch()
        isMonitoring = false
        isRunning = false

        // ルールが残っている状態で予期せず破棄された場合のバックアップ再起動予約
        if (!abortedBySystemRestriction && !restartScheduled && prefs.pruneExpiredRules().isNotEmpty()) {
            AlarmScheduler.scheduleServiceRestart(applicationContext, DESTROY_RESTART_DELAY_MS)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun checkForegroundApp() {
        val now = System.currentTimeMillis()
        val rules = prefs.pruneExpiredRules(now)
        if (rules.isEmpty()) {
            AlarmScheduler.cancelServiceRestart(applicationContext)
            BlockOverlayManager.dismiss(this)
            cancelPendingHomeLaunch()
            isMonitoring = false
            handler.removeCallbacks(pollRunnable)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        val activeCount = rules.count { it.isActive(this, now) }
        if (activeCount != lastNotificationActiveCount) {
            lastNotificationActiveCount = activeCount
            val nm = getSystemService(NotificationManager::class.java)
            nm.notify(NOTIFICATION_ID, buildNotification(activeCount))
        }

        if (!PermissionHelper.isUsageAccessEnabled(this)) return

        val currentPkg = getCurrentForegroundPackage() ?: lastForegroundPkg ?: return
        lastForegroundPkg = currentPkg
        if (currentPkg == packageName) return

        val activeRule = prefs.getActiveRuleFor(currentPkg, now)
        if (activeRule != null) {
            // バックグラウンド起動制限を回避しやすくするため、先にオーバーレイを表示してからホームへ戻す
            BlockOverlayManager.show(this, activeRule)
            launchHomeWithOverlayDelay()
        }
    }

    private fun launchHomeWithOverlayDelay() {
        cancelPendingHomeLaunch()
        val homeLaunch = Runnable {
            pendingHomeLaunch = null
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { startActivity(homeIntent) }
        }
        if (Settings.canDrawOverlays(this)) {
            pendingHomeLaunch = homeLaunch
            handler.postDelayed(homeLaunch, HOME_LAUNCH_DELAY_MS)
        } else {
            homeLaunch.run()
        }
    }

    private fun cancelPendingHomeLaunch() {
        pendingHomeLaunch?.let { handler.removeCallbacks(it) }
        pendingHomeLaunch = null
    }

    private fun getCurrentForegroundPackage(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val endTime = System.currentTimeMillis()
        val startTime = endTime - 10_000L
        val usageEvents = usm.queryEvents(startTime, endTime)
        val event = UsageEvents.Event()
        var latestPkg: String? = null
        var latestTime = 0L

        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED &&
                event.timeStamp >= latestTime
            ) {
                latestTime = event.timeStamp
                latestPkg = event.packageName
            }
        }
        return latestPkg
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "アプリブロック監視",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "選択したアプリの制限期間中にバックグラウンド監視を行います。"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(activeCount: Int): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (activeCount > 0) {
            "${activeCount}件のアプリを制限中です"
        } else {
            "スケジュールされた制限を待機中です"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("AppLock 動作中")
            .setContentText(contentText)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(pendingIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "app.hanage.AppLock.action.MONITOR_START"
        const val ACTION_RESTART = "app.hanage.AppLock.action.MONITOR_RESTART"
        const val ACTION_STOP = "app.hanage.AppLock.action.MONITOR_STOP"
        const val EXTRA_RESUME = "extra_resume"

        private const val CHANNEL_ID = "applock_monitor_channel"
        private const val NOTIFICATION_ID = 1001
        private const val POLL_INTERVAL_MS = 1_500L
        private const val RESTART_DELAY_MS = AlarmScheduler.DEFAULT_RESTART_DELAY_MS
        private const val DESTROY_RESTART_DELAY_MS = 1_000L
        private const val HOME_LAUNCH_DELAY_MS = 150L

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context, isRestart: Boolean = false) {
            val intent = Intent(context, BlockMonitorService::class.java).apply {
                action = if (isRestart) ACTION_RESTART else ACTION_START
                putExtra(EXTRA_RESUME, isRestart)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            AlarmScheduler.cancelServiceRestart(context)
            context.stopService(Intent(context, BlockMonitorService::class.java))
        }
    }
}
