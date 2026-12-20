package com.example.pinjambang

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityMyItemsBinding
import com.example.pinjambang.databinding.ItemMyItemCardBinding
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

class MyItemsPage : AppCompatActivity() {

    private lateinit var binding: ActivityMyItemsBinding
    private val formatter = NumberFormat.getIntegerInstance(Locale.US)

    data class MyItem(
        val id: String,
        var name: String,
        var points: Int,
        var category: String,
        var assetFileName: String? = null,
        var photoUri: String? = null,
        var status: String
    )

    private val items = mutableListOf<MyItem>()

    private val addItemLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            fetchMyItems()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMyItemsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        BottomNavHelper.setup(
            activity = this,
            navBinding = binding.bottomNavInclude,
            activeTab = NavTab.MY_ITEMS
        )

        binding.btnAddItem.setOnClickListener {
            addItemLauncher.launch(Intent(this, AddItemPage::class.java))
        }

        fetchMyItems()
    }

    private fun fetchMyItems() {
        lifecycleScope.launch {
            try {
                val response = ApiClient.api.getMyItems()
                val remoteItems = response.data.orEmpty()
                items.clear()
                items.addAll(
                    remoteItems.map { dto ->
                        MyItem(
                            id = dto.id.toString(),
                            name = dto.name,
                            points = dto.points,
                            category = dto.category ?: "Other",
                            photoUri = dto.imageUrl,
                            status = if (dto.status.equals("BORROWED", ignoreCase = true)) "Borrowed" else "Available"
                        )
                    }
                )
                renderItems()
            } catch (_: Exception) {
                renderItems()
                Toast.makeText(
                    this@MyItemsPage,
                    "Failed to load items from server.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun renderItems() {
        binding.containerMyItems.removeAllViews()

        if (items.isEmpty()) {
            binding.tvEmptyMyItems.visibility = View.VISIBLE
            return
        }
        binding.tvEmptyMyItems.visibility = View.GONE

        val inflater = LayoutInflater.from(this)
        for (item in items) {
            val cardBinding = ItemMyItemCardBinding.inflate(
                inflater,
                binding.containerMyItems,
                false
            )

            cardBinding.tvMyItemName.text = item.name
            cardBinding.tvMyItemPoints.text = formatPoints(item.points)
            loadItemPhoto(item, cardBinding.ivMyItemPhoto)

            val isAvailable = item.status == "Available"
            cardBinding.tvMyItemStatus.text = item.status
            cardBinding.tvMyItemStatus.setBackgroundResource(
                if (isAvailable) R.drawable.bg_status_available
                else R.drawable.bg_status_borrowed
            )
            cardBinding.tvMyItemStatus.setTextColor(
                Color.parseColor(if (isAvailable) "#006C07" else "#003C6C")
            )

            cardBinding.btnItemMenu.setOnClickListener { anchor ->
                showItemMenu(anchor, item)
            }

            binding.containerMyItems.addView(cardBinding.root)
        }
    }

    private fun showItemMenu(anchor: View, item: MyItem) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, 1, 0, "Edit item")
        val toggleLabel = if (item.status == "Available") "Mark borrowed" else "Mark available"
        popup.menu.add(0, 2, 1, toggleLabel)
        popup.menu.add(0, 3, 2, "Remove item")

        popup.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                1 -> {
                    Toast.makeText(this, "Editing ${item.name}...", Toast.LENGTH_SHORT).show()
                    true
                }
                2 -> {
                    item.status = if (item.status == "Available") "Borrowed" else "Available"
                    renderItems()
                    true
                }
                3 -> {
                    confirmRemove(item)
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun confirmRemove(item: MyItem) {
        AlertDialog.Builder(this)
            .setTitle("Remove item?")
            .setMessage("${item.name} will be removed from My Items.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Remove") { _, _ ->
                items.removeAll { it.id == item.id }
                renderItems()
            }
            .show()
    }

    private fun formatPoints(value: Int): CharSequence {
        val numberPart = formatter.format(value)
        val fullText = "$numberPart pts"
        return SpannableString(fullText).apply {
            setSpan(
                AbsoluteSizeSpan(14, true),
                numberPart.length + 1,
                fullText.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }

    private fun loadItemPhoto(item: MyItem, targetView: ImageView) {
        if (!item.photoUri.isNullOrBlank()) {
            try {
                targetView.setImageURI(Uri.parse(item.photoUri))
                return
            } catch (_: Exception) {
            }
        }
        val fileName = item.assetFileName ?: return
        try {
            assets.open(fileName).use { inputStream ->
                val bitmap = BitmapFactory.decodeStream(inputStream)
                if (bitmap != null) {
                    targetView.setImageBitmap(bitmap)
                }
            }
        } catch (_: Exception) {
        }
    }
}