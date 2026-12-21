
package com.example.pinjambang

import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.ItemDto
import com.example.pinjambang.data.model.ItemStatus
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityHomeBinding
import com.example.pinjambang.ui.Format
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.loadItemImage
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.launch

class HomePage : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.tvGreeting.text = "Hi!"
        binding.tvPointsBalance.text = "- pts"
        binding.cardItemCalculator.visibility = View.GONE
        binding.cardItemChopper.visibility = View.GONE
        binding.tvEmptyItems.text = "No items available yet."

        setupListeners()
    }

    override fun onResume() {
        super.onResume()
        loadHome()
    }

    private fun setupListeners() {
        binding.ivNotification.setOnClickListener {
            BottomNavHelper.go(this, NavTab.HOME, NavTab.ACTIVITY)
        }

        binding.ivAvatar.setOnClickListener {
            BottomNavHelper.go(this, NavTab.HOME, NavTab.PROFILE)
        }

        binding.tvViewWallet.setOnClickListener {
            startActivity(android.content.Intent(this, WalletPage::class.java))
        }

        binding.cardPoints.setOnClickListener {
            startActivity(android.content.Intent(this, WalletPage::class.java))
        }

        binding.etSearchItems.imeOptions = EditorInfo.IME_ACTION_SEARCH
        binding.etSearchItems.setSingleLine()

        binding.etSearchItems.setOnEditorActionListener { view, actionId, event ->
            val enterPressed =
                event?.keyCode == KeyEvent.KEYCODE_ENTER &&
                        event.action == KeyEvent.ACTION_DOWN

            if (actionId == EditorInfo.IME_ACTION_SEARCH || enterPressed) {
                openExplore(view.text?.toString()?.trim())
                true
            } else {
                false
            }
        }

        mapOf(
            binding.catAcademic to "Academic",
            binding.catSports to "Sports",
            binding.catUtensils to "Utensils",
            binding.catElectronics to "Electronics"
        ).forEach { (view, category) ->
            view.setOnClickListener {
                openExplore(category = category)
            }
        }

        binding.tvSeeAllCategories.setOnClickListener {
            openExplore()
        }

        binding.tvSeeAllRecommended.setOnClickListener {
            openExplore()
        }

        BottomNavHelper.setup(
            this,
            binding.bottomNavHome,
            NavTab.HOME
        )
    }

    private fun openExplore(
        query: String? = null,
        category: String? = null
    ) {
        BottomNavHelper.go(this, NavTab.HOME, NavTab.EXPLORE) {
            putExtra(ExplorePage.EXTRA_QUERY, query)
            putExtra(ExplorePage.EXTRA_CATEGORY, category)
        }
    }

    private fun loadHome() {
        lifecycleScope.launch {
            try {
                val me = ApiClient.api.getMe()
                val myId = me.data?.id

                me.data?.let {
                    binding.tvGreeting.text = "Hi, ${it.name}!"
                    binding.tvPointsBalance.text =
                        Format.points(it.wallet?.availablePoints ?: 0)
                }

                val response = ApiClient.api.getItems(
                    status = ItemStatus.AVAILABLE,
                    limit = 20
                )

                if (!response.success) {
                    toast(response.message ?: "Failed to load items")
                    return@launch
                }

                val recommended = response.data.orEmpty()
                    .filter { it.ownerId != myId }
                    .take(2)

                bindRecommended(recommended)

            } catch (_: Exception) {
                toast(NETWORK_ERROR)
            }
        }
    }

    private fun bindRecommended(items: List<ItemDto>) {
        val slots = listOf(
            Triple(
                binding.cardItemCalculator,
                binding.ivCalculator,
                binding.tvCalculatorTitle
            ) to binding.tvCalculatorPoints,
            Triple(
                binding.cardItemChopper,
                binding.ivChopper,
                binding.tvChopperTitle
            ) to binding.tvChopperPoints
        )

        slots.forEachIndexed { index, (views, pointsView) ->
            val (card, image, title) = views
            val item = items.getOrNull(index)

            if (item == null) {
                card.visibility = View.GONE
                card.setOnClickListener(null)
                return@forEachIndexed
            }

            card.visibility = View.VISIBLE
            title.text = item.name
            pointsView.text = Format.points(item.points)
            image.contentDescription = item.name
            image.loadItemImage(item.imageUrl, item.category)

            card.setOnClickListener {
                startActivity(
                    ItemDetailPage.newIntent(this, item.id)
                )
            }
        }

        binding.rowRecommendedItems.visibility =
            if (items.isEmpty()) View.GONE else View.VISIBLE

        binding.tvEmptyItems.visibility =
            if (items.isEmpty()) View.VISIBLE else View.GONE
    }

    companion object {
        const val EXTRA_USER_NAME = "extra_user_name"
    }
}