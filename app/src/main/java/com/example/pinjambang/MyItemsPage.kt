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
import kotlinx.coroutines.launch

class MyItemsPage : AppCompatActivity() {

    private lateinit var binding: ActivityMyItemsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMyItemsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        BottomNavHelper.setup(this, binding.bottomNavInclude, NavTab.MY_ITEMS)
        binding.btnAddItem.setOnClickListener {
            startActivity(Intent(this, AddItemPage::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        fetchMyItems()
    }

    private fun fetchMyItems() {
        lifecycleScope.launch {
            try {
                val res = ApiClient.api.getMyItems()
                if (res.success) render(res.data.orEmpty())
                else toast(res.message ?: "Failed to load your items")
            } catch (_: Exception) {
                toast(NETWORK_ERROR)
            }
        }
    }

    private fun render(items: List<ItemDto>) {
        binding.containerMyItems.removeAllViews()
        binding.tvEmptyMyItems.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE

        for (item in items) {
            val card = ItemMyItemCardBinding.inflate(layoutInflater, binding.containerMyItems, false)
            card.tvMyItemName.text = item.name
            card.tvMyItemPoints.text = Format.points(item.points)
            card.ivMyItemPhoto.loadItemImage(item.imageUrl, item.category)

            val (label, bg, color) = when (item.status) {
                ItemStatus.BORROWED -> Triple("Borrowed", R.drawable.bg_status_borrowed, "#003C6C")
                ItemStatus.UNAVAILABLE -> Triple("Hidden", R.drawable.bg_status_borrowed, "#685C51")
                else -> Triple("Available", R.drawable.bg_status_available, "#006C07")
            }
            card.tvMyItemStatus.text = label
            card.tvMyItemStatus.setBackgroundResource(bg)
            card.tvMyItemStatus.setTextColor(Color.parseColor(color))

            card.root.setOnClickListener { startActivity(ItemDetailPage.newIntent(this, item.id)) }
            card.btnItemMenu.setOnClickListener { anchor -> showItemMenu(anchor, item) }
            binding.containerMyItems.addView(card.root)
        }
    }

    private fun showItemMenu(anchor: View, item: ItemDto) {
        val borrowed = item.status == ItemStatus.BORROWED
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, MENU_EDIT, 0, "Edit item")
        if (!borrowed) {
            // Hidden items do not show up in Explore and cannot be requested.
            val hidden = item.status == ItemStatus.UNAVAILABLE
            popup.menu.add(0, MENU_TOGGLE, 1, if (hidden) "Show in Explore" else "Hide from Explore")
        }
        popup.menu.add(0, MENU_REMOVE, 2, "Remove item")

        popup.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                MENU_EDIT -> {
                    if (borrowed) toast("You can edit it after it is returned.")
                    else startActivity(AddItemPage.editIntent(this, item.id))
                }
                MENU_TOGGLE -> {
                    val newStatus = if (item.status == ItemStatus.UNAVAILABLE) ItemStatus.AVAILABLE else ItemStatus.UNAVAILABLE
                    runItemAction(if (newStatus == ItemStatus.AVAILABLE) "${item.name} is visible again." else "${item.name} is hidden.") {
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
            .setMessage("${item.name} will be removed from your listings.")
            .setNegativeButton("Back", null)
            .setPositiveButton("Remove") { _, _ ->
                runItemAction("${item.name} removed.") { ApiClient.api.deleteItem(item.id) }
            }
            .show()
    }

    /** Runs an item change on the backend, then reloads the list. */
    private fun runItemAction(successMessage: String, action: suspend () -> ApiResponse<*>) {
        lifecycleScope.launch {
            try {
                val res = action()
                toast(if (res.success) successMessage else res.message ?: "Action failed.", long = !res.success)
            } catch (_: Exception) {
                toast(NETWORK_ERROR)
            }
            fetchMyItems()
        }
    }


    companion object {
        private const val MENU_EDIT = 1
        private const val MENU_TOGGLE = 2
        private const val MENU_REMOVE = 3
    }
}
