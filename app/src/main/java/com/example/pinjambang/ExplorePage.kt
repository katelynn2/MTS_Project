package com.example.pinjambang

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityExploreBinding
import com.example.pinjambang.databinding.ItemExploreCardBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

data class ExploreItem(
    val id: Int,
    val name: String,
    val owner: String,
    val location: String,
    val points: Int,
    val type: String,
    val description: String = "",
    val assetFileName: String
)

class ExplorePage : AppCompatActivity() {

    private lateinit var binding: ActivityExploreBinding

    private var currentQuery: String = ""
    private var selectedType: String = "All types"
    private var selectedLocation: String = "All locations"
    private var selectedPrice: String = "Any price"
    private var searchJob: Job? = null

    private val bitmapCache = mutableMapOf<String, Bitmap?>()

    private val fallbackItems: List<ExploreItem> = buildList {
        add(
            ExploreItem(
                id = 1,
                name = "Scientific Calculator",
                owner = "Andi",
                location = "Binus Alsut",
                points = 25000,
                type = "Electronics",
                assetFileName = "calculator.png"
            )
        )
        add(
            ExploreItem(
                id = 2,
                name = "Chopper",
                owner = "Andi",
                location = "Binus Alsut",
                points = 15000,
                type = "Kitchen",
                assetFileName = "chopper.png"
            )
        )
        for (i in 0 until 4) {
            add(
                ExploreItem(
                    id = i + 3,
                    name = "Tripod",
                    owner = "Andi",
                    location = "Pacific Garden",
                    points = 20000,
                    type = "Electronics",
                    assetFileName = "tripod.png"
                )
            )
        }
    }

    private var activeItems: List<ExploreItem> = fallbackItems

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExploreBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ApiClient.loadToken(this)

