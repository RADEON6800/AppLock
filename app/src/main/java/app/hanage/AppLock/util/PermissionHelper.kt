package app.hanage.AppLock.util

import android.Manifest
import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.text.TextUtils
import androidx.core.content.ContextCompat
import app.hanage.AppLock.service.AppBlockerAccessibilityService

enum class PermissionItemType {
    ACCESSIBILITY,
    OVERLAY,
    USAGE_ACCESS,
    BATTERY_OPTIMIZATION,
    EXACT_ALARM,
    NOTIFICATIONS
}

data class PermissionItemInfo(
    val type: PermissionItemType,
    val title: String,
    val description: String,
    val note: String? = null,
    val granted: Boolean
)

data class PermissionStatus(
    val accessibilityEnabled: Boolean,
    val overlayEnabled: Boolean,
    val usageAccessEnabled: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val exactAlarmEnabled: Boolean,
    val notificationsEnabled: Boolean,
    val requiresNotificationPermission: Boolean
) {
    fun toItemList(): List<PermissionItemInfo> = buildList {
        add(
            PermissionItemInfo(
                type = PermissionItemType.ACCESSIBILITY,
                title = "Accessibility (ユーザー補助)",
                description = "ブロック対象アプリの起動を即座に検出し、ホームへ戻して制限画面を表示します。",
                granted = accessibilityEnabled
            )
        )
        add(
            PermissionItemInfo(
                type = PermissionItemType.OVERLAY,
                title = "Display Over Other Apps",
                description = "制限中画面（残り時間のカウントダウン表示）を他のアプリの上に重ねて表示します。",
                granted = overlayEnabled
            )
        )
        add(
            PermissionItemInfo(
                type = PermissionItemType.USAGE_ACCESS,
                title = "Usage Access (使用状況へのアクセス)",
                description = "フォアグラウンドのアプリを監視するためのバックアップとして利用します。",
                granted = usageAccessEnabled
            )
        )
        add(
            PermissionItemInfo(
                type = PermissionItemType.BATTERY_OPTIMIZATION,
                title = "バッテリー最適化の除外",
                description = "バックグラウンドの監視サービスがOSにより停止されないようにします。",
                granted = batteryOptimizationIgnored
            )
        )
        add(
            PermissionItemInfo(
                type = PermissionItemType.EXACT_ALARM,
                title = "アラームとリマインダー",
                description = "設定した開始・終了時刻に正確にブロックを切り替えます。",
                granted = exactAlarmEnabled
            )
        )
        if (requiresNotificationPermission) {
            add(
                PermissionItemInfo(
                    type = PermissionItemType.NOTIFICATIONS,
                    title = "通知権限 (Android 13以降)",
                    description = "ブロック監視用フォアグラウンドサービスの動作状態をステータスバーに表示します。",
                    granted = notificationsEnabled
                )
            )
        }
    }

    val totalCount: Int
        get() = if (requiresNotificationPermission) 6 else 5

    val grantedCount: Int
        get() = toItemList().count { it.granted }

    val remainingCount: Int
        get() = (totalCount - grantedCount).coerceAtLeast(0)

    val allGranted: Boolean
        get() = grantedCount == totalCount

    val firstMissing: PermissionItemInfo?
        get() = toItemList().firstOrNull { !it.granted }
}

object PermissionHelper {

