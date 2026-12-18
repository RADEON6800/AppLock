package app.hanage.AppLock.overlay

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import app.hanage.AppLock.data.BlockRule
import app.hanage.AppLock.util.TimeFormatter

object BlockOverlayManager {

    private var overlayView: View? = null
    private var remainingTextView: TextView? = null
    private var currentRule: BlockRule? = null
    private var updateRunnable: Runnable? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun show(context: Context, rule: BlockRule) {
        val appContext = context.applicationContext
        mainHandler.post {
            if (!Settings.canDrawOverlays(appContext)) return@post
            val now = System.currentTimeMillis()
            if (rule.isExpired(appContext, now)) {
                dismissInternal(appContext)
                return@post
            }

            // 同一ルールで表示中なら再生成せずカウントダウン更新を継続する
            if (overlayView != null && currentRule == rule) {
                remainingTextView?.text = "残り時間: ${TimeFormatter.formatRemaining(rule.remainingMillis(appContext, now))}"
                return@post
            }

            dismissInternal(appContext)

            val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }

            val accentHex = if (rule.isStrict) "#FF5A5F" else "#478BFF"
            val badgeBgHex = if (rule.isStrict) "#3E1C1E" else "#1A2F52"
            val badgeLabel = if (rule.isStrict) "STRICT LOCK・解除不可" else "LOCKED"
            val endLabel = if (rule.isStrict) {
                "終了予定: ${TimeFormatter.formatDateTime(rule.endTimeMillis)}（期間終了まで解除不可）"
            } else {
                "終了予定: ${TimeFormatter.formatDateTime(rule.endTimeMillis)}"
            }

            val root = LinearLayout(appContext).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.parseColor("#EB000000"))
                setPadding(dp(appContext, 32), dp(appContext, 32), dp(appContext, 32), dp(appContext, 32))
            }

            val card = LinearLayout(appContext).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(appContext, 22).toFloat()
                    setColor(Color.parseColor("#1C1C1E"))
                }
                setPadding(dp(appContext, 28), dp(appContext, 36), dp(appContext, 28), dp(appContext, 36))
            }

            val badge = TextView(appContext).apply {
                text = badgeLabel
                setTextColor(Color.parseColor(accentHex))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.08f
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(appContext, 100).toFloat()
                    setColor(Color.parseColor(badgeBgHex))
                }
                setPadding(dp(appContext, 12), dp(appContext, 5), dp(appContext, 12), dp(appContext, 5))
            }

            val title = TextView(appContext).apply {
                text = "${rule.appName} は制限中です"
                setTextColor(Color.parseColor("#F2F2F7"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(0, dp(appContext, 14), 0, dp(appContext, 10))
            }

            val remainingText = TextView(appContext).apply {
                text = "残り時間: ${TimeFormatter.formatRemaining(rule.remainingMillis(appContext, now))}"
                setTextColor(Color.parseColor("#F2F2F7"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(appContext, 6))
            }

            val endTimeText = TextView(appContext).apply {
                text = endLabel
                setTextColor(Color.parseColor("#9A9AA1"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(appContext, 24))
            }

            val homeButton = Button(appContext).apply {
                text = "ホーム画面に戻る"
                setTextColor(Color.WHITE)
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                backgroundTintList = null
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(appContext, 16).toFloat()
                    setColor(Color.parseColor("#478BFF"))
                }
                setPadding(dp(appContext, 28), dp(appContext, 14), dp(appContext, 28), dp(appContext, 14))
                setOnClickListener {
                    dismiss(appContext)
                    val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    runCatching { appContext.startActivity(homeIntent) }
                }
            }

            card.addView(badge)
            card.addView(title)
            card.addView(remainingText)
            card.addView(endTimeText)
            card.addView(homeButton)

            val cardParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            root.addView(card, cardParams)

            runCatching {
                wm.addView(root, params)
            }.onSuccess {
                overlayView = root
                remainingTextView = remainingText
                currentRule = rule
                startCountdownLoop(appContext)
            }
        }
    }

    fun dismiss(context: Context) {
        val appContext = context.applicationContext
        mainHandler.post {
            dismissInternal(appContext)
        }
    }

    fun dismissIfPackageMatches(context: Context, packageName: String) {
        val appContext = context.applicationContext
        mainHandler.post {
            if (currentRule?.packageName == packageName) {
                dismissInternal(appContext)
            }
        }
    }

    private fun startCountdownLoop(appContext: Context) {
        stopCountdownLoop()
        val runnable = object : Runnable {
            override fun run() {
                val activeRule = currentRule ?: return
                val textView = remainingTextView ?: return
                val now = System.currentTimeMillis()
                val remaining = activeRule.remainingMillis(appContext, now)
                if (activeRule.isExpired(appContext, now) || remaining <= 0L) {
                    dismissInternal(appContext)
                    return
                }
                textView.text = "残り時間: ${TimeFormatter.formatRemaining(remaining)}"
                val delayMs = (remaining % 1_000L).let { mod ->
                    if (mod == 0L) 1_000L else mod + 20L
                }
                mainHandler.postDelayed(this, delayMs)
            }
        }
        updateRunnable = runnable
        mainHandler.postDelayed(runnable, 1_000L)
    }

    private fun stopCountdownLoop() {
        updateRunnable?.let { mainHandler.removeCallbacks(it) }
        updateRunnable = null
    }

    private fun dismissInternal(appContext: Context) {
        stopCountdownLoop()
        val view = overlayView
        if (view != null) {
            val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            runCatching { wm.removeView(view) }
        }
        overlayView = null
        remainingTextView = null
        currentRule = null
    }

    private fun dp(context: Context, value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }
}
