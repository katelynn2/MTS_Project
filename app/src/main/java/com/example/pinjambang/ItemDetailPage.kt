package com.example.pinjambang

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.ItemDto
import com.example.pinjambang.data.model.ItemStatus
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityItemDetailBinding
import com.example.pinjambang.ui.Format
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.loadItemImage
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

class ItemDetailPage : AppCompatActivity() {

    private lateinit var binding: ActivityItemDetailBinding
    private var itemId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityItemDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        itemId = intent.getIntExtra(EXTRA_ITEM_ID, -1)
        if (itemId < 0) {
            finish()
            return
        }

        binding.btnBackDetail.setOnClickListener { finish() }
        // Empty until the backend answers, so stale sample text never shows.
        listOf(
            binding.tvDetailTitle, binding.tvDetailCategory, binding.tvDetailPoints,
            binding.tvDetailLocation, binding.tvOwnerName, binding.tvOwnerRole, binding.tvDetailDescription
        ).forEach { it.text = "" }
        setButton("Loading...", enabled = false)
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            try {
                val meDeferred = async { runCatching { ApiClient.api.getMe() }.getOrNull() }
                val res = ApiClient.api.getItemDetail(itemId)
                val item = res.data
                if (!res.success || item == null) {
                    toast(res.message ?: "Item not found")
                    finish()
                    return@launch
                }
                val me = meDeferred.await()?.data
                bind(item, myId = me?.id, myPoints = me?.wallet?.availablePoints)
            } catch (_: Exception) {
                toast(NETWORK_ERROR)
                setButton("Retry", enabled = true) { load() }
            }
        }
    }

    private fun bind(item: ItemDto, myId: Int?, myPoints: Int?) {
        binding.tvDetailTitle.text = item.name
        binding.tvDetailCategory.text = item.category ?: "Other"
        binding.tvDetailPoints.text = Format.points(item.points)
        binding.tvDetailLocation.text = item.location ?: "-"
        binding.tvOwnerName.text = item.ownerLabel
        binding.tvOwnerRole.text = "Condition: ${item.condition ?: "-"}"
        binding.tvDetailDescription.text = item.description?.takeIf { it.isNotBlank() } ?: "No description."
        binding.ivDetailPhoto.loadItemImage(item.imageUrl, item.category)

        when {
            item.ownerId == myId ->
                setButton("This is your item", enabled = false)
            item.status == ItemStatus.BORROWED ->
                setButton("Currently borrowed", enabled = false)
            item.status != ItemStatus.AVAILABLE ->
                setButton("Not available right now", enabled = false)
            myPoints != null && myPoints < item.points ->
                setButton("Not enough points", enabled = false)
            else -> setButton("Request Borrow", enabled = true) {
                startActivity(
                    BorrowRequestPage.newIntent(
                        context = this,
                        itemId = item.id,
                        title = item.name,
                        points = item.points,
                        imageUrl = item.imageUrl,
                        category = item.category
                    )
                )
            }
        }
    }

    private fun setButton(text: String, enabled: Boolean, onClick: (() -> Unit)? = null) {
        binding.btnRequestBorrow.text = text
        binding.btnRequestBorrow.isEnabled = enabled
        binding.btnRequestBorrow.alpha = if (enabled) 1f else 0.5f
        binding.btnRequestBorrow.setOnClickListener(onClick?.let { { _: View -> it() } })
    }

    companion object {
        const val EXTRA_ITEM_ID = "extra_item_id"

        fun newIntent(context: Context, itemId: Int): Intent =
            Intent(context, ItemDetailPage::class.java).putExtra(EXTRA_ITEM_ID, itemId)
    }
}
