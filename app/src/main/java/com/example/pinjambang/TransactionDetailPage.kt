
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

        binding.btnBackTx.setOnClickListener {
            finish()
        }

        binding.swipeTx.setColorSchemeResources(R.color.brand_orange)
        binding.swipeTx.setOnRefreshListener {
            load()
        }

        load()
    }

    private fun load() {
        binding.swipeTx.isRefreshing = true

        lifecycleScope.launch {
            try {
                val response = ApiClient.api.getBorrowing(txId)
                val transaction = response.data

                if (response.success && transaction != null) {
                    render(transaction)
                } else {
                    toast(
                        response.message ?: "Failed to load transaction"
                    )
                }

            } catch (e: Exception) {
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
        val itemName = t.item?.name ?: "this item"

        b.contentTx.visibility = View.VISIBLE

        b.ivTxPhoto.loadItemImage(
            t.item?.imageUrl,
            t.item?.category
        )

        b.tvTxItemName.text =
            t.item?.name ?: "Item #${t.itemId}"

        b.tvTxPoints.text =
            "$pts · ${Format.days(t.borrowDate, t.returnDate)}"

        BorrowUi.apply(
            b.tvTxStatus,
            t.status,
            asOwner
        )

        b.tvTxBorrower.text =
            if (asOwner) borrower else "$borrower (you)"

        b.tvTxOwner.text =
            if (asOwner) "$owner (you)" else owner

        b.tvTxBorrowDate.text =
            Format.date(t.borrowDate)

        b.tvTxReturnDate.text =
            Format.date(t.returnDate)

        val location = t.item?.location

        b.rowTxLocation.visibility =
            if (location.isNullOrBlank()) View.GONE
            else View.VISIBLE

        b.tvTxLocation.text = location

        b.tvTxNote.visibility =
            if (t.note.isNullOrBlank()) View.GONE
            else View.VISIBLE

        b.tvTxNote.text = "Note: “${t.note}”"

        val borrowed = t.status in setOf(
            BorrowStatus.RECEIVED,
            BorrowStatus.RETURNED,
            BorrowStatus.COMPLETED
        )

        val returned = t.status == BorrowStatus.COMPLETED

        step(b.ivStep1, b.tvStep1, done = true)
        step(b.ivStep2, b.tvStep2, done = borrowed)
        step(b.ivStep3, b.tvStep3, done = returned)

        b.lineStep1.setBackgroundColor(
            if (borrowed) GREEN else GRAY
        )

        b.lineStep2.setBackgroundColor(
            if (returned) GREEN else GRAY
        )

        b.tvTxHint.text = when (t.status) {

            BorrowStatus.PENDING ->
                if (asOwner) {
                    "$borrower wants to borrow $itemName. " +
                            "Their points have not been deducted."
                } else {
                    "Waiting for $owner to approve your request. " +
                            "Your points have not been deducted."
                }

            BorrowStatus.APPROVED ->
                if (asOwner) {
                    "You accepted $borrower's request. " +
                            "Arrange a pickup time and hand over $itemName."
                } else {
                    "$owner accepted your request. " +
                            "Arrange pickup with the owner."
                }

            BorrowStatus.HANDED_OVER ->
                if (asOwner) {
                    "You marked $itemName as handed over. " +
                            "Waiting for $borrower to confirm receipt."
                } else {
                    "$owner marked $itemName as handed over. " +
                            "Confirm once you have received the item."
                }

            BorrowStatus.RECEIVED ->
                if (asOwner) {
                    "$borrower confirmed receiving $itemName. " +
                            "Wait until the item is returned."
                } else {
                    "You confirmed receiving $itemName. " +
                            "Return it by ${Format.date(t.returnDate)}."
                }

            BorrowStatus.RETURNED ->
                if (asOwner) {
                    "$borrower marked $itemName as returned. " +
                            "Confirm only after you physically receive it."
                } else {
                    "You marked $itemName as returned. " +
                            "Waiting for $owner to confirm."
                }

            BorrowStatus.COMPLETED ->
                if (asOwner) {
                    "The item has been returned and confirmed. " +
                            "You earned $pts from $borrower."
                } else {
                    "The borrowing is complete. " +
                            "$pts points have been transferred to $owner."
                }

            BorrowStatus.REJECTED ->
                if (asOwner) {
                    "You rejected this request."
                } else {
                    "$owner rejected this request. No points were deducted."
                }

            BorrowStatus.CANCELLED ->
                if (asOwner) {
                    "$borrower cancelled this request."
                } else {
                    "You cancelled this request. No points were deducted."
                }

            else -> ""
        }

        b.btnTxPrimary.visibility = View.GONE
        b.btnTxSecondary.visibility = View.GONE

        b.btnTxPrimary.setOnClickListener(null)
        b.btnTxSecondary.setOnClickListener(null)

        when {

            asOwner && t.status == BorrowStatus.PENDING -> {

                primary("Accept Request") {
                    confirm(
                        "Accept request?",
                        "$itemName will be reserved for $borrower. " +
                                "Other pending requests for this item will be rejected.",
                        "Accept"
                    ) {
                        act("Request accepted") {
                            ApiClient.api.approveBorrowing(t.id)
                        }
                    }
                }

                secondary("Reject") {
                    confirm(
                        "Reject request?",
                        "Are you sure you want to reject this request?",
                        "Reject"
                    ) {
                        act("Request rejected") {
                            ApiClient.api.rejectBorrowing(t.id)
                        }
                    }
                }
            }

            asOwner && t.status == BorrowStatus.APPROVED -> {

                primary("Mark as Handed Over") {
                    confirm(
                        "Hand over item?",
                        "Only continue after you have physically given $itemName to $borrower.",
                        "Confirm Handover"
                    ) {
                        act("Item marked as handed over") {
                            ApiClient.api.markHandedOver(t.id)
                        }
                    }
                }
            }

            asOwner && t.status == BorrowStatus.HANDED_OVER -> {
                primary(
                    "Waiting for Receipt Confirmation",
                    enabled = false
                )
            }

            asOwner && t.status == BorrowStatus.RECEIVED -> {
                primary(
                    "Waiting for Return",
                    enabled = false
                )
            }

            asOwner && t.status == BorrowStatus.RETURNED -> {

                primary("Confirm Return") {
                    confirm(
                        "Item returned?",
                        "Confirm only after you have received $itemName back. " +
                                "$pts will be deducted from the borrower and added to your wallet.",
                        "Yes, returned"
                    ) {
                        act("Transaction completed. You earned $pts points.") {
                            ApiClient.api.completeBorrowing(t.id)
                        }
                    }
                }
            }

            !asOwner && t.status == BorrowStatus.PENDING -> {

                primary(
                    "Waiting for Approval",
                    enabled = false
                )

                secondary("Cancel Request") {
                    confirm(
                        "Cancel request?",
                        "Are you sure you want to cancel this request?",
                        "Cancel Request"
                    ) {
                        act("Request cancelled") {
                            ApiClient.api.cancelBorrowing(t.id)
                        }
                    }
                }
            }

            !asOwner && t.status == BorrowStatus.APPROVED -> {
                primary(
                    "Waiting for Item Handover",
                    enabled = false
                )
            }

            !asOwner && t.status == BorrowStatus.HANDED_OVER -> {

                primary("Confirm Item Received") {
                    confirm(
                        "Have you received the item?",
                        "Confirm only if you have physically received $itemName from $owner.",
                        "Confirm Received"
                    ) {
                        act("Item receipt confirmed") {
                            ApiClient.api.confirmReceived(t.id)
                        }
                    }
                }
            }

            !asOwner && t.status == BorrowStatus.RECEIVED -> {

                primary("Mark as Returned") {
                    confirm(
                        "Return item?",
                        "Only continue after you have physically returned $itemName to $owner.",
                        "Mark Returned"
                    ) {
                        act("Item marked as returned") {
                            ApiClient.api.markReturned(t.id)
                        }
                    }
                }
            }

            !asOwner && t.status == BorrowStatus.RETURNED -> {
                primary(
                    "Waiting for Return Confirmation",
                    enabled = false
                )
            }

            t.status == BorrowStatus.COMPLETED -> {
                primary(
                    "Transaction Completed",
                    enabled = false
                )
            }

            t.status == BorrowStatus.REJECTED -> {
                primary(
                    "Request Rejected",
                    enabled = false
                )
            }

            t.status == BorrowStatus.CANCELLED -> {
                primary(
                    "Request Cancelled",
                    enabled = false
                )
            }

            else -> {
                primary(
                    "Transaction Unavailable",
                    enabled = false
                )
            }
        }
    }

    private fun step(
        icon: ImageView,
        label: TextView,
        done: Boolean
    ) {
        icon.backgroundTintList =
            ColorStateList.valueOf(
                if (done) GREEN else GRAY
            )

        label.setTextColor(
            if (done) GREEN else GRAY
        )
    }

    private fun primary(
        text: String,
        enabled: Boolean = true,
        onClick: (() -> Unit)? = null
    ) {
        binding.btnTxPrimary.apply {
            visibility = View.VISIBLE
            this.text = text
            isEnabled = enabled
            alpha = if (enabled) 1f else 0.55f

            setOnClickListener {
                onClick?.invoke()
            }
        }
    }

    private fun secondary(
        text: String,
        onClick: () -> Unit
    ) {
        binding.btnTxSecondary.apply {
            visibility = View.VISIBLE
            this.text = text
            isEnabled = true
            alpha = 1f

            setOnClickListener {
                onClick()
            }
        }
    }

    private fun confirm(
        title: String,
        message: String,
        positive: String,
        onYes: () -> Unit
    ) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton("Back", null)
            .setPositiveButton(positive) { _, _ ->
                onYes()
            }
            .show()
    }

    private fun act(
        successMessage: String,
        call: suspend () -> ApiResponse<*>
    ) {
        binding.swipeTx.isRefreshing = true

        binding.btnTxPrimary.isEnabled = false
        binding.btnTxSecondary.isEnabled = false

        lifecycleScope.launch {
            try {
                val response = call()

                if (response.success) {
                    toast(successMessage)
                } else {
                    toast(
                        response.message ?: "Action failed",
                        long = true
                    )
                }

            } catch (e: Exception) {
                toast(NETWORK_ERROR, long = true)

            } finally {
                load()
            }
        }
    }

    companion object {

        private const val EXTRA_ID = "extra_tx_id"
        private const val EXTRA_AS_OWNER = "extra_as_owner"

        private const val GREEN = 0xFF2DB83D.toInt()
        private const val GRAY = 0xFF8C8C8C.toInt()

        fun newIntent(
            context: Context,
            id: Int,
            asOwner: Boolean
        ): Intent {
            return Intent(
                context,
                TransactionDetailPage::class.java
            ).putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_AS_OWNER, asOwner)
        }
    }
}