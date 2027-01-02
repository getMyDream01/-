package com.king.novels

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AndroidApp.context = applicationContext
        AndroidApp.activity = this
        Boot.begin("onCreate")
        attachCrashCatcher()
        // 「打开方式 → 悦听」送进来的文件，先记下来，Compose 那边起来再取
        runCatching {
            if (intent?.action == Intent.ACTION_VIEW) {
                IncomingOpen.push(intent.data?.toString())
                AppLog.i("open", "onCreate 外部打开 ${intent.data}")
            }
        }
        ThemeImagePicker.register(this)
        BookTextPicker.register(this)
        CoverImagePicker.register(this)
        FontFilePicker.register(this)
        TextWriter.register(this)
        BookFolderScan.register(this)
        AudioPicker.register(this)
        // 全局铺满：窗口不替系统栏留位，标题栏/状态栏区域直接由页面自己画
        try {
            val clear = android.graphics.Color.TRANSPARENT
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.auto(clear, clear),
                navigationBarStyle = SystemBarStyle.auto(clear, clear)
            )
            AppLog.i("edge", "onCreate enableEdgeToEdge ok")
        } catch (t: Throwable) {
            AppLog.i("edge", "onCreate 失败 ${t.message}")
        }
        setContent { CrashAware { AppRoot() } }
        // 启动时按上次地址自动连一次
        val saved = Prefs.get("serverUrl", Api.baseUrl)
        Api.baseUrl = saved
        // 「更多」里那组屏幕设置在启动时生效
        setScreenOrientation(Prefs.get("screenOrientation", "跟随系统"))
        keepScreenOn(Prefs.get("screenTimeout", "true").toBoolean())
        setSystemBars(
            Prefs.get("hideStatusBar", "false").toBoolean(),
            Prefs.get("hideNavBar", "false").toBoolean()
        )
        setDisplayCompat(
            Prefs.get("fillCutout", "false").toBoolean(),
            Prefs.get("expandCutout", "false").toBoolean(),
            Prefs.get("optOutEdge", "false").toBoolean()
        )
        // 关于页要显示真实版本号：装一次写一次，别在 UI 里写死
        val verName = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        }.getOrDefault("")
        Prefs.put("appVersion", verName)
        AppLog.i(
            "app",
            "启动 $verName sdk=${android.os.Build.VERSION.SDK_INT} " +
                "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} 服务=$saved"
        )
    }

    // App 已经开着的时候又从这个应用点「打开方式」：直接记下新 uri
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        runCatching {
            if (intent.action == Intent.ACTION_VIEW) {
                IncomingOpen.push(intent.data?.toString())
                AppLog.i("open", "onNewIntent 外部打开 ${intent.data}")
            }
        }
    }

    // 音量键翻页：只有阅读页注册了回调、并且「音量键翻页」开着的时候才吃掉按键，
    // 别的地方音量键照旧调音量
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        val h = HardKeys.onTurn
        if (h != null && !HardKeys.letSystemHandle && Prefs.get("volumeTurn", "true").toBoolean()) {
            when (keyCode) {
                android.view.KeyEvent.KEYCODE_VOLUME_UP -> {
                    AppLog.i("key", "音量上 → 上一页"); h(-1); return true
                }
                android.view.KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    AppLog.i("key", "音量下 → 下一页"); h(1); return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}
