package com.example.pinjambang

import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Search and filter items that are available to borrow. */
class ExplorePage : AppCompatActivity() {

    private lateinit var binding: ActivityExploreBinding

    private var query: String = ""
    private var category: String? = null
    private var location: String? = null
    private var price: PriceRange = PriceRange.ANY
    private var myId: Int? = null
    private var items: List<ItemDto> = emptyList()
    private var fetchJob: Job? = null

    enum class PriceRange(val label: String, val matches: (Int) -> Boolean) {
        ANY("Any price", { true }),
        LOW("Up to 15 pts", { it <= 15 }),
        MID("16 - 30 pts", { it in 16..30 }),
        HIGH("Over 30 pts", { it > 30 })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExploreBinding.inflate(layoutInflater)
        setContentView(binding.root)

        query = intent.getStringExtra(EXTRA_QUERY).orEmpty()
        category = intent.getStringExtra(EXTRA_CATEGORY)
        if (query.isNotEmpty()) binding.etExploreSearch.setText(query)

        setupListeners()
        updateFilterLabels()
    }

    override fun onResume() {
        super.onResume()
        fetchItems()
    }

    private fun setupListeners() {
        binding.etExploreSearch.doAfterTextChanged { text ->
            val newQuery = text?.toString().orEmpty().trim()
            if (newQuery == query) return@doAfterTextChanged
            query = newQuery
            fetchItems(debounceMs = 300)
        }

        binding.btnFilterType.setOnClickListener {
            val options = listOf("All types") + Categories.names
            choose("Item type", options, category ?: "All types") { chosen ->
                category = chosen.takeIf { it != "All types" }
                updateFilterLabels()
                fetchItems()
            }
        }

        binding.btnFilterLocation.setOnClickListener {
            val locations = items.mapNotNull { it.location?.trim() }.filter { it.isNotEmpty() }
                .distinct().sorted()
            choose("Location", listOf("All locations") + locations, location ?: "All locations") { chosen ->
                location = chosen.takeIf { it != "All locations" }
                updateFilterLabels()
                render()
            }
        }

        binding.btnFilterPrice.setOnClickListener {
            choose("Price", PriceRange.entries.map { it.label }, price.label) { chosen ->
                price = PriceRange.entries.first { it.label == chosen }
                updateFilterLabels()
                render()
            }
        }

        binding.tvClearFilters.setOnClickListener {
            query = ""
            category = null
            location = null
            price = PriceRange.ANY
            binding.etExploreSearch.setText("")
            updateFilterLabels()
            fetchItems()
        }

        BottomNavHelper.setup(
            activity = this,
            navBinding = binding.bottomNavExplore,
            activeTab = NavTab.EXPLORE,
            onExploreSamePage = {
                binding.etExploreSearch.requestFocus()
                getSystemService(InputMethodManager::class.java)
                    ?.showSoftInput(binding.etExploreSearch, InputMethodManager.SHOW_IMPLICIT)
            }
        )
    }

    /** Search and category are filtered by the backend; location and price locally. */
    private fun fetchItems(debounceMs: Long = 0) {
        fetchJob?.cancel()
        fetchJob = lifecycleScope.launch {
            if (debounceMs > 0) delay(debounceMs)
            try {
                if (myId == null) myId = runCatching { ApiClient.api.getMe().data?.id }.getOrNull()
                val res = ApiClient.api.getItems(
                    q = query.ifBlank { null },
                    category = category,
                    status = ItemStatus.AVAILABLE,
                    limit = 100
                )
                if (res.success) items = res.data.orEmpty()
                else toast(res.message ?: "Failed to load items")
            } catch (_: Exception) {
                toast(NETWORK_ERROR)
            }
            render()
        }
    }

    private fun choose(title: String, options: List<String>, current: String, onSelected: (String) -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(options.toTypedArray(), options.indexOf(current).coerceAtLeast(0)) { dialog, which ->
                onSelected(options[which])
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateFilterLabels() {
        binding.btnFilterType.text = "${category ?: "Types"}  ⌄"
        binding.btnFilterLocation.text = "${location ?: "Location"}  ⌄"
        binding.btnFilterPrice.text = "${if (price == PriceRange.ANY) "Price" else price.label}  ⌄"
    }

    private fun render() {
        val filtered = items.filter { item ->
            (location == null || item.location.equals(location, ignoreCase = true)) &&
                price.matches(item.points)
        }

        binding.containerExploreItems.removeAllViews()
        val empty = filtered.isEmpty()
        binding.containerExploreItems.visibility = if (empty) View.GONE else View.VISIBLE
        binding.layoutEmptyExplore.visibility = if (empty) View.VISIBLE else View.GONE

        filtered.forEach { item ->
            val card = ItemExploreCardBinding.inflate(layoutInflater, binding.containerExploreItems, false)
            val owner = if (item.ownerId == myId) "You" else item.ownerLabel
            card.tvExploreItemName.text = item.name
            card.tvExploreItemMeta.text = "$owner - ${item.location ?: "-"}"
            card.tvExploreItemPoints.text = Format.points(item.points)
            card.ivExploreItem.contentDescription = item.name
            card.ivExploreItem.loadItemImage(item.imageUrl, item.category)
            card.root.setOnClickListener { startActivity(ItemDetailPage.newIntent(this, item.id)) }
            binding.containerExploreItems.addView(card.root)
        }
    }

    companion object {
        const val EXTRA_QUERY = "extra_query"
        const val EXTRA_CATEGORY = "extra_category"
    }
}
