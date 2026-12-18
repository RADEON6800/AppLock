package app.hanage.AppLock.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

data class BlockRule(
    val packageName: String,
    val appName: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val isStrict: Boolean = false,
    val strictBootCount: Int = NO_BOOT_COUNT,
    val strictStartElapsedMillis: Long = NO_ELAPSED,
    val strictEndElapsedMillis: Long = NO_ELAPSED
) {
    private fun hasValidMonotonicAnchor(bootCount: Int): Boolean {
        return isStrict &&
            strictBootCount != NO_BOOT_COUNT &&
            strictBootCount == bootCount &&
            strictEndElapsedMillis != NO_ELAPSED
    }

    /**
     * 厳格ブロック中かつ同一ブートセッションであれば SystemClock.elapsedRealtime() を基準に判定し、
     * 端末の日時変更による早期解除やスケジュール回避を防ぐ。
     */
    fun isExpired(
        now: Long = System.currentTimeMillis(),
        bootCount: Int = NO_BOOT_COUNT,
        elapsedNow: Long = NO_ELAPSED
    ): Boolean {
        if (elapsedNow != NO_ELAPSED && hasValidMonotonicAnchor(bootCount)) {
            return elapsedNow >= strictEndElapsedMillis
        }
        return now >= endTimeMillis
    }

    fun isActive(
        now: Long = System.currentTimeMillis(),
        bootCount: Int = NO_BOOT_COUNT,
        elapsedNow: Long = NO_ELAPSED
    ): Boolean {
        if (elapsedNow != NO_ELAPSED && hasValidMonotonicAnchor(bootCount)) {
            val started = if (strictStartElapsedMillis != NO_ELAPSED) {
                elapsedNow >= strictStartElapsedMillis
            } else {
                now >= startTimeMillis
            }
            return started && elapsedNow < strictEndElapsedMillis
        }
        return now >= startTimeMillis && now < endTimeMillis
    }

    fun isUpcoming(
        now: Long = System.currentTimeMillis(),
        bootCount: Int = NO_BOOT_COUNT,
        elapsedNow: Long = NO_ELAPSED
    ): Boolean {
        if (elapsedNow != NO_ELAPSED && hasValidMonotonicAnchor(bootCount)) {
            return if (strictStartElapsedMillis != NO_ELAPSED) {
                elapsedNow < strictStartElapsedMillis
            } else {
                now < startTimeMillis
            }
        }
        return now < startTimeMillis
    }

    fun remainingMillis(
        now: Long = System.currentTimeMillis(),
        bootCount: Int = NO_BOOT_COUNT,
        elapsedNow: Long = NO_ELAPSED
    ): Long {
        if (elapsedNow != NO_ELAPSED && hasValidMonotonicAnchor(bootCount)) {
            return (strictEndElapsedMillis - elapsedNow).coerceAtLeast(0L)
        }
        return (endTimeMillis - now).coerceAtLeast(0L)
    }

    fun millisUntilStart(
        now: Long = System.currentTimeMillis(),
        bootCount: Int = NO_BOOT_COUNT,
        elapsedNow: Long = NO_ELAPSED
    ): Long {
        if (elapsedNow != NO_ELAPSED &&
            hasValidMonotonicAnchor(bootCount) &&
            strictStartElapsedMillis != NO_ELAPSED
        ) {
            return (strictStartElapsedMillis - elapsedNow).coerceAtLeast(0L)
        }
        return (startTimeMillis - now).coerceAtLeast(0L)
    }

    fun isExpired(context: Context, now: Long = System.currentTimeMillis()): Boolean =
        isExpired(now, readBootCount(context), SystemClock.elapsedRealtime())

    fun isActive(context: Context, now: Long = System.currentTimeMillis()): Boolean =
        isActive(now, readBootCount(context), SystemClock.elapsedRealtime())

    fun isUpcoming(context: Context, now: Long = System.currentTimeMillis()): Boolean =
        isUpcoming(now, readBootCount(context), SystemClock.elapsedRealtime())

    fun remainingMillis(context: Context, now: Long = System.currentTimeMillis()): Long =
        remainingMillis(now, readBootCount(context), SystemClock.elapsedRealtime())

    fun millisUntilStart(context: Context, now: Long = System.currentTimeMillis()): Long =
        millisUntilStart(now, readBootCount(context), SystemClock.elapsedRealtime())

    companion object {
        const val NO_BOOT_COUNT = -1
        const val NO_ELAPSED = -1L

        fun readBootCount(context: Context): Int {
            return runCatching {
                Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT)
            }.getOrDefault(NO_BOOT_COUNT)
        }

        fun create(
            context: Context,
            packageName: String,
            appName: String,
            startTimeMillis: Long,
            endTimeMillis: Long,
            isStrict: Boolean,
            now: Long = System.currentTimeMillis()
        ): BlockRule {
            return if (isStrict) {
                val bootCount = readBootCount(context)
                val elapsedNow = SystemClock.elapsedRealtime()
                val startElapsed = if (bootCount != NO_BOOT_COUNT) {
                    val delta = (startTimeMillis - now).coerceAtLeast(0L)
                    elapsedNow + delta
                } else {
                    NO_ELAPSED
                }
                val endElapsed = if (bootCount != NO_BOOT_COUNT) {
                    val delta = (endTimeMillis - now).coerceAtLeast(0L)
                    elapsedNow + delta
                } else {
                    NO_ELAPSED
                }
                BlockRule(
                    packageName = packageName,
                    appName = appName,
                    startTimeMillis = startTimeMillis,
                    endTimeMillis = endTimeMillis,
                    isStrict = true,
                    strictBootCount = bootCount,
                    strictStartElapsedMillis = startElapsed,
                    strictEndElapsedMillis = endElapsed
                )
            } else {
                BlockRule(
                    packageName = packageName,
                    appName = appName,
                    startTimeMillis = startTimeMillis,
                    endTimeMillis = endTimeMillis,
                    isStrict = false
                )
            }
        }
    }
}
