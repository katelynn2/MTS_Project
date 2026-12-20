package com.example.pinjambang

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityItemDetailBinding
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import android.content.Intent

class ItemDetailPage : AppCompatActivity() {

    private lateinit var binding: ActivityItemDetailBinding
    private val formatter = NumberFormat.getIntegerInstance(Locale.US)

    private var itemId: Int = 1
    private var currentTitle: String = "Scientific Calculator Joyko"
    private var currentPoints: Int = 25000
    private var currentAssetFileName: String = "calculator.png"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityItemDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ApiClient.loadToken(this)

        itemId = intent.getIntExtra(EXTRA_ITEM_ID, 1)
        currentTitle = intent.getStringExtra(EXTRA_TITLE) ?: "Scientific Calculator Joyko"
        val category = intent.getStringExtra(EXTRA_CATEGORY) ?: "Academic"
        currentPoints = intent.getIntExtra(EXTRA_POINTS, 25000)
        val location = intent.getStringExtra(EXTRA_LOCATION) ?: "Pacific Garden"
        val owner = intent.getStringExtra(EXTRA_OWNER) ?: "Andi"
        val ownerRole = intent.getStringExtra(EXTRA_OWNER_ROLE) ?: "BINUS Student"
        val description = intent.getStringExtra(EXTRA_DESCRIPTION)
            ?: "lorem ipsum dolor sit amet consectetur adipiscing elit tempor dignissimos provident non officia nam ea sunt sint et molestias non non id maxime duis atque"
        currentAssetFileName = intent.getStringExtra(EXTRA_ASSET_FILE) ?: "calculator.png"
        val ownerAssetFileName = intent.getStringExtra(EXTRA_OWNER_ASSET)

        binding.tvDetailTitle.text = currentTitle
        binding.tvDetailCategory.text = category
        binding.tvDetailPoints.text = "${formatter.format(currentPoints)} pts"
        binding.tvDetailLocation.text = location
        binding.tvOwnerName.text = owner
        binding.tvOwnerRole.text = ownerRole
        binding.tvDetailDescription.text = description

        loadAssetIntoView(currentAssetFileName, binding.ivDetailPhoto)
        if (!ownerAssetFileName.isNullOrBlank()) {
            loadAssetIntoView(ownerAssetFileName, binding.ivOwnerAvatar)
        }

        binding.btnBackDetail.setOnClickListener {
            finish()
        }

        binding.btnRequestBorrow.setOnClickListener {
            startActivity(
                BorrowRequestPage.newIntent(
                    context = this,
                    itemId = itemId,
                    title = currentTitle,
                    points = currentPoints,
                    assetFileName = currentAssetFileName
                )
            )
        }

        fetchItemDetailFromApi()
    }

    private fun fetchItemDetailFromApi() {
        lifecycleScope.launch {
            try {
                val res = ApiClient.api.getItemDetail(itemId)
                val dto = res.data ?: return@launch
                if (!res.success) return@launch

                currentTitle = dto.name
                currentPoints = dto.points
                binding.tvDetailTitle.text = dto.name
                binding.tvDetailCategory.text = dto.category ?: binding.tvDetailCategory.text
                binding.tvDetailPoints.text = "${formatter.format(dto.points)} pts"
                binding.tvDetailLocation.text = dto.location ?: binding.tvDetailLocation.text
                if (!dto.description.isNullOrBlank()) {
                    binding.tvDetailDescription.text = dto.description
                }
                if (dto.ownerId != null) {
                    binding.tvOwnerName.text = "Owner #${dto.ownerId}"
                }
            } catch (_: Exception) {
                // Pertahankan data dari intent
            }
        }
    }

    private fun loadAssetIntoView(fileName: String, targetView: ImageView) {
        try {
            assets.open(fileName).use { inputStream ->
                val bitmap = BitmapFactory.decodeStream(inputStream)
                if (bitmap != null) {
                    targetView.setImageBitmap(bitmap)
                }
            }
        } catch (_: Exception) {
            // Keep fallback visual if asset is not found
        }
    }

    companion object {
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_CATEGORY = "extra_category"
        const val EXTRA_POINTS = "extra_points"
        const val EXTRA_LOCATION = "extra_location"
        const val EXTRA_OWNER = "extra_owner"
        const val EXTRA_OWNER_ROLE = "extra_owner_role"
        const val EXTRA_DESCRIPTION = "extra_description"
        const val EXTRA_ASSET_FILE = "extra_asset_file"
        const val EXTRA_OWNER_ASSET = "extra_owner_asset"

        fun newIntent(
            context: Context,
            itemId: Int = 1,
            title: String,
            category: String,
            points: Int,
            location: String,
            owner: String = "Andi",
            ownerRole: String = "BINUS Student",
            description: String,
            assetFileName: String,
            ownerAssetFileName: String? = null
        ): Intent {
            return Intent(context, ItemDetailPage::class.java).apply {
                putExtra(EXTRA_ITEM_ID, itemId)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_CATEGORY, category)
                putExtra(EXTRA_POINTS, points)
                putExtra(EXTRA_LOCATION, location)
                putExtra(EXTRA_OWNER, owner)
                putExtra(EXTRA_OWNER_ROLE, ownerRole)
                putExtra(EXTRA_DESCRIPTION, description)
                putExtra(EXTRA_ASSET_FILE, assetFileName)
                putExtra(EXTRA_OWNER_ASSET, ownerAssetFileName)
            }
        }
    }
}