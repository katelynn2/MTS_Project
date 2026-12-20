package com.example.pinjambang

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.CreateBorrowRequest
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityBorrowRequestBinding
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class BorrowRequestPage : AppCompatActivity() {

    private lateinit var binding: ActivityBorrowRequestBinding
    private lateinit var borrowCal: Calendar
    private lateinit var returnCal: Calendar

    private val displayFormatter = SimpleDateFormat("d MMMM yyyy", Locale.ENGLISH)
    private val isoFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBorrowRequestBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ApiClient.loadToken(this)

        val itemId = intent.getIntExtra(EXTRA_ITEM_ID, 1)
        val itemTitle = intent.getStringExtra(EXTRA_TITLE) ?: "Scientific Calculator Joyko"
        val points = intent.getIntExtra(EXTRA_POINTS, 25000)
        val assetFileName = intent.getStringExtra(EXTRA_ASSET_FILE) ?: "calculator.png"

        borrowCal = parseInitialCalendar(intent.getStringExtra(EXTRA_INITIAL_BORROW))
            ?: createCalendar(2026, Calendar.NOVEMBER, 17)

        returnCal = parseInitialCalendar(intent.getStringExtra(EXTRA_INITIAL_RETURN))
            ?: (borrowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }

        if (returnCal.before(borrowCal)) {
            returnCal = (borrowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
        }

        binding.tvBorrowItemTitle.text = itemTitle
        loadAssetIntoView(assetFileName, binding.ivBorrowItemPhoto)
        renderDates()

        binding.btnBackBorrow.setOnClickListener {
            finish()
        }

        binding.cardBorrowDate.setOnClickListener {
            openDatePicker(initial = borrowCal) { picked ->
                borrowCal = picked
                if (returnCal.before(borrowCal)) {
                    returnCal = (borrowCal.clone() as Calendar).apply {
                        add(Calendar.DAY_OF_MONTH, 1)
                    }
                }
                binding.tvDateError.visibility = View.GONE
                renderDates()
            }
        }

        binding.cardReturnDate.setOnClickListener {
            openDatePicker(initial = returnCal, minCal = borrowCal) { picked ->
                returnCal = picked
                binding.tvDateError.visibility = View.GONE
                renderDates()
            }
        }

        binding.btnSendRequest.setOnClickListener {
            if (returnCal.before(borrowCal)) {
                binding.tvDateError.text = "Return date cannot be before the borrow date."
                binding.tvDateError.visibility = View.VISIBLE
                return@setOnClickListener
            }

            val note = binding.etBorrowNote.text?.toString()?.trim().orEmpty()
            binding.tvDateError.visibility = View.GONE

            val borrowIso = isoFormatter.format(borrowCal.time)
            val returnIso = isoFormatter.format(returnCal.time)
            val borrowText = displayFormatter.format(borrowCal.time)
            val returnText = displayFormatter.format(returnCal.time)

            binding.btnSendRequest.isEnabled = false

            lifecycleScope.launch {
                try {
                    val req = CreateBorrowRequest(
                        itemId = itemId,
                        borrowDate = borrowIso,
                        returnDate = returnIso,
                        points = points,
                        note = note
                    )
                    val res = ApiClient.api.createBorrowTransaction(req)
                    if (res.success) {
                        Toast.makeText(
                            this@BorrowRequestPage,
                            "Request sent for $itemTitle ($points pts): $borrowText → $returnText",
                            Toast.LENGTH_LONG
                        ).show()
                        finish()
                    } else {
                        Toast.makeText(
                            this@BorrowRequestPage,
                            res.message ?: "Failed to send borrow request.",
                            Toast.LENGTH_LONG
                        ).show()
                        binding.btnSendRequest.isEnabled = true
                    }
                } catch (_: Exception) {
                    Toast.makeText(
                        this@BorrowRequestPage,
                        "Network error while sending request.",
                        Toast.LENGTH_LONG
                    ).show()
                    binding.btnSendRequest.isEnabled = true
                }
            }
        }
    }

    private fun openDatePicker(
        initial: Calendar,
        minCal: Calendar? = null,
        onSelected: (Calendar) -> Unit
    ) {
        val dialog = DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                onSelected(createCalendar(year, month, dayOfMonth))
            },
            initial.get(Calendar.YEAR),
            initial.get(Calendar.MONTH),
            initial.get(Calendar.DAY_OF_MONTH)
        )
        if (minCal != null) {
            dialog.datePicker.minDate = minCal.timeInMillis
        }
        dialog.show()
    }

    private fun createCalendar(year: Int, month: Int, dayOfMonth: Int): Calendar {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    private fun parseInitialCalendar(isoDate: String?): Calendar? {
        if (isoDate.isNullOrBlank()) return null
        return try {
            val parsed = isoFormatter.parse(isoDate) ?: return null
            Calendar.getInstance().apply { time = parsed }
        } catch (_: Exception) {
            null
        }
    }

    private fun renderDates() {
        binding.tvBorrowDateValue.text = displayFormatter.format(borrowCal.time)
        binding.tvReturnDateValue.text = displayFormatter.format(returnCal.time)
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
            // Keep background placeholder if asset is unavailable
        }
    }

    companion object {
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_POINTS = "extra_points"
        const val EXTRA_ASSET_FILE = "extra_asset_file"
        const val EXTRA_INITIAL_BORROW = "extra_initial_borrow"
        const val EXTRA_INITIAL_RETURN = "extra_initial_return"

        fun newIntent(
            context: Context,
            itemId: Int = 1,
            title: String,
            points: Int,
            assetFileName: String,
            initialBorrowIso: String = "2026-11-17",
            initialReturnIso: String = "2026-11-18"
        ): Intent {
            return Intent(context, BorrowRequestPage::class.java).apply {
                putExtra(EXTRA_ITEM_ID, itemId)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_POINTS, points)
                putExtra(EXTRA_ASSET_FILE, assetFileName)
                putExtra(EXTRA_INITIAL_BORROW, initialBorrowIso)
                putExtra(EXTRA_INITIAL_RETURN, initialReturnIso)
            }
        }
    }
}