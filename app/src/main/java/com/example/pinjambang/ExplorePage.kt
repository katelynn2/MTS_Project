
package com.example.pinjambang

import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.ItemDto
import com.example.pinjambang.data.model.ItemStatus
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityExploreBinding
import com.example.pinjambang.databinding.ItemExploreCardBinding
import com.example.pinjambang.ui.Categories
import com.example.pinjambang.ui.Format
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.loadItemImage
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ExplorePage : AppCompatActivity() {

    private lateinit var binding: ActivityExploreBinding

    private var query = ""
    private var category: String? = null
    private var location: String? = null
    private var price = PriceRange.ANY
    private var myId: Int? = null
    private var items: List<ItemDto> = emptyList()
    private var fetchJob: Job? = null

    enum class PriceRange(
        val label: String,
        val matches: (Int) -> Boolean
    ) {
        ANY("Any price", { true }),
        LOW("Up to 15,000 pts", { it <= 15_000 }),
        MID("15,001 - 30,000 pts", { it in 15_001..30_000 }),
        HIGH("Over 30,000 pts", { it > 30_000 })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityExploreBinding.inflate(layoutInflater)
        setContentView(binding.root)

        query = intent.getStringExtra(EXTRA_QUERY).orEmpty()
        category = intent.getStringExtra(EXTRA_CATEGORY)

        binding.etExploreSearch.setText(query)

        setupListeners()
        renderCategories()
        updateFilterButton()
    }

    override fun onResume() {
        super.onResume()
        fetchItems()
    }

    override fun onDestroy() {
        fetchJob?.cancel()
        super.onDestroy()
    }

    private fun setupListeners() {
        binding.etExploreSearch.doAfterTextChanged {
            val newQuery = it?.toString()?.trim().orEmpty()

            if (newQuery != query) {
                query = newQuery
                fetchItems(300)
            }
        }

        binding.btnExploreFilters.setOnClickListener {
            showFilters()
        }

        binding.btnClearExplore.setOnClickListener {
            clearFilters()
        }

        BottomNavHelper.setup(
            activity = this,
            navBinding = binding.bottomNavExplore,
            activeTab = NavTab.EXPLORE,
            onExploreSamePage = {
                binding.etExploreSearch.requestFocus()
                getSystemService(InputMethodManager::class.java)
                    ?.showSoftInput(
                        binding.etExploreSearch,
                        InputMethodManager.SHOW_IMPLICIT
                    )
            }
        )
    }

    private fun fetchItems(debounceMs: Long = 0) {
        fetchJob?.cancel()

        fetchJob = lifecycleScope.launch {
            try {
                if (debounceMs > 0) delay(debounceMs)

                binding.tvExploreCount.text = "Loading items..."

                if (myId == null) {
                    myId = runCatching {
                        ApiClient.api.getMe().data?.id
                    }.getOrNull()
                }

                val response = ApiClient.api.getItems(
                    q = query.ifBlank { null },
                    category = category,
                    status = ItemStatus.AVAILABLE,
                    limit = 100
                )

                if (response.success) {
                    items = response.data.orEmpty()
                    render()
                } else {
                    toast(response.message ?: "Failed to load items")
                    render()
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                binding.tvExploreCount.text = "Unable to load items"
                toast(NETWORK_ERROR)
            }
        }
    }

    private fun renderCategories() {
        binding.containerExploreCategories.removeAllViews()

        val categories = listOf("All") + Categories.names

        categories.forEach { name ->
            val selected =
                if (name == "All") category == null
                else category.equals(name, ignoreCase = true)

            val chip = TextView(this).apply {
                text = name
                textSize = 12f
                includeFontPadding = false
                typeface = resources.getFont(R.font.montserrat_semibold)
                gravity = View.TEXT_ALIGNMENT_CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setPadding(
                    dp(17),
                    dp(9),
                    dp(17),
                    dp(9)
                )
                setTextColor(
                    ContextCompat.getColor(
                        this@ExplorePage,
                        if (selected) R.color.white
                        else R.color.ink_secondary
                    )
                )
                setBackgroundResource(
                    if (selected) R.drawable.bg_explore_chip_selected
                    else R.drawable.bg_explore_chip
                )
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    category = name.takeIf { it != "All" }
                    renderCategories()
                    fetchItems()
                }
            }

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(36)
            ).apply {
                marginEnd = dp(8)
            }

            binding.containerExploreCategories.addView(chip, params)
        }
    }

    private fun showFilters() {
        val options = arrayOf(
            "Filter by location",
            "Filter by points",
            "Clear filters"
        )

        AlertDialog.Builder(this)
            .setTitle("Filters")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> chooseLocation()
                    1 -> choosePrice()
                    2 -> clearFilters()
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun chooseLocation() {
        val locations = items
            .mapNotNull { it.location?.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()

        val options = listOf("All locations") + locations

        AlertDialog.Builder(this)
            .setTitle("Pickup location")
            .setSingleChoiceItems(
                options.toTypedArray(),
                options.indexOf(location ?: "All locations")
                    .coerceAtLeast(0)
            ) { dialog, which ->
                location = options[which].takeIf {
                    it != "All locations"
                }

                dialog.dismiss()
                updateFilterButton()
                render()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun choosePrice() {
        val options = PriceRange.values().map { it.label }

        AlertDialog.Builder(this)
            .setTitle("Points range")
            .setSingleChoiceItems(
                options.toTypedArray(),
                PriceRange.values().indexOf(price)
            ) { dialog, which ->
                price = PriceRange.values()[which]
                dialog.dismiss()
                updateFilterButton()
                render()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun clearFilters() {
        category = null
        location = null
        price = PriceRange.ANY
        query = ""

        binding.etExploreSearch.setText("")

        renderCategories()
        updateFilterButton()
        fetchItems()
    }

    private fun updateFilterButton() {
        val activeCount =
            (if (location != null) 1 else 0) +
                    (if (price != PriceRange.ANY) 1 else 0)

        binding.tvFilterCount.text =
            if (activeCount > 0) "Filters ($activeCount)"
            else "Filters"
    }

    private fun render() {
        val filtered = items.filter { item ->
            (location == null ||
                    item.location.equals(location, ignoreCase = true)) &&
                    price.matches(item.points)
        }

        binding.containerExploreItems.removeAllViews()

        binding.tvExploreCount.text =
            if (filtered.size == 1) "1 item available"
            else "${filtered.size} items available"

        binding.containerExploreItems.visibility =
            if (filtered.isEmpty()) View.GONE else View.VISIBLE

        binding.layoutEmptyExplore.visibility =
            if (filtered.isEmpty()) View.VISIBLE else View.GONE

        filtered.forEach { item ->
            val card = ItemExploreCardBinding.inflate(
                layoutInflater,
                binding.containerExploreItems,
                false
            )

            val owner = when {
                item.ownerId == myId -> "You"
                item.owner?.name?.isNotBlank() == true -> item.owner.name
                item.ownerId != null -> "Member #${item.ownerId}"
                else -> "Member"
            }

            val pickup = item.location
                ?.takeIf { it.isNotBlank() }
                ?: "Location not set"

            card.tvExploreItemName.text = item.name
            card.tvExploreItemMeta.text = "$owner · $pickup"
            card.tvExploreItemPoints.text = Format.points(item.points)

            card.ivExploreItem.contentDescription = item.name
            card.ivExploreItem.loadItemImage(
                item.imageUrl,
                item.category
            )

            card.root.setOnClickListener {
                startActivity(
                    ItemDetailPage.newIntent(this, item.id)
                )
            }

            binding.containerExploreItems.addView(card.root)
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_QUERY = "extra_query"
        const val EXTRA_CATEGORY = "extra_category"
    }
}
