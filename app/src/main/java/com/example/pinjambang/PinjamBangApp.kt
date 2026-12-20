package com.example.pinjambang

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.pinjambang.data.remote.ApiClient

class PinjamBangApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ApiClient.init(this)
        registerActivityLifecycleCallbacks(SystemBarInsets)
    }

    /**
     * Android 15+ draws every app edge-to-edge, so content would sit under the status bar,
     * the navigation bar and the keyboard. This pads each screen's content by those insets.
     * Welcome/auth screens keep their orange background under the status bar (no top padding).
     */
    private object SystemBarInsets : ActivityLifecycleCallbacks {
        private val fullBleedTop: Set<Class<*>> = setOf(
            MainActivity::class.java, AuthChoicePage::class.java,
            LoginPage::class.java, SignUpPage::class.java
        )

        override fun onActivityStarted(activity: Activity) {
            val content = activity.findViewById<View>(android.R.id.content) ?: return
            if (content.getTag(R.id.tag_insets_applied) != null) return
            content.setTag(R.id.tag_insets_applied, true)
            val padTop = activity.javaClass as Class<*> !in fullBleedTop
            // Orange welcome/auth screens need white status bar icons; the rest use dark ones.
            if (!padTop) {
                WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                    .isAppearanceLightStatusBars = false
            }
            ViewCompat.setOnApplyWindowInsetsListener(content) { v, insets ->
                val bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
                )
                v.setPadding(bars.left, if (padTop) bars.top else 0, bars.right, bars.bottom)
                WindowInsetsCompat.CONSUMED
            }
            ViewCompat.requestApplyInsets(content)
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }
}
