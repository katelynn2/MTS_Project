package com.example.pinjambang

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.ApiResponse
import com.example.pinjambang.data.model.BorrowStatus
import com.example.pinjambang.data.model.TransactionDto
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityTransactionDetailBinding
import com.example.pinjambang.ui.BorrowUi
import com.example.pinjambang.ui.Format
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.loadItemImage
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.launch

/**
 * One borrow transaction: item, people, dates, pickup place and a
 * Request -> Borrowed -> Returned stepper, with the action the viewer can take next.
 */
class TransactionDetailPage : AppCompatActivity() {

    private lateinit var binding: ActivityTransactionDetailBinding
    private var txId = 0
    private var asOwner = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTransactionDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        txId = intent.getIntExtra(EXTRA_ID, 0)
        asOwner = intent.getBooleanExtra(EXTRA_AS_OWNER, false)
        if (txId <= 0) {
            finish()
            return
        }

        binding.btnBackTx.setOnClickListener { finish() }
        binding.swipeTx.setColorSchemeResources(R.color.brand_orange)
        binding.swipeTx.setOnRefreshListener { load() }
        load()
    }

    private fun load() {
        binding.swipeTx.isRefreshing = true
        lifecycleScope.launch {
            try {
                val res = ApiClient.api.getBorrowing(txId)
                val tx = res.data
                if (res.success && tx != null) render(tx)
                else toast(res.message ?: "Failed to load transaction")
            } catch (_: Exception) {
                toast(NETWORK_ERROR)
            } finally {
                binding.swipeTx.isRefreshing = false
            }
        }
    }

    private fun render(t: TransactionDto) {
        val b = binding
        val pts = Format.points(t.points)
        val borrower = t.borrower?.name ?: "-"
        val owner = t.owner?.name ?: "-"
        val name = t.item?.name ?: "this item"

        b.contentTx.visibility = View.VISIBLE
        b.ivTxPhoto.loadItemImage(t.item?.imageUrl, t.item?.category)
        b.tvTxItemName.text = t.item?.name ?: "Item #${t.itemId}"
        b.tvTxPoints.text = "$pts · ${Format.days(t.borrowDate, t.returnDate)}"
        BorrowUi.apply(b.tvTxStatus, t.status, asOwner)
        b.tvTxBorrower.text = if (asOwner) borrower else "$borrower (you)"
        b.tvTxOwner.text = if (asOwner) "$owner (you)" else owner
        b.tvTxBorrowDate.text = Format.date(t.borrowDate)
        b.tvTxReturnDate.text = Format.date(t.returnDate)

        val location = t.item?.location
        b.rowTxLocation.visibility = if (location.isNullOrBlank()) View.GONE else View.VISIBLE
        b.tvTxLocation.text = location

        b.tvTxNote.visibility = if (t.note.isNullOrBlank()) View.GONE else View.VISIBLE
        b.tvTxNote.text = "Note: “${t.note}”"

        // Stepper: Request is always reached; Borrowed after approval; Returned when completed.
        val borrowed = t.status == BorrowStatus.APPROVED || t.status == BorrowStatus.COMPLETED
        val returned = t.status == BorrowStatus.COMPLETED
        step(b.ivStep1, b.tvStep1, done = true)
        step(b.ivStep2, b.tvStep2, done = borrowed)
        step(b.ivStep3, b.tvStep3, done = returned)
        b.lineStep1.setBackgroundColor(if (borrowed) GREEN else GRAY)
        b.lineStep2.setBackgroundColor(if (returned) GREEN else GRAY)

        b.tvTxHint.text = when (t.status) {
            BorrowStatus.PENDING -> if (asOwner) "$borrower wants to borrow $name. Their $pts are on hold until you decide."
            else "Waiting for $owner to decide. Your $pts are on hold."
            BorrowStatus.APPROVED -> if (asOwner) "Lent to $borrower. Confirm the return once you have $name back to receive $pts."
            else "Pick up $name from $owner and return it by ${Format.date(t.returnDate)}."
            BorrowStatus.COMPLETED -> if (asOwner) "Returned. You earned $pts." else "Returned. $pts were paid to $owner."
            BorrowStatus.REJECTED -> if (asOwner) "You rejected this request." else "$owner rejected this request. Your $pts went back to your wallet."
            BorrowStatus.CANCELLED -> if (asOwner) "$borrower cancelled this request." else "You cancelled this request. Your $pts went back to your wallet."
            else -> ""
        }

        b.btnTxSecondary.visibility = View.GONE
        when {
            asOwner && t.status == BorrowStatus.PENDING -> {
                primary("Accept request") {
                    confirm(
                        "Accept request?",
                        "$name will be lent to $borrower. Other pending requests for it are rejected automatically.",
                        "Accept"
                    ) { act("Request accepted") { ApiClient.api.approveBorrowing(t.id) } }
                }
                secondary("Reject") {
                    confirm("Reject request?", "$borrower gets their $pts back.", "Reject") {
                        act("Request rejected") { ApiClient.api.rejectBorrowing(t.id) }
                    }
                }
            }
            asOwner && t.status == BorrowStatus.APPROVED -> primary("Confirm Return") {
                confirm(
                    "Item returned?",
                    "Confirm only after you have $name back. $pts will move to your wallet.",
                    "Yes, returned"
                ) { act("Done! $pts added to your wallet") { ApiClient.api.completeBorrowing(t.id) } }
            }
            !asOwner && t.status == BorrowStatus.PENDING -> {
                primary("Waiting for Approval", enabled = false)
                secondary("Cancel Request") {
                    confirm("Cancel request?", "Your $pts go back to your wallet.", "Cancel request") {
                        act("Request cancelled") { ApiClient.api.cancelBorrowing(t.id) }
                    }
                }
            }
            !asOwner && t.status == BorrowStatus.APPROVED -> primary("Currently Borrowed", enabled = false)
            t.status == BorrowStatus.COMPLETED -> primary("Item Returned", enabled = false)
            t.status == BorrowStatus.REJECTED -> primary("Request Rejected", enabled = false)
            t.status == BorrowStatus.CANCELLED -> primary("Request Cancelled", enabled = false)
            else -> b.btnTxPrimary.visibility = View.GONE
        }
    }

    private fun step(icon: ImageView, label: TextView, done: Boolean) {
        icon.backgroundTintList = ColorStateList.valueOf(if (done) GREEN else GRAY)
        label.setTextColor(if (done) GREEN else GRAY)
    }

    private fun primary(text: String, enabled: Boolean = true, onClick: (() -> Unit)? = null) {
        binding.btnTxPrimary.apply {
            visibility = View.VISIBLE
            this.text = text
            isEnabled = enabled
            alpha = if (enabled) 1f else 0.55f
            setOnClickListener { onClick?.invoke() }
        }
    }

    private fun secondary(text: String, onClick: () -> Unit) {
        binding.btnTxSecondary.apply {
            visibility = View.VISIBLE
            this.text = text
            setOnClickListener { onClick() }
        }
    }

    private fun confirm(title: String, message: String, positive: String, onYes: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton("Back", null)
            .setPositiveButton(positive) { _, _ -> onYes() }
            .show()
    }

    /** Runs an action, shows the result, then reloads this transaction. */
    private fun act(successMessage: String, call: suspend () -> ApiResponse<*>) {
        binding.swipeTx.isRefreshing = true
        binding.btnTxPrimary.isEnabled = false
        binding.btnTxSecondary.isEnabled = false
        lifecycleScope.launch {
            try {
                val res = call()
                if (res.success) toast(successMessage)
                else toast(res.message ?: "Action failed", long = true)
            } catch (_: Exception) {
                toast(NETWORK_ERROR)
            }
            binding.btnTxSecondary.isEnabled = true
            load()
        }
    }

    companion object {
        private const val EXTRA_ID = "extra_tx_id"
        private const val EXTRA_AS_OWNER = "extra_as_owner"
        private const val GREEN = 0xFF2DB83D.toInt()
        private const val GRAY = 0xFF8C8C8C.toInt()

        fun newIntent(context: Context, id: Int, asOwner: Boolean): Intent =
            Intent(context, TransactionDetailPage::class.java)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_AS_OWNER, asOwner)
    }
}
