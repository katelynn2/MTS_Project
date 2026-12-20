package com.example.pinjambang

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import com.example.pinjambang.databinding.LayoutBottomNavBinding

enum class NavTab {
    HOME, EXPLORE, MY_ITEMS, ACTIVITY, PROFILE
}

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

        navBinding.navHome.setOnClickListener {
            if (activeTab != NavTab.HOME) {
                activity.startActivity(Intent(activity, HomePage::class.java))
                activity.finish()
            }
        }

        navBinding.navExplore.setOnClickListener {
            if (activeTab == NavTab.HOME && onExploreSamePage != null) {
                onExploreSamePage.invoke()
            } else if (activeTab != NavTab.EXPLORE) {
                activity.startActivity(Intent(activity, ExplorePage::class.java))
                activity.finish()
            }
        }

        navBinding.navMyItems.setOnClickListener {
            if (activeTab != NavTab.MY_ITEMS) {
                activity.startActivity(Intent(activity, MyItemsPage::class.java))
                activity.finish()
            }
        }

        navBinding.navActivity.setOnClickListener {
            if (activeTab != NavTab.ACTIVITY) {
                Toast.makeText(activity, "Activity selected", Toast.LENGTH_SHORT).show()
            }
        }

        navBinding.navProfile.setOnClickListener {
            if (activeTab != NavTab.PROFILE) {
                Toast.makeText(activity, "Profile selected", Toast.LENGTH_SHORT).show()
            }
        }
    }
}