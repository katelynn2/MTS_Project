
package com.example.pinjambang

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.CreateBorrowRequest
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityBorrowRequestBinding
import com.example.pinjambang.ui.Format
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.loadItemImage
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class BorrowRequestPage : AppCompatActivity() {

    private lateinit var binding: ActivityBorrowRequestBinding
    private lateinit var borrowCal: Calendar
    private lateinit var returnCal: Calendar

    private var itemPoints = 0
    private var checkingWallet = false
    private var sending = false
    private var walletCheckPassed = false

    private val displayFormatter =
        SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    private val isoFormatter =
        SimpleDateFormat("yyyy-MM-dd", Locale.US)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityBorrowRequestBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val itemId = intent.getIntExtra(EXTRA_ITEM_ID, -1)

        if (itemId <= 0) {
            finish()
            return
        }

        val itemTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        itemPoints = intent.getIntExtra(EXTRA_POINTS, 0)

        val imageUrl = intent.getStringExtra(EXTRA_IMAGE_URL)
        val category = intent.getStringExtra(EXTRA_CATEGORY)

        borrowCal = today().apply {
            add(Calendar.DAY_OF_MONTH, 1)
        }

        returnCal = (borrowCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, 1)
        }

        savedInstanceState?.let { state ->
            parse(state.getString(STATE_BORROW))?.let {
                borrowCal = it
            }

            parse(state.getString(STATE_RETURN))?.let {
                returnCal = it
            }
        }

        binding.tvBorrowItemTitle.text = itemTitle
        binding.tvBorrowItemPoints.text = Format.points(itemPoints)

        binding.ivBorrowItemPhoto.loadItemImage(
            imageUrl,
            category
        )

        binding.tvPointsNotice.text =
            "${Format.points(itemPoints)} will only be deducted after the item is returned and confirmed."

        binding.btnSendRequest.text = "Checking points..."
        binding.btnSendRequest.isEnabled = false

        renderDates()

        binding.btnBackBorrow.setOnClickListener {
            finish()
        }

        binding.cardBorrowDate.setOnClickListener {
            if (!sending) {
                openDatePicker(
                    initial = borrowCal,
                    minCal = today()
                ) { picked ->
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
        }

        binding.cardReturnDate.setOnClickListener {
            if (!sending) {
                openDatePicker(
                    initial = returnCal,
                    minCal = borrowCal
                ) { picked ->
                    returnCal = picked
                    binding.tvDateError.visibility = View.GONE
                    renderDates()
                }
            }
        }

        binding.btnSendRequest.setOnClickListener {
            send(itemId, itemTitle)
        }

        checkWalletAvailability()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        if (::borrowCal.isInitialized) {
            outState.putString(
                STATE_BORROW,
                isoFormatter.format(borrowCal.time)
            )

            outState.putString(
                STATE_RETURN,
                isoFormatter.format(returnCal.time)
            )
        }
    }

    private fun checkWalletAvailability() {
        if (checkingWallet || sending) return

        checkingWallet = true
        walletCheckPassed = false

        binding.btnSendRequest.isEnabled = false
        binding.btnSendRequest.text = "Checking points..."

        lifecycleScope.launch {
            try {
                val response = ApiClient.api.getWallet()
                val wallet = response.data

                if (!response.success || wallet == null) {
                    showMessage(
                        response.message ?: "Unable to check your points."
                    )
                    return@launch
                }

                updateWalletAvailability(wallet.spendablePoints)

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showMessage(NETWORK_ERROR)
            } finally {
                checkingWallet = false
                if (!sending && !walletCheckPassed) {
                    binding.btnSendRequest.text =
                        "Retry points check"
                    binding.btnSendRequest.isEnabled = true
                }
            }
        }
    }

    private fun updateWalletAvailability(spendablePoints: Int) {
        walletCheckPassed = spendablePoints >= itemPoints

        binding.btnSendRequest.text =
            "Send Request · ${Format.points(itemPoints)}"

        binding.btnSendRequest.isEnabled = walletCheckPassed

        if (walletCheckPassed) {
            binding.tvDateError.visibility = View.GONE
            binding.tvPointsNotice.text =
                "You have ${Format.points(spendablePoints)} available. " +
                        "Points will only be deducted after the item is returned and confirmed."
        } else {
            showMessage(
                "Not enough points. You have " +
                        "${Format.points(spendablePoints)} available, but this item requires " +
                        "${Format.points(itemPoints)}."
            )
        }
    }

    private fun send(itemId: Int, itemTitle: String) {
        if (sending || checkingWallet) return

        when {
            borrowCal.before(today()) -> {
                showMessage("Borrow date cannot be in the past.")
                return
            }

            returnCal.before(borrowCal) -> {
                showMessage("Return date cannot be before the borrow date.")
                return
            }

            !walletCheckPassed -> {
                checkWalletAvailability()
                return
            }
        }

        sending = true
        binding.btnSendRequest.isEnabled = false
        binding.btnSendRequest.text = "Sending request..."
        binding.tvDateError.visibility = View.GONE

        lifecycleScope.launch {
            try {
                val walletResponse = ApiClient.api.getWallet()
                val wallet = walletResponse.data

                if (!walletResponse.success || wallet == null) {
                    showMessage(
                        walletResponse.message ?: "Unable to check your points."
                    )
                    return@launch
                }

                if (wallet.spendablePoints < itemPoints) {
                    updateWalletAvailability(wallet.spendablePoints)
                    return@launch
                }

                val response = ApiClient.api.createBorrowTransaction(
                    CreateBorrowRequest(
                        itemId = itemId,
                        borrowDate = isoFormatter.format(borrowCal.time),
                        returnDate = isoFormatter.format(returnCal.time),
                        points = itemPoints,
                        note = binding.etBorrowNote.text
                            ?.toString()
                            ?.trim()
                            .orEmpty()
                    )
                )

                if (response.success) {
                    toast(
                        "Request sent for $itemTitle. Points will only be deducted after the item is returned and confirmed.",
                        long = true
                    )

                    ActivityPage.openOnHome(
                        this@BorrowRequestPage,
                        ActivityPage.Tab.MINE
                    )
                    finish()
                    return@launch
                }

                toast(
                    response.message ?: "Failed to send the request.",
                    long = true
                )

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(NETWORK_ERROR, long = true)
            } finally {
                sending = false
                if (!isFinishing) {
                    checkWalletAvailability()
                }
            }
        }
    }

    private fun showMessage(message: String) {
        binding.tvDateError.text = message
        binding.tvDateError.visibility = View.VISIBLE
    }

    private fun openDatePicker(
        initial: Calendar,
        minCal: Calendar? = null,
        onSelected: (Calendar) -> Unit
    ) {
        val dialog = DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                onSelected(
                    createCalendar(year, month, dayOfMonth)
                )
            },
            initial.get(Calendar.YEAR),
            initial.get(Calendar.MONTH),
            initial.get(Calendar.DAY_OF_MONTH)
        )

        minCal?.let {
            dialog.datePicker.minDate = it.timeInMillis
        }

        dialog.show()
    }

    private fun today(): Calendar = Calendar.getInstance().run {
        createCalendar(
            get(Calendar.YEAR),
            get(Calendar.MONTH),
            get(Calendar.DAY_OF_MONTH)
        )
    }

    private fun createCalendar(
        year: Int,
        month: Int,
        dayOfMonth: Int
    ): Calendar {
        return Calendar.getInstance().apply {
            clear()
            set(year, month, dayOfMonth)
        }
    }

    private fun parse(iso: String?): Calendar? {
        return runCatching {
            Calendar.getInstance().apply {
                time = isoFormatter.parse(iso!!)!!
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }.getOrNull()
    }

    private fun renderDates() {
        binding.tvBorrowDateValue.text =
            displayFormatter.format(borrowCal.time)

        binding.tvReturnDateValue.text =
            displayFormatter.format(returnCal.time)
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
        ): Intent {
            return Intent(
                context,
                BorrowRequestPage::class.java
            ).apply {
                putExtra(EXTRA_ITEM_ID, itemId)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_POINTS, points)
                putExtra(EXTRA_IMAGE_URL, imageUrl)
                putExtra(EXTRA_CATEGORY, category)
            }
        }
    }
}