        setupListeners()
        updateFilterLabels()
        renderFilteredItems()
        fetchItemsFromApi()
    }

    private fun setupListeners() {
        binding.etExploreSearch.doAfterTextChanged { text ->
            currentQuery = text?.toString().orEmpty().trim().lowercase()
            searchJob?.cancel()
            searchJob = lifecycleScope.launch {
                delay(250)
                fetchItemsFromApi()
            }
        }

        binding.btnFilterType.setOnClickListener {
            val options = arrayOf("All types", "Academic", "Electronics", "Kitchen", "Utensils")
            showChoiceDialog("Filter by item type", options, selectedType) { chosen ->
                selectedType = chosen
                updateFilterLabels()
                fetchItemsFromApi()
            }
        }

        binding.btnFilterLocation.setOnClickListener {
            val options = arrayOf("All locations", "Binus Alsut", "Pacific Garden")
            showChoiceDialog("Filter by location", options, selectedLocation) { chosen ->
                selectedLocation = chosen
                updateFilterLabels()
                renderFilteredItems()
            }
        }

        binding.btnFilterPrice.setOnClickListener {
            val options = arrayOf("Any price", "Under 20k", "20k and up")
            showChoiceDialog("Filter by price", options, selectedPrice) { chosen ->
                selectedPrice = chosen
                updateFilterLabels()
                renderFilteredItems()
            }
        }

        binding.tvClearFilters.setOnClickListener {
            currentQuery = ""
            selectedType = "All types"
            selectedLocation = "All locations"
            selectedPrice = "Any price"
            binding.etExploreSearch.setText("")
            updateFilterLabels()
            fetchItemsFromApi()
        }

        BottomNavHelper.setup(
            activity = this,
            navBinding = binding.bottomNavExplore,
            activeTab = NavTab.EXPLORE,
            onExploreSamePage = {
                binding.etExploreSearch.requestFocus()
            }
        )
    }

    private fun fetchItemsFromApi() {
        lifecycleScope.launch {
            try {
                val res = ApiClient.api.getItems(
                    q = currentQuery.ifBlank { null },
                    category = if (selectedType == "All types") null else selectedType
                )
                val data = res.data
                if (res.success && data != null) {
                    activeItems = data.map { dto ->
                        val asset = when {
                            dto.name.contains("chopper", ignoreCase = true) -> "chopper.png"
                            dto.name.contains("tripod", ignoreCase = true) -> "tripod.png"
                            else -> "calculator.png"
                        }
                        ExploreItem(
                            id = dto.id,
                            name = dto.name,
                            owner = dto.ownerId?.let { "User #$it" } ?: "Campus Owner",
                            location = dto.location ?: "Campus",
                            points = dto.points,
                            type = dto.category ?: "Other",
                            description = dto.description.orEmpty(),
                            assetFileName = asset
                        )
                    }
                }
            } catch (_: Exception) {
                activeItems = fallbackItems
            }
            renderFilteredItems()
        }
    }

    private fun showChoiceDialog(
        title: String,
        options: Array<String>,
        currentValue: String,
        onSelected: (String) -> Unit
    ) {
        val checkedIndex = options.indexOf(currentValue).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(options, checkedIndex) { dialog, which ->
                onSelected(options[which])
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateFilterLabels() {
        binding.btnFilterType.text = if (selectedType == "All types") "Types  ⌄" else "$selectedType  ⌄"
        binding.btnFilterLocation.text = if (selectedLocation == "All locations") "Location  ⌄" else "$selectedLocation  ⌄"
        binding.btnFilterPrice.text = if (selectedPrice == "Any price") "Price  ⌄" else "$selectedPrice  ⌄"
    }

    private fun renderFilteredItems() {
        val filtered = activeItems.filter { item ->
            val matchesQuery = currentQuery.isEmpty() ||
                    "${item.name} ${item.owner} ${item.location}".lowercase().contains(currentQuery)
            val matchesType = selectedType == "All types" || item.type.equals(selectedType, ignoreCase = true)
            val matchesLocation = selectedLocation == "All locations" || item.location.equals(selectedLocation, ignoreCase = true)
            val matchesPrice = when (selectedPrice) {
                "Under 20k" -> item.points < 20000
                "20k and up" -> item.points >= 20000
                else -> true
            }
            matchesQuery && matchesType && matchesLocation && matchesPrice
        }

        binding.containerExploreItems.removeAllViews()

        if (filtered.isEmpty()) {
            binding.containerExploreItems.visibility = View.GONE
            binding.layoutEmptyExplore.visibility = View.VISIBLE
            return
        }

        binding.containerExploreItems.visibility = View.VISIBLE
        binding.layoutEmptyExplore.visibility = View.GONE

        val formatter = NumberFormat.getIntegerInstance(Locale.US)

        filtered.forEach { item ->
            val cardBinding = ItemExploreCardBinding.inflate(
                layoutInflater,
                binding.containerExploreItems,
                false
            )
            cardBinding.tvExploreItemName.text = item.name
            cardBinding.tvExploreItemMeta.text = "${item.owner} - ${item.location}"
            cardBinding.tvExploreItemPoints.text = "${formatter.format(item.points)} pts"
            cardBinding.ivExploreItem.contentDescription = item.name
            loadAssetIntoView(item.assetFileName, cardBinding.ivExploreItem)

            cardBinding.root.setOnClickListener {
                startActivity(
                    ItemDetailPage.newIntent(
                        context = this,
                        itemId = item.id,
                        title = item.name,
                        category = item.type,
                        points = item.points,
                        location = item.location,
                        owner = item.owner,
                        description = item.description,
                        assetFileName = item.assetFileName
                    )
                )
            }

            binding.containerExploreItems.addView(cardBinding.root)
        }
    }

    private fun loadAssetIntoView(fileName: String, targetView: ImageView) {
        val bitmap = bitmapCache.getOrPut(fileName) {
            try {
                assets.open(fileName).use { inputStream ->
                    BitmapFactory.decodeStream(inputStream)
                }
            } catch (_: Exception) {
                null
            }
        }

        if (bitmap != null) {
            targetView.setImageBitmap(bitmap)
        }
    }
}