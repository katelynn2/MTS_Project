package com.example.pinjambang

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.CreateBorrowRequest
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityBorrowRequestBinding
import com.example.pinjambang.ui.Format
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.loadItemImage
import com.example.pinjambang.ui.toast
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

        val itemId = intent.getIntExtra(EXTRA_ITEM_ID, -1)
        if (itemId < 0) {
            finish()
            return
        }
        val itemTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val points = intent.getIntExtra(EXTRA_POINTS, 0)

        // Default: borrow tomorrow, return the day after. The backend rejects past dates.
        borrowCal = today().apply { add(Calendar.DAY_OF_MONTH, 1) }
        returnCal = (borrowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
        savedInstanceState?.let { state ->
            parse(state.getString(STATE_BORROW))?.let { borrowCal = it }
            parse(state.getString(STATE_RETURN))?.let { returnCal = it }
        }

        binding.tvBorrowItemTitle.text = "$itemTitle\n${Format.points(points)}"
        binding.ivBorrowItemPhoto.loadItemImage(
            intent.getStringExtra(EXTRA_IMAGE_URL),
            intent.getStringExtra(EXTRA_CATEGORY)
        )
        binding.btnSendRequest.text = "Send Request (${Format.points(points)})"
        renderDates()

        binding.btnBackBorrow.setOnClickListener { finish() }

        binding.cardBorrowDate.setOnClickListener {
            openDatePicker(initial = borrowCal, minCal = today()) { picked ->
                borrowCal = picked
                if (returnCal.before(borrowCal)) {
                    returnCal = (borrowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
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

        binding.btnSendRequest.setOnClickListener { send(itemId, itemTitle, points) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::borrowCal.isInitialized) {
            outState.putString(STATE_BORROW, isoFormatter.format(borrowCal.time))
            outState.putString(STATE_RETURN, isoFormatter.format(returnCal.time))
        }
    }

    private fun send(itemId: Int, itemTitle: String, points: Int) {
        when {
            borrowCal.before(today()) -> return showDateError("Borrow date cannot be in the past.")
            returnCal.before(borrowCal) -> return showDateError("Return date cannot be before the borrow date.")
        }
        binding.tvDateError.visibility = View.GONE
        binding.btnSendRequest.isEnabled = false

        lifecycleScope.launch {
            try {
                val res = ApiClient.api.createBorrowTransaction(
                    CreateBorrowRequest(
                        itemId = itemId,
                        borrowDate = isoFormatter.format(borrowCal.time),
                        returnDate = isoFormatter.format(returnCal.time),
                        points = points,
                        note = binding.etBorrowNote.text?.toString()?.trim().orEmpty()
                    )
                )
                if (res.success) {
                    toast("Request sent for $itemTitle. ${Format.points(points)} are on hold until the owner answers.", long = true)
                    // Show the request in Activity > My requests; Back from there goes Home.
                    ActivityPage.openOnHome(this@BorrowRequestPage, ActivityPage.Tab.MINE)
                    return@launch
                }
                toast(res.message ?: "Failed to send the request.", long = true)
            } catch (_: Exception) {
                toast(NETWORK_ERROR, long = true)
            }
            binding.btnSendRequest.isEnabled = true
        }
    }

    private fun showDateError(message: String) {
        binding.tvDateError.text = message
        binding.tvDateError.visibility = View.VISIBLE
    }

    private fun openDatePicker(initial: Calendar, minCal: Calendar? = null, onSelected: (Calendar) -> Unit) {
        val dialog = DatePickerDialog(
            this,
            { _, year, month, dayOfMonth -> onSelected(createCalendar(year, month, dayOfMonth)) },
            initial.get(Calendar.YEAR),
            initial.get(Calendar.MONTH),
            initial.get(Calendar.DAY_OF_MONTH)
        )
        if (minCal != null) dialog.datePicker.minDate = minCal.timeInMillis
        dialog.show()
    }

    private fun today(): Calendar = Calendar.getInstance().run {
        createCalendar(get(Calendar.YEAR), get(Calendar.MONTH), get(Calendar.DAY_OF_MONTH))
    }

    private fun createCalendar(year: Int, month: Int, dayOfMonth: Int): Calendar =
        Calendar.getInstance().apply {
            clear()
            set(year, month, dayOfMonth)
        }

    private fun parse(iso: String?): Calendar? = runCatching {
        Calendar.getInstance().apply {
            time = isoFormatter.parse(iso!!)!!
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
    }.getOrNull()

    private fun renderDates() {
        binding.tvBorrowDateValue.text = displayFormatter.format(borrowCal.time)
        binding.tvReturnDateValue.text = displayFormatter.format(returnCal.time)
    }

    companion object {
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_POINTS = "extra_points"
        const val EXTRA_IMAGE_URL = "extra_image_url"
        const val EXTRA_CATEGORY = "extra_category"
        private const val STATE_BORROW = "state_borrow"
        private const val STATE_RETURN = "state_return"

        fun newIntent(
            context: Context,
            itemId: Int,
            title: String,
            points: Int,
            imageUrl: String?,
            category: String?
        ): Intent = Intent(context, BorrowRequestPage::class.java).apply {
            putExtra(EXTRA_ITEM_ID, itemId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_POINTS, points)
            putExtra(EXTRA_IMAGE_URL, imageUrl)
            putExtra(EXTRA_CATEGORY, category)
        }
    }
}
