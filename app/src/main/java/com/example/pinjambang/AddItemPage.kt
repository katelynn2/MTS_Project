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
import android.widget.EditText
import android.widget.ImageView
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import android.graphics.Matrix
import android.media.ExifInterface

class AddItemPage : AppCompatActivity() {

    private lateinit var binding: ActivityAddItemBinding
    private var selectedPhotoUri: Uri? = null
    private var selectedPhotoBytes: ByteArray? = null
    private var editItem: ItemDto? = null
    private var loading = false

    private val editItemId: Int by lazy {
        intent.getIntExtra(EXTRA_EDIT_ITEM_ID, -1)
    }

    private val isEdit: Boolean
        get() = editItemId > 0

    private val conditions = listOf(
        "Like New",
        "Good",
        "Fair",
        "Worn"
    )

    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            uri?.let {
                selectedPhotoUri = it
                selectedPhotoBytes = null

                lifecycleScope.launch {
                    try {
                        val bytes = withContext(Dispatchers.IO) {
                            compressPhoto(it)
                        }

                        if (bytes == null) {
                            selectedPhotoUri = null
                            toast("Could not read the selected photo.")
                            return@launch
                        }

                        val bitmap = BitmapFactory.decodeByteArray(
                            bytes,
                            0,
                            bytes.size
                        )

                        if (bitmap == null) {
                            selectedPhotoUri = null
                            toast("Could not prepare the selected photo.")
                            return@launch
                        }

                        selectedPhotoBytes = bytes

                        showPreview {
                            setImageBitmap(bitmap)
                        }

                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        selectedPhotoUri = null
                        selectedPhotoBytes = null
                        toast("Could not prepare the selected photo.")
                    }
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityAddItemBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.spinnerCategory.setOptions(Categories.names)
        binding.spinnerCondition.setOptions(conditions)

        binding.spinnerCondition.setSelection(
            conditions.indexOf("Good")
        )

        binding.btnBackAddItem.setOnClickListener {
            finish()
        }

        binding.boxUploadPhoto.setOnClickListener {
            if (!loading) {
                pickImageLauncher.launch("image/*")
            }
        }

        binding.btnSubmitAddItem.setOnClickListener {
            if (!loading) submit()
        }

        if (isEdit) {
            binding.tvAddItemHeaderTitle.text = "Edit Item"
            binding.tvFormHeading.text = "Update your listing"
            binding.tvFormSubtitle.text = "Keep your item information up to date."
            setLoading(true)
            loadForEdit()
        }
    }

    private fun Spinner.setOptions(options: List<String>) {
        adapter = ArrayAdapter(
            this@AddItemPage,
            R.layout.item_spinner_selected,
            options
        ).apply {
            setDropDownViewResource(
                R.layout.item_spinner_dropdown
            )
        }
    }

    private fun showPreview(load: ImageView.() -> Unit) {
        binding.ivItemPreview.load()
        binding.ivItemPreview.visibility = View.VISIBLE
        binding.layoutUploadPlaceholder.visibility = View.GONE
        binding.tvChangePhotoOverlay.visibility = View.VISIBLE
    }

    private fun loadForEdit() {
        lifecycleScope.launch {
            try {
                val response = ApiClient.api.getItemDetail(editItemId)
                val item = response.data

                if (!response.success || item == null) {
                    toast(response.message ?: "Item not found")
                    finish()
                    return@launch
                }

                editItem = item

                binding.etItemName.setText(item.name)
                binding.etDescription.setText(item.description.orEmpty())
                binding.etPoints.setText(item.points.toString())
                binding.etLocation.setText(item.location.orEmpty())

                Categories.names.indexOfFirst {
                    it.equals(item.category, true)
                }.takeIf { it >= 0 }?.let {
                    binding.spinnerCategory.setSelection(it)
                }

                conditions.indexOfFirst {
                    it.equals(item.condition, true)
                }.takeIf { it >= 0 }?.let {
                    binding.spinnerCondition.setSelection(it)
                }

                item.imageUrl?.let { image ->
                    showPreview {
                        loadItemImage(image, item.category)
                    }
                }

                setLoading(false)

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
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
            name.isBlank() ->
                return fieldError(binding.etItemName, "Enter an item name.")

            category.isBlank() ->
                return toast("Please select an item category.")

            location.isBlank() ->
                return fieldError(binding.etLocation, "Enter a pickup location.")

            location.length > 150 ->
                return fieldError(binding.etLocation, "Maximum 150 characters.")

            points == null || points < 1 ->
                return fieldError(binding.etPoints, "Enter a valid points amount.")

            description.length > 1000 ->
                return fieldError(binding.etDescription, "Maximum 1000 characters.")
        }

        setLoading(true)

        lifecycleScope.launch {
            try {
                var imageUrl: String? = editItem?.imageUrl

                selectedPhotoUri?.let { uri ->
                    val bytes = selectedPhotoBytes
                        ?: withContext(Dispatchers.IO) {
                            compressPhoto(uri)
                        }

                    if (bytes == null) {
                        toast("Could not read the selected photo.")
                        setLoading(false)
                        return@launch
                    }

                    val upload = ApiClient.api.uploadImage(
                        bytes,
                        "image/jpeg"
                    )

                    if (!upload.success || upload.data == null) {
                        toast(upload.message ?: "Photo upload failed.")
                        setLoading(false)
                        return@launch
                    }

                    imageUrl = upload.data.url
                }

                val response = if (isEdit) {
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
                            points = points,
                            location = location,
                            imageUrl = imageUrl
                        )
                    )
                }

                if (!response.success) {
                    toast(
                        response.message ?: "Failed to save item.",
                        long = true
                    )
                    setLoading(false)
                    return@launch
                }

                toast(
                    if (isEdit) "Changes saved successfully."
                    else "$name has been added."
                )

                setResult(Activity.RESULT_OK)
                finish()

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(NETWORK_ERROR)
                setLoading(false)
            }
        }
    }

