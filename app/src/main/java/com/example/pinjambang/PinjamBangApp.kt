
package com.example.pinjambang

import android.app.Activity
import android.app.Application
import android.graphics.Color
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

    private object SystemBarInsets : ActivityLifecycleCallbacks {

        override fun onActivityStarted(activity: Activity) {
            val content = activity.findViewById<View>(android.R.id.content) ?: return

            if (content.getTag(R.id.tag_insets_applied) != null) return

            content.setTag(R.id.tag_insets_applied, true)

            activity.window.statusBarColor = Color.WHITE
            activity.window.navigationBarColor = Color.WHITE

            WindowCompat.getInsetsController(
                activity.window,
                activity.window.decorView
            ).apply {
                isAppearanceLightStatusBars = true
                isAppearanceLightNavigationBars = true
            }

            ViewCompat.setOnApplyWindowInsetsListener(content) { view, insets ->
                val bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                )

                val ime = insets.getInsets(
                    WindowInsetsCompat.Type.ime()
                )

                view.setPadding(
                    bars.left,
                    bars.top,
                    bars.right,
                    maxOf(bars.bottom, ime.bottom)
                )

                WindowInsetsCompat.CONSUMED
            }

            ViewCompat.requestApplyInsets(content)
        }

        override fun onActivityCreated(
            activity: Activity,
            savedInstanceState: Bundle?
        ) = Unit

        override fun onActivityResumed(activity: Activity) = Unit

        override fun onActivityPaused(activity: Activity) = Unit

        override fun onActivityStopped(activity: Activity) = Unit

        override fun onActivitySaveInstanceState(
            activity: Activity,
            outState: Bundle
        ) = Unit

        override fun onActivityDestroyed(activity: Activity) = Unit
    }
}
