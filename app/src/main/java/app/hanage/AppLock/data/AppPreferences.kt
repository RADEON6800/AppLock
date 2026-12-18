package app.hanage.AppLock.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class AppPreferences(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isOnboardingCompleted(): Boolean {
        return prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
    }

    fun setOnboardingCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, completed).apply()
    }

    fun getRules(): List<BlockRule> {
        val raw = prefs.getString(KEY_RULES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        BlockRule(
                            packageName = obj.getString("packageName"),
                            appName = obj.getString("appName"),
                            startTimeMillis = obj.getLong("startTimeMillis"),
                            endTimeMillis = obj.getLong("endTimeMillis"),
                            isStrict = obj.optBoolean("isStrict", false),
                            strictBootCount = obj.optInt("strictBootCount", BlockRule.NO_BOOT_COUNT),
                            strictStartElapsedMillis = obj.optLong("strictStartElapsedMillis", BlockRule.NO_ELAPSED),
                            strictEndElapsedMillis = obj.optLong("strictEndElapsedMillis", BlockRule.NO_ELAPSED)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveRules(rules: List<BlockRule>) {
        val array = JSONArray()
        rules.forEach { rule ->
            val obj = JSONObject().apply {
                put("packageName", rule.packageName)
                put("appName", rule.appName)
                put("startTimeMillis", rule.startTimeMillis)
                put("endTimeMillis", rule.endTimeMillis)
                put("isStrict", rule.isStrict)
                put("strictBootCount", rule.strictBootCount)
                put("strictStartElapsedMillis", rule.strictStartElapsedMillis)
                put("strictEndElapsedMillis", rule.strictEndElapsedMillis)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_RULES, array.toString()).apply()
    }

    /**
     * 期限切れでない厳格ブロックルールの上書き解除・短縮・開始遅延をデータ層でも拒否する。
     */
    fun addOrUpdateRules(newRules: List<BlockRule>, now: Long = System.currentTimeMillis()) {
        val map = getRules().associateBy { it.packageName }.toMutableMap()
        newRules.forEach { candidate ->
            val existing = map[candidate.packageName]
            if (existing != null && existing.isStrict && !existing.isExpired(appContext, now)) {
                // 厳格ブロック適用済みアプリは解除・短縮・非厳格化できない
                return@forEach
            }
            map[candidate.packageName] = candidate
        }
        saveRules(map.values.sortedBy { it.endTimeMillis })
    }

    fun removeRule(packageName: String, now: Long = System.currentTimeMillis()): Boolean {
        val current = getRules()
        val target = current.firstOrNull { it.packageName == packageName } ?: return false
        if (target.isStrict && !target.isExpired(appContext, now)) {
            return false
        }
        val updated = current.filterNot { it.packageName == packageName }
        saveRules(updated)
        return true
    }

    fun pruneExpiredRules(now: Long = System.currentTimeMillis()): List<BlockRule> {
        val current = getRules()
        val valid = current.filterNot { it.isExpired(appContext, now) }
        if (valid.size != current.size) {
            saveRules(valid)
        }
        return valid
    }

    fun getRuleFor(packageName: String): BlockRule? {
        return getRules().firstOrNull { it.packageName == packageName }
    }

    fun getActiveRuleFor(packageName: String, now: Long = System.currentTimeMillis()): BlockRule? {
        return getRules().firstOrNull {
            it.packageName == packageName && it.isActive(appContext, now)
        }
    }

    companion object {
        private const val PREFS_NAME = "applock_prefs"
        private const val KEY_RULES = "block_rules"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
    }
}
