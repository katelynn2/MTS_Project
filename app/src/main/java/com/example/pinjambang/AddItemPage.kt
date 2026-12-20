package com.example.pinjambang

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Spinner
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.CreateItemRequest
import com.example.pinjambang.data.model.ItemDto
import com.example.pinjambang.data.model.UpdateItemRequest
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityAddItemBinding
import com.example.pinjambang.ui.Categories
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.loadItemImage
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Add a new item, or edit one when started with [EXTRA_EDIT_ITEM_ID]. */
class AddItemPage : AppCompatActivity() {

    private lateinit var binding: ActivityAddItemBinding
    private var selectedPhotoUri: Uri? = null
    private var editItem: ItemDto? = null
    private val editItemId: Int by lazy { intent.getIntExtra(EXTRA_EDIT_ITEM_ID, -1) }
    private val isEdit get() = editItemId >= 0

    private val conditions = listOf("Like new", "Good", "Fair", "Worn")

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedPhotoUri = uri
            showPreview { setImageURI(uri) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddItemBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.spinnerCategory.setOptions(Categories.names)
        binding.spinnerCondition.setOptions(conditions)
        binding.spinnerCondition.setSelection(conditions.indexOf("Good"))

        binding.btnBackAddItem.setOnClickListener { finish() }
        binding.boxUploadPhoto.setOnClickListener { pickImageLauncher.launch("image/*") }
        binding.btnSubmitAddItem.setOnClickListener { submit() }

        if (isEdit) {
            binding.tvAddItemHeaderTitle.text = "Edit Item"
            binding.btnSubmitAddItem.text = "Save Changes"
            loadForEdit()
        }
    }

    private fun Spinner.setOptions(options: List<String>) {
        adapter = ArrayAdapter(this@AddItemPage, android.R.layout.simple_spinner_item, options).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
    }

    private fun showPreview(load: android.widget.ImageView.() -> Unit) {
        binding.ivItemPreview.load()
        binding.ivItemPreview.visibility = View.VISIBLE
        binding.layoutUploadPlaceholder.visibility = View.GONE
        binding.tvChangePhotoOverlay.visibility = View.VISIBLE
    }

    private fun loadForEdit() {
        binding.btnSubmitAddItem.isEnabled = false
        lifecycleScope.launch {
            try {
                val res = ApiClient.api.getItemDetail(editItemId)
                val item = res.data
                if (!res.success || item == null) {
                    toast(res.message ?: "Item not found")
                    finish()
                    return@launch
                }
                editItem = item
                binding.etItemName.setText(item.name)
                binding.etDescription.setText(item.description.orEmpty())
                binding.etPoints.setText(item.points.toString())
                binding.etLocation.setText(item.location.orEmpty())
                Categories.names.indexOfFirst { it.equals(item.category, true) }
                    .takeIf { it >= 0 }?.let { binding.spinnerCategory.setSelection(it) }
                conditions.indexOfFirst { it.equals(item.condition, true) }
                    .takeIf { it >= 0 }?.let { binding.spinnerCondition.setSelection(it) }
                if (item.imageUrl != null) showPreview { loadItemImage(item.imageUrl, item.category) }
                binding.btnSubmitAddItem.isEnabled = true
            } catch (_: Exception) {
                toast(NETWORK_ERROR)
                finish()
            }
        }
    }

    private fun submit() {
        val name = binding.etItemName.text?.toString()?.trim().orEmpty()
        val category = binding.spinnerCategory.selectedItem?.toString().orEmpty()
        val condition = binding.spinnerCondition.selectedItem?.toString().orEmpty()
        val description = binding.etDescription.text?.toString()?.trim().orEmpty()
        val location = binding.etLocation.text?.toString()?.trim().orEmpty()
        val points = binding.etPoints.text?.toString()?.trim()?.toIntOrNull()

        when {
            name.isEmpty() -> return fieldError(binding.etItemName, "Enter an item name.")
            location.isEmpty() -> return fieldError(binding.etLocation, "Where can people pick it up?")
            points == null || points < 1 -> return fieldError(binding.etPoints, "Enter points (1 or more).")
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                // Upload the new photo first, if one was picked.
                var imageUrl: String? = editItem?.imageUrl
                selectedPhotoUri?.let { uri ->
                    val bytes = withContext(Dispatchers.IO) { compressPhoto(uri) }
                    if (bytes == null) {
                        toast("Could not read that photo. Try another one.")
                        setLoading(false)
                        return@launch
                    }
                    val upload = ApiClient.api.uploadImage(bytes, "image/jpeg")
                    if (!upload.success || upload.data == null) {
                        toast(upload.message ?: "Photo upload failed.")
                        setLoading(false)
                        return@launch
                    }
                    imageUrl = upload.data.url
                }

                val res = if (isEdit) {
                    ApiClient.api.updateItem(
                        editItemId,
                        UpdateItemRequest(
                            name = name,
                            category = category,
                            description = description,
                            condition = condition,
                            imageUrl = imageUrl,
                            points = points,
                            location = location
                        )
                    )
                } else {
                    ApiClient.api.createItem(
                        CreateItemRequest(
                            name = name,
                            category = category,
                            description = description,
                            condition = condition,
                            points = points!!,
                            location = location,
                            imageUrl = imageUrl
                        )
                    )
                }

                if (!res.success) {
                    toast(res.message ?: "Failed to save item.", long = true)
                    setLoading(false)
                    return@launch
                }
                toast(if (isEdit) "Changes saved." else "$name is now listed.")
                setResult(Activity.RESULT_OK)
                finish()
            } catch (_: Exception) {
                toast(NETWORK_ERROR)
                setLoading(false)
            }
        }
    }

    /** Scales the photo to at most 1280 px and encodes JPEG, keeping uploads well under 5 MB. */
    private fun compressPhoto(uri: Uri): ByteArray? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1280) sample *= 2
        val bitmap = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val scale = minOf(1f, 1280f / maxOf(bitmap.width, bitmap.height))
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
        } else bitmap
        ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            out.toByteArray()
        }
    }.getOrNull()

    private fun fieldError(field: android.widget.EditText, message: String) {
        field.error = message
        field.requestFocus()
    }

    private fun setLoading(loading: Boolean) {
        binding.btnSubmitAddItem.isEnabled = !loading
        binding.btnSubmitAddItem.text = when {
            loading -> "Saving..."
            isEdit -> "Save Changes"
            else -> "Add Item"
        }
    }

    companion object {
        const val EXTRA_EDIT_ITEM_ID = "extra_edit_item_id"

        fun editIntent(context: Context, itemId: Int): Intent =
            Intent(context, AddItemPage::class.java).putExtra(EXTRA_EDIT_ITEM_ID, itemId)
    }
}
