package com.example.pinjambang

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.CreateItemRequest
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityAddItemBinding
import kotlinx.coroutines.launch

class AddItemPage : AppCompatActivity() {

    private lateinit var binding: ActivityAddItemBinding
    private var selectedPhotoUri: Uri? = null

    private val categories = arrayOf(
        "Academic",
        "Electronics",
        "Household",
        "Sports",
        "Other"
    )

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedPhotoUri = uri
            binding.ivItemPreview.setImageURI(uri)
            binding.ivItemPreview.visibility = View.VISIBLE
            binding.layoutUploadPlaceholder.visibility = View.GONE
            binding.tvChangePhotoOverlay.visibility = View.VISIBLE
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddItemBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            categories
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        binding.spinnerCategory.adapter = adapter

        binding.btnBackAddItem.setOnClickListener { finish() }
        binding.boxUploadPhoto.setOnClickListener { pickImageLauncher.launch("image/*") }
        binding.btnSubmitAddItem.setOnClickListener { submitItem() }
    }

    private fun submitItem() {
        val name = binding.etItemName.text?.toString()?.trim().orEmpty()
        val category = binding.spinnerCategory.selectedItem?.toString().orEmpty()
        val description = binding.etDescription.text?.toString()?.trim().orEmpty()
        val pointsText = binding.etPoints.text?.toString()?.trim().orEmpty()

        if (name.isEmpty()) {
            binding.etItemName.error = "Enter an item name."
            binding.etItemName.requestFocus()
            return
        }

        val points = pointsText.toIntOrNull()
        if (points == null || points < 0) {
            binding.etPoints.error = "Enter valid points."
            binding.etPoints.requestFocus()
            return
        }

        binding.btnSubmitAddItem.isEnabled = false

        lifecycleScope.launch {
            try {
                val request = CreateItemRequest(
                    name = name,
                    category = category,
                    description = description.ifBlank { name },
                    condition = "Good",
                    points = points,
                    location = "Campus"
                )
                val response = ApiClient.api.createItem(request)
                if (!response.success) {
                    Toast.makeText(
                        this@AddItemPage,
                        response.message ?: "Failed to add item.",
                        Toast.LENGTH_SHORT
                    ).show()
                    binding.btnSubmitAddItem.isEnabled = true
                    return@launch
                }

                val createdId = response.data?.id?.toString()
                val resultIntent = Intent().apply {
                    putExtra(EXTRA_ID, createdId)
                    putExtra(EXTRA_NAME, response.data?.name ?: name)
                    putExtra(EXTRA_CATEGORY, response.data?.category ?: category)
                    putExtra(EXTRA_DESCRIPTION, response.data?.description ?: description)
                    putExtra(EXTRA_POINTS, response.data?.points ?: points)
                    putExtra(EXTRA_PHOTO_URI, response.data?.imageUrl ?: selectedPhotoUri?.toString())
                }
                setResult(Activity.RESULT_OK, resultIntent)
                Toast.makeText(this@AddItemPage, "$name added.", Toast.LENGTH_SHORT).show()
                finish()
            } catch (_: Exception) {
                Toast.makeText(
                    this@AddItemPage,
                    "Network error. Check backend connection.",
                    Toast.LENGTH_SHORT
                ).show()
                binding.btnSubmitAddItem.isEnabled = true
            }
        }
    }

    companion object {
        const val EXTRA_ID = "extra_item_id"
        const val EXTRA_NAME = "extra_item_name"
        const val EXTRA_CATEGORY = "extra_item_category"
        const val EXTRA_DESCRIPTION = "extra_item_description"
        const val EXTRA_POINTS = "extra_item_points"
        const val EXTRA_PHOTO_URI = "extra_item_photo_uri"
    }
}