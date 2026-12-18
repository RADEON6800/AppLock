package app.hanage.AppLock.ui

import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.hanage.AppLock.data.AppPreferences
import app.hanage.AppLock.data.BlockRule
import app.hanage.AppLock.overlay.BlockOverlayManager
import app.hanage.AppLock.service.BlockMonitorService
import app.hanage.AppLock.util.AlarmScheduler
import app.hanage.AppLock.util.PermissionHelper
import app.hanage.AppLock.util.PermissionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class InstalledAppItem(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val isSystemApp: Boolean
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = AppPreferences(application)

    private val _showOnboarding = MutableStateFlow(!prefs.isOnboardingCompleted())
    val showOnboarding: StateFlow<Boolean> = _showOnboarding.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppItem>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppItem>> = _installedApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(true)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _selectedPackages = MutableStateFlow<Set<String>>(emptySet())
    val selectedPackages: StateFlow<Set<String>> = _selectedPackages.asStateFlow()

    private val _rules = MutableStateFlow<List<BlockRule>>(emptyList())
    val rules: StateFlow<List<BlockRule>> = _rules.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionHelper.checkAll(application))
    val permissions: StateFlow<PermissionStatus> = _permissions.asStateFlow()

    init {
        refreshPermissions()
        refreshRules()
        loadInstalledApps()
    }

    fun completeOnboarding() {
        prefs.setOnboardingCompleted(true)
        _showOnboarding.value = false
    }

    fun reopenOnboarding() {
        refreshPermissions()
        _showOnboarding.value = true
    }

    fun refreshPermissions() {
        _permissions.value = PermissionHelper.checkAll(getApplication())
    }

    fun refreshRules() {
        val validRules = prefs.pruneExpiredRules()
        _rules.value = validRules
        val strictPackages = validRules.filter { it.isStrict }.map { it.packageName }.toSet()
        if (strictPackages.isNotEmpty()) {
            _selectedPackages.value = _selectedPackages.value - strictPackages
        }
        // アプリ再起動・復帰時に有効/予約中ルールがあれば監視サービスを確実に立ち上げる
        if (validRules.isNotEmpty() && !BlockMonitorService.isRunning) {
            BlockMonitorService.start(getApplication(), isRestart = true)
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _isLoadingApps.value = true
            val context = getApplication<Application>()
            val pm = context.packageManager
            val myPkg = context.packageName

            val launchable = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val launchablePackages = pm.queryIntentActivities(launchable, 0)
                .map { it.activityInfo.packageName }
                .toSet()

            val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .asSequence()
                .filter { it.packageName != myPkg }
                .filter { it.packageName in launchablePackages }
                .map { info ->
                    val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val label = runCatching { pm.getApplicationLabel(info).toString() }
                        .getOrDefault(info.packageName)
                    val icon = runCatching { pm.getApplicationIcon(info) }.getOrNull()
                    InstalledAppItem(
                        packageName = info.packageName,
                        label = label,
                        icon = icon,
                        isSystemApp = isSystem
                    )
                }
                .sortedBy { it.label.lowercase() }
                .toList()

            _installedApps.value = apps
            _isLoadingApps.value = false
        }
    }

    fun toggleAppSelection(packageName: String) {
        val context = getApplication<Application>()
        val existingRule = prefs.pruneExpiredRules().firstOrNull { it.packageName == packageName }
        if (existingRule != null && existingRule.isStrict) {
            Toast.makeText(
                context,
                "厳格ブロック中のため、終了時刻まで変更・解除できません",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val current = _selectedPackages.value.toMutableSet()
        if (!current.add(packageName)) {
            current.remove(packageName)
        }
        _selectedPackages.value = current
    }

    fun applyBlockRules(startTimeMillis: Long, endTimeMillis: Long, isStrict: Boolean) {
        val context = getApplication<Application>()
        val now = System.currentTimeMillis()
        val selected = _selectedPackages.value
        if (selected.isEmpty()) return
        if (endTimeMillis <= startTimeMillis || endTimeMillis <= now) return

        val existingStrictPackages = prefs.pruneExpiredRules(now)
            .filter { it.isStrict }
            .map { it.packageName }
            .toSet()
        val appMap = _installedApps.value.associateBy { it.packageName }

        val newRules = selected
            .filterNot { it in existingStrictPackages }
            .map { pkg ->
                val name = appMap[pkg]?.label ?: pkg
                BlockRule.create(
                    context = context,
                    packageName = pkg,
                    appName = name,
                    startTimeMillis = startTimeMillis,
                    endTimeMillis = endTimeMillis,
                    isStrict = isStrict,
                    now = now
                )
            }

        if (newRules.isNotEmpty()) {
            prefs.addOrUpdateRules(newRules, now)
            newRules.forEach { AlarmScheduler.scheduleRuleAlarms(context, it) }
            BlockMonitorService.start(context)
        }

        _selectedPackages.value = emptySet()
        refreshRules()
    }

    fun removeRule(packageName: String) {
        val context = getApplication<Application>()
        val now = System.currentTimeMillis()
        val existing = prefs.getRuleFor(packageName)
        if (existing != null && existing.isStrict && !existing.isExpired(context, now)) {
            Toast.makeText(
                context,
                "厳格ブロックは終了時刻まで解除できません",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val removed = prefs.removeRule(packageName, now)
        if (!removed) return

        AlarmScheduler.cancelRuleAlarms(context, packageName)
        BlockOverlayManager.dismissIfPackageMatches(context, packageName)
        val remaining = prefs.pruneExpiredRules(now)
        if (remaining.isEmpty()) {
            BlockMonitorService.stop(context)
        }
        refreshRules()
    }
}
