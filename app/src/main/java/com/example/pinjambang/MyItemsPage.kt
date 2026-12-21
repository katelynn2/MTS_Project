
package com.example.pinjambang

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.ApiResponse
import com.example.pinjambang.data.model.ItemDto
import com.example.pinjambang.data.model.ItemStatus
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityMyItemsBinding
import com.example.pinjambang.databinding.ItemMyItemCardBinding
import com.example.pinjambang.ui.Format
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.loadItemImage
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MyItemsPage : AppCompatActivity() {

    private lateinit var binding: ActivityMyItemsBinding
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMyItemsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        BottomNavHelper.setup(
            this,
            binding.bottomNavInclude,
            NavTab.MY_ITEMS
        )

        binding.btnAddItem.setOnClickListener {
            startActivity(
                Intent(this, AddItemPage::class.java)
            )
        }

        binding.swipeMyItems.setColorSchemeResources(
            R.color.brand_orange
        )

        binding.swipeMyItems.setOnRefreshListener {
            fetchMyItems()
        }
    }

    override fun onResume() {
        super.onResume()
        fetchMyItems()
    }

    private fun fetchMyItems() {
        if (busy) return

        busy = true
        binding.tvMyItemsCount.text = "Loading your items..."

        lifecycleScope.launch {
            try {
                val response = ApiClient.api.getMyItems()

                if (response.success) {
                    render(response.data.orEmpty())
                } else {
                    toast(
                        response.message ?: "Failed to load your items"
                    )
                    binding.tvMyItemsCount.text = "Unable to load items"
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(NETWORK_ERROR)
                binding.tvMyItemsCount.text = "Unable to load items"
            } finally {
                busy = false
                binding.swipeMyItems.isRefreshing = false
            }
        }
    }

    private fun render(items: List<ItemDto>) {
        binding.containerMyItems.removeAllViews()

        binding.tvMyItemsCount.text = when (items.size) {
            0 -> "No items listed"
            1 -> "1 item listed"
            else -> "${items.size} items listed"
        }

        binding.tvEmptyMyItems.visibility =
            if (items.isEmpty()) View.VISIBLE else View.GONE

        items.forEach { item ->
            val card = ItemMyItemCardBinding.inflate(
                layoutInflater,
                binding.containerMyItems,
                false
            )

            card.tvMyItemName.text = item.name
            card.tvMyItemPoints.text = Format.points(item.points)

            card.tvMyItemLocation.text =
                item.location?.takeIf { it.isNotBlank() }
                    ?: "Pickup location not set"

            card.ivMyItemPhoto.contentDescription = item.name

            card.ivMyItemPhoto.loadItemImage(
                item.imageUrl,
                item.category
            )

            applyStatus(card, item.status)

            card.root.setOnClickListener {
                startActivity(
                    ItemDetailPage.newIntent(this, item.id)
                )
            }

            card.btnItemMenu.setOnClickListener {
                showItemMenu(it, item)
            }

            binding.containerMyItems.addView(card.root)
        }
    }

    private fun applyStatus(
        card: ItemMyItemCardBinding,
        status: String
    ) {
        val (label, background, textColor) = when (status) {
            ItemStatus.AVAILABLE -> Triple(
                "Available",
                R.drawable.bg_status_available,
                "#23865A"
            )

            ItemStatus.BORROWED -> Triple(
                "Borrowed",
                R.drawable.bg_status_borrowed,
                "#477CA8"
            )

            ItemStatus.UNAVAILABLE -> Triple(
                "Hidden",
                R.drawable.bg_status_hidden,
                "#817970"
            )

            "ARCHIVED" -> Triple(
                "Archived",
                R.drawable.bg_status_archived,
                "#817970"
            )

            else -> Triple(
                status.lowercase()
                    .replaceFirstChar { it.uppercase() },
                R.drawable.bg_status_hidden,
                "#817970"
            )
        }

        card.tvMyItemStatus.text = label
        card.tvMyItemStatus.setBackgroundResource(background)
        card.tvMyItemStatus.setTextColor(Color.parseColor(textColor))
    }

    private fun showItemMenu(
        anchor: View,
        item: ItemDto
    ) {
        val popup = PopupMenu(this, anchor)

        if (item.status == ItemStatus.BORROWED) {
            popup.menu.add(0, MENU_VIEW, 0, "View details")
        } else if (item.status == ItemStatus.AVAILABLE ||
            item.status == ItemStatus.UNAVAILABLE
        ) {
            popup.menu.add(0, MENU_EDIT, 0, "Edit item")

            val hidden = item.status == ItemStatus.UNAVAILABLE

            popup.menu.add(
                0,
                MENU_TOGGLE,
                1,
                if (hidden) "Show in Explore" else "Hide from Explore"
            )

            popup.menu.add(0, MENU_REMOVE, 2, "Remove item")
        } else {
            popup.menu.add(0, MENU_VIEW, 0, "View details")
        }

        popup.setOnMenuItemClickListener { selected ->
            when (selected.itemId) {
                MENU_VIEW -> {
                    startActivity(
                        ItemDetailPage.newIntent(this, item.id)
                    )
                }

                MENU_EDIT -> {
                    startActivity(
                        AddItemPage.editIntent(this, item.id)
                    )
                }

                MENU_TOGGLE -> {
                    val newStatus =
                        if (item.status == ItemStatus.UNAVAILABLE) {
                            ItemStatus.AVAILABLE
                        } else {
                            ItemStatus.UNAVAILABLE
                        }

                    val message =
                        if (newStatus == ItemStatus.AVAILABLE) {
                            "${item.name} is visible again."
                        } else {
                            "${item.name} is now hidden."
                        }

                    runItemAction(message) {
                        ApiClient.api.setItemStatus(item.id, newStatus)
                    }
                }

                MENU_REMOVE -> confirmRemove(item)
            }

            true
        }

        popup.show()
    }

    private fun confirmRemove(item: ItemDto) {
        AlertDialog.Builder(this)
            .setTitle("Remove item?")
            .setMessage(
                "${item.name} will be removed from your listings. " +
                        "Items with borrowing history will be archived."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Remove") { _, _ ->
                runItemAction("${item.name} has been removed.") {
                    ApiClient.api.deleteItem(item.id)
                }
            }
            .show()
    }

    private fun runItemAction(
        successMessage: String,
        action: suspend () -> ApiResponse<*>
    ) {
        if (busy) return

        busy = true
        binding.swipeMyItems.isRefreshing = true

        lifecycleScope.launch {
            try {
                val response = action()

                if (response.success) {
                    toast(successMessage)
                } else {
                    toast(
                        response.message ?: "Action failed.",
                        long = true
                    )
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(NETWORK_ERROR)
            } finally {
                busy = false
                binding.swipeMyItems.isRefreshing = false
                fetchMyItems()
            }
        }
    }

    companion object {
        private const val MENU_VIEW = 0
        private const val MENU_EDIT = 1
        private const val MENU_TOGGLE = 2
        private const val MENU_REMOVE = 3
    }
}