    private fun compressPhoto(uri: Uri): ByteArray? = runCatching {
        val orientation = runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }

        contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null
        }

        var sample = 1

        while (
            maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1280
        ) {
            sample *= 2
        }

        val bitmap = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(
                it,
                null,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                }
            )
        } ?: return null

        val oriented = applyExifOrientation(bitmap, orientation)

        val scale = minOf(
            1f,
            1280f / maxOf(oriented.width, oriented.height)
        )

        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                oriented,
                (oriented.width * scale).toInt(),
                (oriented.height * scale).toInt(),
                true
            )
        } else {
            oriented
        }

        ByteArrayOutputStream().use { output ->
            scaled.compress(
                Bitmap.CompressFormat.JPEG,
                85,
                output
            )
            output.toByteArray()
        }
    }.getOrNull()

    private fun applyExifOrientation(
        bitmap: Bitmap,
        orientation: Int
    ): Bitmap {
        val matrix = Matrix()

        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL ->
                matrix.setScale(-1f, 1f)

            ExifInterface.ORIENTATION_ROTATE_180 ->
                matrix.setRotate(180f)

            ExifInterface.ORIENTATION_FLIP_VERTICAL ->
                matrix.setScale(1f, -1f)

            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_ROTATE_90 ->
                matrix.setRotate(90f)

            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_ROTATE_270 ->
                matrix.setRotate(-90f)

            else -> return bitmap
        }

        return Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true
        )
    }

    private fun fieldError(
        field: EditText,
        message: String
    ) {
        field.error = message
        field.requestFocus()
    }

    private fun setLoading(value: Boolean) {
        loading = value
        binding.btnSubmitAddItem.isEnabled = !value
        binding.boxUploadPhoto.isEnabled = !value
        binding.btnSubmitAddItem.alpha = if (value) 0.6f else 1f

        binding.btnSubmitAddItem.text = when {
            value -> "Saving..."
            isEdit -> "Save Changes"
            else -> "Add Item"
        }
    }

    companion object {

        const val EXTRA_EDIT_ITEM_ID = "extra_edit_item_id"

        fun editIntent(
            context: Context,
            itemId: Int
        ): Intent {
            return Intent(
                context,
                AddItemPage::class.java
            ).putExtra(EXTRA_EDIT_ITEM_ID, itemId)
        }
    }
}
