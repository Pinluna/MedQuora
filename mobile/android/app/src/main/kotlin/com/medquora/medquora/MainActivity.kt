package com.medquora.medquora

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    private var widgetChannel: MethodChannel? = null
    private var browserChannel: MethodChannel? = null
    private var pendingQuickPractice = false

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        if (intent?.action == ACTION_OPEN_QUICK_PRACTICE) {
            pendingQuickPractice = true
        }

        widgetChannel = MethodChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            CHANNEL_NAME,
        ).also { channel ->
            channel.setMethodCallHandler { call, result ->
                when (call.method) {
                    "syncWidget" -> {
                        val stats = call.arguments as? Map<*, *>
                        if (stats == null) {
                            result.error("INVALID_STATS", "Widget stats are missing.", null)
                            return@setMethodCallHandler
                        }
                        getSharedPreferences(
                            MedQuoraWidgetProvider.PREFERENCES,
                            MODE_PRIVATE,
                        ).edit()
                            .putInt("due", stats.number("due"))
                            .putInt("streak", stats.number("streak"))
                            .putInt("accuracy", stats.number("accuracy"))
                            .putInt("weeklyProgress", stats.number("weeklyProgress"))
                            .putInt("weeklyGoal", stats.number("weeklyGoal", 20))
                            .putInt("total", stats.number("total"))
                            .apply()
                        MedQuoraWidgetProvider.updateAll(this)
                        result.success(null)
                    }

                    "consumePendingQuickPractice" -> {
                        val shouldOpen = pendingQuickPractice ||
                            intent?.action == ACTION_OPEN_QUICK_PRACTICE
                        pendingQuickPractice = false
                        intent?.action = null
                        result.success(shouldOpen)
                    }

                    else -> result.notImplemented()
                }
            }
        }

        browserChannel = MethodChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            BROWSER_CHANNEL_NAME,
        ).also { channel ->
            channel.setMethodCallHandler { call, result ->
                when (call.method) {
                    "openUrl" -> {
                        val url = call.arguments as? String
                        val uri = url?.let { Uri.parse(it) }
                        if (uri == null || (uri.scheme != "http" && uri.scheme != "https")) {
                            result.error("INVALID_URL", "Only web links can be opened.", null)
                            return@setMethodCallHandler
                        }
                        try {
                            startActivity(
                                Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                            result.success(true)
                        } catch (error: ActivityNotFoundException) {
                            result.error("NO_BROWSER", "No browser is available on this device.", null)
                        }
                    }

                    else -> result.notImplemented()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_OPEN_QUICK_PRACTICE) {
            pendingQuickPractice = true
            widgetChannel?.invokeMethod("openQuickPractice", null)
        }
    }

    private fun Map<*, *>.number(key: String, default: Int = 0): Int {
        return (this[key] as? Number)?.toInt()?.coerceAtLeast(0) ?: default
    }

    companion object {
        const val CHANNEL_NAME = "com.medquora/widget"
        const val BROWSER_CHANNEL_NAME = "com.medquora/browser"
        const val ACTION_OPEN_QUICK_PRACTICE = "com.medquora.OPEN_QUICK_PRACTICE"
    }
}
