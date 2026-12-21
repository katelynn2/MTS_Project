
package com.example.pinjambang

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.ApiResponse
import com.example.pinjambang.data.model.BorrowStatus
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

        binding.swipeTx.setColorSchemeResources(
            R.color.brand_orange
        )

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
                    binding.contentTx.visibility = View.VISIBLE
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

    private fun render(t: com.example.pinjambang.data.model.TransactionDto) {
        val b = binding

        val borrower = t.borrower?.name ?: "Unknown"
        val owner = t.owner?.name ?: "Unknown"
        val itemName = t.item?.name ?: "this item"
        val points = Format.points(t.points)

        b.ivTxPhoto.loadItemImage(
            t.item?.imageUrl,
            t.item?.category
        )

        b.tvTxItemName.text =
            t.item?.name ?: "Item #${t.itemId}"

        BorrowUi.apply(
            b.tvTxStatus,
            t.status,
            asOwner
        )

        b.tvTxBorrower.text =
            if (asOwner) borrower else "$borrower (You)"

        b.tvTxOwner.text =
            if (asOwner) "$owner (You)" else owner

        b.tvTxBorrowDates.text =
            "${Format.date(t.borrowDate)} - ${Format.date(t.returnDate)}"

        val location = t.item?.location

        b.rowTxLocation.visibility =
            if (location.isNullOrBlank()) View.GONE else View.VISIBLE

        b.tvTxLocation.text = location

        b.tvTxNote.visibility =
            if (t.note.isNullOrBlank()) View.GONE else View.VISIBLE

        b.tvTxNote.text = "Note: ${t.note}"

        renderProgress(t.status)
        renderNotice(t.status, borrower, owner, points)
        renderHint(t.status, borrower, owner, itemName)
        renderActions(t.status, itemName, borrower, owner, points)
    }

    private fun renderProgress(status: String) {
        val requested = 2

        val handover = when (status) {
            BorrowStatus.APPROVED -> 1
            BorrowStatus.HANDED_OVER,
            BorrowStatus.RECEIVED,
            BorrowStatus.RETURNED,
            BorrowStatus.COMPLETED -> 2
            else -> 0
        }

        val returned = when (status) {
            BorrowStatus.RETURNED -> 1
            BorrowStatus.COMPLETED -> 2
            else -> 0
        }

        step(binding.ivStep1, binding.tvStep1, requested)
        step(binding.ivStep2, binding.tvStep2, handover)
        step(binding.ivStep3, binding.tvStep3, returned)

        binding.lineStep1.setBackgroundColor(
            if (handover > 0) ORANGE else GRAY
        )

        binding.lineStep2.setBackgroundColor(
            if (returned > 0) ORANGE else GRAY
        )
    }

    private fun step(
        icon: ImageView,
        label: TextView,
        state: Int
    ) {
        val color = when (state) {
            2 -> GREEN
            1 -> ORANGE
            else -> GRAY
        }

        icon.backgroundTintList =
            ColorStateList.valueOf(color)

        icon.imageTintList =
            ColorStateList.valueOf(Color.WHITE)

        label.setTextColor(color)
    }

    private fun renderNotice(
        status: String,
        borrower: String,
        owner: String,
        points: String
    ) {
        binding.tvTxPointsNotice.visibility = View.VISIBLE

        binding.tvTxPointsNotice.text = when (status) {
            BorrowStatus.PENDING,
            BorrowStatus.APPROVED,
            BorrowStatus.HANDED_OVER,
            BorrowStatus.RECEIVED,
            BorrowStatus.RETURNED ->
                "$points are held until $owner confirms the return."

            BorrowStatus.COMPLETED ->
                "$points have been transferred to $owner."

            BorrowStatus.REJECTED,
            BorrowStatus.CANCELLED ->
                "No points were deducted from $borrower."

            else -> ""
        }
    }

    private fun renderHint(
        status: String,
        borrower: String,
        owner: String,
        itemName: String
    ) {
        binding.tvTxHint.visibility = View.VISIBLE

        binding.tvTxHint.text = when (status) {
            BorrowStatus.PENDING ->
                if (asOwner) {
                    "$borrower wants to borrow $itemName. Review the request before accepting."
                } else {
                    "Your request has been sent. Waiting for $owner to approve it."
                }

            BorrowStatus.APPROVED ->
                if (asOwner) {
                    "You accepted the request. Arrange pickup and mark the item as handed over when done."
                } else {
                    "$owner accepted your request. Arrange a pickup time with the owner."
                }

            BorrowStatus.HANDED_OVER ->
                if (asOwner) {
                    "You marked the item as handed over. Waiting for $borrower to confirm receipt."
                } else {
                    "$owner marked the item as handed over. Confirm after you receive it."
                }

            BorrowStatus.RECEIVED ->
                if (asOwner) {
                    "$borrower confirmed receiving the item. Wait until it is returned."
                } else {
                    "You received the item. Remember to return it by the agreed date."
                }

            BorrowStatus.RETURNED ->
                if (asOwner) {
                    "$borrower marked the item as returned. Confirm after you physically receive it."
                } else {
                    "You marked the item as returned. Waiting for $owner to confirm."
                }

            BorrowStatus.COMPLETED ->
                "The borrowing transaction has been completed."

            BorrowStatus.REJECTED ->
                "This borrowing request was rejected."

            BorrowStatus.CANCELLED ->
                "This borrowing request was cancelled."

            else -> ""
        }
    }

    private fun renderActions(
        status: String,
        itemName: String,
        borrower: String,
        owner: String,
        points: String
    ) {
        binding.btnTxPrimary.visibility = View.GONE
        binding.btnTxSecondary.visibility = View.GONE

        binding.btnTxPrimary.setOnClickListener(null)
        binding.btnTxSecondary.setOnClickListener(null)

        when {
            asOwner && status == BorrowStatus.PENDING -> {
                primary("Accept Request") {
                    confirm(
                        "Accept request?",
                        "$itemName will be reserved for $borrower.",
                        "Accept"
                    ) {
                        act("Request accepted") {
                            ApiClient.api.approveBorrowing(txId)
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
                            ApiClient.api.rejectBorrowing(txId)
                        }
                    }
                }
            }

            asOwner && status == BorrowStatus.APPROVED -> {
                primary("Confirm Item Handed Over") {
                    confirm(
                        "Hand over item?",
                        "Continue only after you have physically given $itemName to $borrower.",
                        "Confirm Handover"
                    ) {
                        act("Item marked as handed over") {
                            ApiClient.api.markHandedOver(txId)
                        }
                    }
                }
            }

            asOwner && status == BorrowStatus.HANDED_OVER -> {
                primary(
                    "Waiting for Receipt Confirmation",
                    enabled = false
                )
            }

            asOwner && status == BorrowStatus.RECEIVED -> {
                primary(
                    "Waiting for Item Return",
                    enabled = false
                )
            }

            asOwner && status == BorrowStatus.RETURNED -> {
                primary("Confirm Return") {
                    confirm(
                        "Confirm item return?",
                        "Confirm only after you have physically received $itemName. $points will be transferred to your wallet.",
                        "Confirm Return"
                    ) {
                        act("Transaction completed. You earned $points.") {
                            ApiClient.api.completeBorrowing(txId)
                        }
                    }
                }
            }

            !asOwner && status == BorrowStatus.PENDING -> {
                primary(
                    "Waiting for Approval",
                    enabled = false
                )

                secondary("Cancel Request") {
                    confirm(
                        "Cancel request?",
                        "Are you sure you want to cancel this borrowing request?",
                        "Cancel Request"
                    ) {
                        act("Request cancelled") {
                            ApiClient.api.cancelBorrowing(txId)
                        }
                    }
                }
            }

            !asOwner && status == BorrowStatus.APPROVED -> {
                primary(
                    "Waiting for Item Handover",
                    enabled = false
                )
            }

            !asOwner && status == BorrowStatus.HANDED_OVER -> {
                primary("Confirm Item Received") {
                    confirm(
                        "Have you received the item?",
                        "Confirm only after you have physically received $itemName from $owner.",
                        "Confirm Received"
                    ) {
                        act("Item receipt confirmed") {
                            ApiClient.api.confirmReceived(txId)
                        }
                    }
                }
            }

            !asOwner && status == BorrowStatus.RECEIVED -> {
                primary("Mark as Returned") {
                    confirm(
                        "Return item?",
                        "Continue only after you have physically returned $itemName to $owner.",
                        "Mark Returned"
                    ) {
                        act("Item marked as returned") {
                            ApiClient.api.markReturned(txId)
                        }
                    }
                }
            }

            !asOwner && status == BorrowStatus.RETURNED -> {
                primary(
                    "Waiting for Return Confirmation",
                    enabled = false
                )
            }

            status == BorrowStatus.COMPLETED -> {
                primary(
                    "Transaction Completed",
                    enabled = false
                )
            }

            status == BorrowStatus.REJECTED -> {
                primary(
                    "Request Rejected",
                    enabled = false
                )
            }

            status == BorrowStatus.CANCELLED -> {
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
                if (enabled) onClick?.invoke()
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
        binding.btnTxPrimary.isEnabled = false
        binding.btnTxSecondary.isEnabled = false
        binding.swipeTx.isRefreshing = true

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

        private const val GREEN = 0xFF299B53.toInt()
        private const val ORANGE = 0xFFF28C28.toInt()
        private const val GRAY = 0xFFD9D4CE.toInt()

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
