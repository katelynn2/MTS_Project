package com.example.pinjambang

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.ItemDto
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityHomeBinding
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class HomePage : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding
    private val formatter = NumberFormat.getIntegerInstance(Locale.US)

    private var selectedCategory: String? = null
    private var currentQuery: String = ""
    private var remoteItems: List<ItemDto> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ApiClient.loadToken(this)

        val userName = intent.getStringExtra(EXTRA_USER_NAME) ?: "Joe"
        val pointsDisplay = intent.getStringExtra(EXTRA_POINTS_DISPLAY) ?: "35,000 pts"

        binding.tvGreeting.text = "Hi, $userName!"
        binding.tvPointsBalance.text = pointsDisplay

        loadAssetIntoView("calculator.png", binding.ivCalculator)
        loadAssetIntoView("chopper.png", binding.ivChopper)
        loadAssetIntoView("avatar.png", binding.ivAvatar)

        setupListeners()
        filterRecommendations()
        loadHomeFromApi()
    }

    override fun onResume() {
        super.onResume()
        loadHomeFromApi()
    }

    private fun loadHomeFromApi() {
        lifecycleScope.launch {
            try {
                val meRes = runCatching { ApiClient.api.getMe() }.getOrNull()
                val apiName = meRes?.data?.name
                if (meRes?.success == true && !apiName.isNullOrBlank()) {
                    binding.tvGreeting.text = "Hi, $apiName!"
                }

                val walletRes = runCatching { ApiClient.api.getWallet() }.getOrNull()
                val available = walletRes?.data?.availablePoints
                if (walletRes?.success == true && available != null) {
                    binding.tvPointsBalance.text = "${formatter.format(available)} pts"
                }

                val itemsRes = runCatching {
                    ApiClient.api.getItems(status = "AVAILABLE", limit = 6)
                }.getOrNull()
                if (itemsRes?.success == true && !itemsRes.data.isNullOrEmpty()) {
                    remoteItems = itemsRes.data
                    bindFeaturedCards()
                }
                filterRecommendations()
            } catch (_: Exception) {
                // Pertahankan tampilan fallback lokal
            }
        }
    }

    private fun bindFeaturedCards() {
        val calcItem = remoteItems.firstOrNull {
            it.name.contains("calculator", ignoreCase = true) ||
                    it.category.equals("Academic", ignoreCase = true)
        } ?: remoteItems.getOrNull(0)

        val chopperItem = remoteItems.firstOrNull { it.id != calcItem?.id }

        if (calcItem != null) {
            binding.cardItemCalculator.setOnClickListener {
                startActivity(calcItem.toDetailIntent())
            }
        }
        if (chopperItem != null) {
            binding.cardItemChopper.setOnClickListener {
                startActivity(chopperItem.toDetailIntent())
            }
        }
    }

    private fun ItemDto.toDetailIntent(): Intent {
        val asset = if (name.contains("chopper", ignoreCase = true)) "chopper.png" else "calculator.png"
        return ItemDetailPage.newIntent(
            context = this@HomePage,
            itemId = id,
            title = name,
            category = category ?: "Academic",
            points = points,
            location = location ?: "Campus",
            owner = "Owner #$ownerId",
            ownerRole = "BINUS Student",
            description = description ?: "",
            assetFileName = asset
        )
    }

    private fun loadAssetIntoView(fileName: String, targetView: ImageView) {
        val bitmap: Bitmap? = try {
            assets.open(fileName).use { inputStream ->
                BitmapFactory.decodeStream(inputStream)
            }
        } catch (_: Exception) {
            null
        }

        if (bitmap != null) {
            targetView.setImageBitmap(bitmap)
        }
    }

    private fun setupListeners() {
        binding.ivNotification.setOnClickListener {
            Toast.makeText(this, "You’re all caught up.", Toast.LENGTH_SHORT).show()
        }

        binding.ivAvatar.setOnClickListener {
            startActivity(Intent(this, WalletPage::class.java))
        }

        binding.tvViewWallet.setOnClickListener {
            startActivity(Intent(this, WalletPage::class.java))
        }

        binding.etSearchItems.doAfterTextChanged { text ->
            currentQuery = text?.toString().orEmpty().trim().lowercase()
            filterRecommendations()
        }

        val categoryViews = mapOf(
            binding.catAcademic to "Academic",
            binding.catSports to "Sports",
            binding.catUtensils to "Utensils",
            binding.catElectronics to "Electronics"
        )

        categoryViews.forEach { (view, categoryName) ->
            view.setOnClickListener {
                selectedCategory = if (selectedCategory == categoryName) null else categoryName
                updateCategorySelectionUI()
                filterRecommendations()
            }
        }

        binding.tvSeeAllCategories.setOnClickListener {
            selectedCategory = null
            updateCategorySelectionUI()
            filterRecommendations()
            binding.scrollHomePage.smoothScrollTo(0, binding.rowRecommendedItems.top)
        }

        binding.tvSeeAllRecommended.setOnClickListener {
            startActivity(Intent(this, ExplorePage::class.java))
        }

        binding.cardItemCalculator.setOnClickListener {
            startActivity(
                ItemDetailPage.newIntent(
                    context = this,
                    itemId = 1,
                    title = "Scientific Calculator Joyko",
                    category = "Academic",
                    points = 25000,
                    location = "Pacific Garden",
                    owner = "Andi",
                    description = "Casio/Joyko scientific calculator",
                    assetFileName = "calculator.png"
                )
            )
        }

        binding.cardItemChopper.setOnClickListener {
            startActivity(
                ItemDetailPage.newIntent(
                    context = this,
                    itemId = 2,
                    title = "Chopper",
                    category = "Utensils",
                    points = 15000,
                    location = "Binus Alsut",
                    owner = "Andi",
                    description = "Portable food chopper",
                    assetFileName = "chopper.png"
                )
            )
        }

        BottomNavHelper.setup(
            activity = this,
            navBinding = binding.bottomNavHome,
            activeTab = NavTab.HOME,
            onExploreSamePage = {
                binding.etSearchItems.requestFocus()
            }
        )
    }

    private fun updateCategorySelectionUI() {
        val alphaMap = mapOf(
            binding.catAcademic to "Academic",
            binding.catSports to "Sports",
            binding.catUtensils to "Utensils",
            binding.catElectronics to "Electronics"
        )
        alphaMap.forEach { (view, name) ->
            view.alpha = if (selectedCategory == null || selectedCategory == name) 1.0f else 0.55f
        }
    }

    private fun filterRecommendations() {
        val calcVisible = (selectedCategory == null || selectedCategory == "Academic") &&
                (currentQuery.isEmpty() || "scientific calculator".contains(currentQuery) || "academic".contains(currentQuery))

        val chopperVisible = (selectedCategory == null || selectedCategory == "Utensils") &&
                (currentQuery.isEmpty() || "chopper".contains(currentQuery) || "utensils".contains(currentQuery))

        binding.cardItemCalculator.visibility = if (calcVisible) View.VISIBLE else View.GONE
        binding.cardItemChopper.visibility = if (chopperVisible) View.VISIBLE else View.GONE

        val anyVisible = calcVisible || chopperVisible
        binding.rowRecommendedItems.visibility = if (anyVisible) View.VISIBLE else View.GONE
        binding.tvEmptyItems.visibility = if (anyVisible) View.GONE else View.VISIBLE
    }

    companion object {
        const val EXTRA_USER_NAME = "extra_user_name"
        const val EXTRA_POINTS_DISPLAY = "extra_points_display"
    }
}