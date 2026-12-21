
package com.example.pinjambang

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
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
    private var itemId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityItemDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        itemId = intent.getIntExtra(EXTRA_ITEM_ID, -1)

        if (itemId <= 0) {
            finish()
            return
        }

        binding.btnBackDetail.setOnClickListener {
            finish()
        }

        binding.btnRequestBorrow.apply {
            text = "Loading item..."
            isEnabled = false
            alpha = 0.55f
        }
    }

    override fun onResume() {
        super.onResume()
        loadItem()
    }

    private fun loadItem() {
        binding.btnRequestBorrow.apply {
            text = "Loading item..."
            isEnabled = false
            alpha = 0.55f
        }

        lifecycleScope.launch {
            try {
                val meDeferred = async {
                    runCatching {
                        ApiClient.api.getMe()
                    }.getOrNull()
                }

                val walletDeferred = async {
                    runCatching {
                        ApiClient.api.getWallet()
                    }.getOrNull()
                }

                val response = ApiClient.api.getItemDetail(itemId)
                val item = response.data

                if (!response.success || item == null) {
                    toast(response.message ?: "Item not found")
                    finish()
                    return@launch
                }

                val meResponse = meDeferred.await()
                val walletResponse = walletDeferred.await()

                val myId = meResponse
                    ?.takeIf { it.success }
                    ?.data
                    ?.id

                val spendablePoints = walletResponse
                    ?.takeIf { it.success }
                    ?.data
                    ?.spendablePoints

                bindItem(
                    item = item,
                    myId = myId,
                    myPoints = spendablePoints
                )

            } catch (e: Exception) {
                toast(NETWORK_ERROR)

                setButton(
                    text = "Retry",
                    enabled = true
                ) {
                    loadItem()
                }
            }
        }
    }

    private fun bindItem(
        item: ItemDto,
        myId: Int?,
        myPoints: Int?
    ) {
        binding.ivDetailPhoto.loadItemImage(
            item.imageUrl,
            item.category
        )

        binding.tvDetailCategory.text =
            item.category ?: "Other"

        binding.tvDetailTitle.text =
            item.name

        binding.tvDetailPoints.text =
            Format.points(item.points)

        binding.tvDetailLocation.text =
            item.location?.takeIf { it.isNotBlank() }
                ?: "Not specified"

        binding.tvOwnerName.text =
            item.owner?.name ?: "Item owner"

        binding.tvOwnerRole.text =
            item.condition?.let { "Condition: $it" }
                ?: "Listed item owner"

        binding.tvDetailDescription.text =
            item.description?.takeIf { it.isNotBlank() }
                ?: "No description provided."

        renderAvailability(item.status)

        when {
            myId == null -> {
                setButton(
                    "Unable to verify account",
                    enabled = false
                )
            }

            item.ownerId == myId -> {
                setButton(
                    "This is your item",
                    enabled = false
                )
            }

            item.status == ItemStatus.BORROWED -> {
                setButton(
                    "Currently borrowed",
                    enabled = false
                )
            }

            item.status != ItemStatus.AVAILABLE -> {
                setButton(
                    "Not available right now",
                    enabled = false
                )
            }

            myPoints != null && myPoints < item.points -> {
                setButton(
                    "Not enough points",
                    enabled = false
                )
            }

            else -> {
                setButton(
                    "Request Borrow",
                    enabled = true
                ) {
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
    }

    private fun renderAvailability(status: String) {
        val badge = binding.tvDetailAvailability

        when (status) {
            ItemStatus.AVAILABLE -> {
                badge.text = "Available"
                badge.setBackgroundResource(
                    R.drawable.bg_status_available
                )
                badge.setTextColor(
                    Color.parseColor("#218653")
                )
            }

            ItemStatus.BORROWED -> {
                badge.text = "Borrowed"
                badge.setBackgroundResource(
                    R.drawable.bg_status_borrowed
                )
                badge.setTextColor(
                    Color.parseColor("#345B92")
                )
            }

            else -> {
                badge.text = "Unavailable"
                badge.setBackgroundResource(
                    R.drawable.bg_status_unavailable
                )
                badge.setTextColor(
                    Color.parseColor("#6B6661")
                )
            }
        }
    }

    private fun setButton(
        text: String,
        enabled: Boolean,
        onClick: (() -> Unit)? = null
    ) {
        binding.btnRequestBorrow.apply {
            this.text = text
            isEnabled = enabled
            alpha = if (enabled) 1f else 0.55f

            setOnClickListener(
                if (enabled && onClick != null) {
                    View.OnClickListener {
                        onClick()
                    }
                } else {
                    null
                }
            )
        }
    }

    companion object {
        const val EXTRA_ITEM_ID = "extra_item_id"

        fun newIntent(
            context: Context,
            itemId: Int
        ): Intent {
            return Intent(
                context,
                ItemDetailPage::class.java
            ).putExtra(EXTRA_ITEM_ID, itemId)
        }
    }
}