    fun checkAll(context: Context): PermissionStatus {
        val requiresNotifications = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        return PermissionStatus(
            accessibilityEnabled = isAccessibilityServiceEnabled(context),
            overlayEnabled = isOverlayEnabled(context),
            usageAccessEnabled = isUsageAccessEnabled(context),
            batteryOptimizationIgnored = isBatteryOptimizationIgnored(context),
            exactAlarmEnabled = isExactAlarmEnabled(context),
            notificationsEnabled = isNotificationsEnabled(context),
            requiresNotificationPermission = requiresNotifications
        )
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expectedComponent = ComponentName(
            context,
            AppBlockerAccessibilityService::class.java
        ).flattenToString()

        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val component = splitter.next()
            if (component.equals(expectedComponent, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun isOverlayEnabled(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun isUsageAccessEnabled(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isExactAlarmEnabled(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun isNotificationsEnabled(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun openPermissionSetting(
        context: Context,
        type: PermissionItemType,
        onRequestNotificationPermission: (() -> Unit)? = null
    ) {
        when (type) {
            PermissionItemType.ACCESSIBILITY -> openAccessibilitySettings(context)
            PermissionItemType.OVERLAY -> openOverlaySettings(context)
            PermissionItemType.USAGE_ACCESS -> openUsageAccessSettings(context)
            PermissionItemType.BATTERY_OPTIMIZATION -> openBatteryOptimizationSettings(context)
            PermissionItemType.EXACT_ALARM -> openExactAlarmSettings(context)
            PermissionItemType.NOTIFICATIONS -> {
                if (onRequestNotificationPermission != null &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    onRequestNotificationPermission()
                } else {
                    openNotificationSettings(context)
                }
            }
        }
    }

    fun openAccessibilitySettings(context: Context) {
        safeStart(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    fun openOverlaySettings(context: Context) {
        safeStart(
            context,
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
        )
    }

    fun openUsageAccessSettings(context: Context) {
        safeStart(context, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val direct = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(direct) }.onFailure {
            safeStart(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:${context.packageName}")
            )
            safeStart(context, intent)
        }
    }

    fun openNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
        }
        safeStart(context, intent)
    }

    /**
     * 端末メーカー独自の「自動起動 / バックグラウンド許可」設定画面を開く Intent を推測する。
     * OS標準APIが存在しないため機種ごとに個別対応し、見つからない場合はアプリ詳細設定にフォールバックする。
     */
    fun autoStartIntent(context: Context): Intent {
        val manufacturer = Build.MANUFACTURER.lowercase()
        val candidates = mutableListOf<Intent>()

        when {
            manufacturer.contains("xiaomi") ||
                manufacturer.contains("redmi") ||
                manufacturer.contains("poco") -> {
                candidates.add(
                    componentIntent(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"
                    )
                )
            }
            manufacturer.contains("huawei") || manufacturer.contains("honor") -> {
                candidates.add(
                    componentIntent(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
                    )
                )
                candidates.add(
                    componentIntent(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.optimize.process.ProtectActivity"
                    )
                )
            }
            manufacturer.contains("oppo") -> {
                candidates.add(
                    componentIntent(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                    )
                )
                candidates.add(
                    componentIntent(
                        "com.oppo.safe",
                        "com.oppo.safe.permission.startup.StartupAppListActivity"
                    )
                )
            }
            manufacturer.contains("vivo") -> {
                candidates.add(
                    componentIntent(
                        "com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                    )
                )
            }
            manufacturer.contains("samsung") -> {
                candidates.add(
                    componentIntent(
                        "com.samsung.android.lool",
                        "com.samsung.android.sm.ui.battery.BatteryActivity"
                    )
                )
            }
            manufacturer.contains("oneplus") -> {
                candidates.add(
                    componentIntent(
                        "com.oneplus.security",
                        "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"
                    )
                )
            }
        }

        for (intent in candidates) {
            if (intent.resolveActivity(context.packageManager) != null) return intent
        }

        return appDetailsIntent(context)
    }

    fun isXiaomi(): Boolean {
        val m = Build.MANUFACTURER.lowercase()
        return m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")
    }

    /**
     * Xiaomi (MIUI / HyperOS) 独自の権限画面（「バックグラウンドでポップアップを表示」等）。
     */
    fun xiaomiPermissionEditorIntents(context: Context): List<Intent> {
        fun editor(cls: String) = Intent("miui.intent.action.APP_PERM_EDITOR").apply {
            setClassName("com.miui.securitycenter", cls)
            putExtra("extra_pkgname", context.packageName)
        }
        return listOf(
            editor("com.miui.permcenter.permissions.PermissionsEditorActivity"),
            editor("com.miui.permcenter.permissions.AppPermissionsEditorActivity")
        )
    }

    fun appDetailsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )

    fun openAutoStartSettings(context: Context) {
        val intent = autoStartIntent(context)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            safeStart(context, appDetailsIntent(context))
        }
    }

    fun openXiaomiPermissionSettings(context: Context) {
        for (intent in xiaomiPermissionEditorIntents(context)) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) {
                return
            }
        }
        safeStart(context, appDetailsIntent(context))
    }

    private fun componentIntent(pkg: String, cls: String): Intent =
        Intent().apply {
            component = ComponentName(pkg, cls)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    private fun safeStart(context: Context, intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
