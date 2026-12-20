package com.example.pinjambang

import android.app.Activity
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import com.example.pinjambang.databinding.LayoutBottomNavBinding

enum class NavTab {
    HOME, EXPLORE, MY_ITEMS, ACTIVITY, PROFILE
}

/**
 * Bottom navigation. Home is the root screen; every other tab opens on top of Home
 * and replaces the previous tab, so Back from any tab returns to Home.
 */
object BottomNavHelper {

    fun setup(
        activity: Activity,
        navBinding: LayoutBottomNavBinding,
        activeTab: NavTab,
        onExploreSamePage: (() -> Unit)? = null
    ) {
        val orange = ContextCompat.getColorStateList(activity, R.color.brand_orange)
        val gray = ContextCompat.getColorStateList(activity, R.color.ink_secondary)

        val tabs = listOf(
            Triple(NavTab.HOME, navBinding.ivNavHome, navBinding.tvNavHome),
            Triple(NavTab.EXPLORE, navBinding.ivNavExplore, navBinding.tvNavExplore),
            Triple(NavTab.MY_ITEMS, navBinding.ivNavMyItems, navBinding.tvNavMyItems),
            Triple(NavTab.ACTIVITY, navBinding.ivNavActivity, navBinding.tvNavActivity),
            Triple(NavTab.PROFILE, navBinding.ivNavProfile, navBinding.tvNavProfile)
        )

        tabs.forEach { (tab, icon, label) ->
            val tint = if (tab == activeTab) orange else gray
            ImageViewCompat.setImageTintList(icon, tint)
            label.setTextColor(tint)
        }

        navBinding.navHome.setOnClickListener { go(activity, activeTab, NavTab.HOME) }
        navBinding.navExplore.setOnClickListener {
            if (activeTab == NavTab.EXPLORE) onExploreSamePage?.invoke()
            else go(activity, activeTab, NavTab.EXPLORE)
        }
        navBinding.navMyItems.setOnClickListener { go(activity, activeTab, NavTab.MY_ITEMS) }
        navBinding.navActivity.setOnClickListener { go(activity, activeTab, NavTab.ACTIVITY) }
        navBinding.navProfile.setOnClickListener { go(activity, activeTab, NavTab.PROFILE) }
    }

    fun go(activity: Activity, from: NavTab, to: NavTab, extras: Intent.() -> Unit = {}) {
        if (from == to) return
        val target = when (to) {
            NavTab.HOME -> HomePage::class.java
            NavTab.EXPLORE -> ExplorePage::class.java
            NavTab.MY_ITEMS -> MyItemsPage::class.java
            NavTab.ACTIVITY -> ActivityPage::class.java
            NavTab.PROFILE -> ProfilePage::class.java
        }
        val intent = Intent(activity, target).apply(extras)
        if (to == NavTab.HOME) {
            // Return to the existing Home instead of stacking a new one.
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        activity.startActivity(intent)
        activity.overridePendingTransition(0, 0)
        if (from != NavTab.HOME) activity.finish()
    }
}
