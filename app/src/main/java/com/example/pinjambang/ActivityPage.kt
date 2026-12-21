
package com.example.pinjambang

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.ApiResponse
import com.example.pinjambang.data.model.BorrowStatus
import com.example.pinjambang.data.model.TransactionDto
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityActivityBinding
import com.example.pinjambang.databinding.ItemBorrowingCardBinding
import com.example.pinjambang.ui.BorrowUi
import com.example.pinjambang.ui.Format
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.loadItemImage
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.launch

class ActivityPage : AppCompatActivity() {

    private lateinit var binding: ActivityActivityBinding

    private var tab = Tab.INCOMING
    private var loadedOnce = false

    enum class Tab {
        INCOMING,
        MINE,
        HISTORY
    }

    private data class Row(
        val tx: TransactionDto,
        val asOwner: Boolean
    )

    private val open = setOf(
        BorrowStatus.PENDING,
        BorrowStatus.APPROVED,
        BorrowStatus.HANDED_OVER,
        BorrowStatus.RECEIVED,
        BorrowStatus.RETURNED
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityActivityBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val savedTab = savedInstanceState?.getInt(STATE_TAB)
        val requestedTab = intent.getIntExtra(EXTRA_TAB, -1)

        tab = when {
            requestedTab in Tab.entries.indices -> Tab.entries[requestedTab]
            savedTab != null && savedTab in Tab.entries.indices -> Tab.entries[savedTab]
            else -> Tab.INCOMING
        }

        BottomNavHelper.setup(
            this,
            binding.bottomNavActivity,
            NavTab.ACTIVITY
        )

        binding.tabIncoming.setOnClickListener {
            selectTab(Tab.INCOMING)
        }

        binding.tabMine.setOnClickListener {
            selectTab(Tab.MINE)
        }

        binding.tabHistory.setOnClickListener {
            selectTab(Tab.HISTORY)
        }

        binding.swipeActivity.setColorSchemeResources(
            R.color.brand_orange
        )

        binding.swipeActivity.setOnRefreshListener {
            load()
        }

        renderTabs()
    }

    override fun onResume() {
        super.onResume()
        load(showSpinner = !loadedOnce)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_TAB, tab.ordinal)
    }

    private fun selectTab(newTab: Tab) {
        if (newTab == tab) return

        tab = newTab
        renderTabs()

        binding.containerBorrowings.removeAllViews()
        binding.tvEmptyActivity.visibility = View.GONE

        load(showSpinner = true)
    }

    private fun renderTabs() {
        val orange = ContextCompat.getColor(
            this,
            R.color.brand_orange
        )

        listOf(
            binding.tabIncoming to Tab.INCOMING,
            binding.tabMine to Tab.MINE,
            binding.tabHistory to Tab.HISTORY
        ).forEach { (view, selectedTab) ->

            val active = selectedTab == tab

            view.setBackgroundResource(
                if (active) R.drawable.bg_tab_active
                else R.drawable.bg_tab
            )

            view.setTextColor(
                if (active) Color.WHITE else orange
            )
        }
    }

    private fun load(showSpinner: Boolean = false) {
        if (showSpinner) {
            binding.swipeActivity.isRefreshing = true
        }

        val requestedTab = tab

        lifecycleScope.launch {
            try {
                val incomingPending = runCatching {
                    ApiClient.api.getBorrowings(
                        ROLE_OWNER,
                        BorrowStatus.PENDING
                    ).data?.size
                }.getOrNull() ?: 0

                binding.tabIncoming.text =
                    if (incomingPending > 0) {
                        "Request ($incomingPending)"
                    } else {
                        "Request"
                    }

                val ownerResponse =
                    if (requestedTab != Tab.MINE) {
                        ApiClient.api.getBorrowings(ROLE_OWNER)
                    } else {
                        null
                    }

                val borrowerResponse =
                    if (requestedTab != Tab.INCOMING) {
                        ApiClient.api.getBorrowings(ROLE_BORROWER)
                    } else {
                        null
                    }

                if (requestedTab != tab) {
                    return@launch
                }

                val failed = listOfNotNull(
                    ownerResponse,
                    borrowerResponse
                ).firstOrNull { !it.success }

                if (failed != null) {
                    toast(
                        failed.message ?: "Failed to load activity"
                    )
                    return@launch
                }

                val ownerRows = ownerResponse?.data.orEmpty().map {
                    Row(it, true)
                }

                val borrowerRows = borrowerResponse?.data.orEmpty().map {
                    Row(it, false)
                }

                val rows = when (requestedTab) {
                    Tab.INCOMING -> {
                        ownerRows.filter {
                            it.tx.status in open
                        }
                    }

                    Tab.MINE -> {
                        borrowerRows.filter {
                            it.tx.status in open
                        }
                    }

                    Tab.HISTORY -> {
                        (ownerRows + borrowerRows).filter {
                            it.tx.status !in open
                        }
                    }
                }

                render(rows)
                loadedOnce = true

            } catch (e: Exception) {
                toast(NETWORK_ERROR)

            } finally {
                binding.swipeActivity.isRefreshing = false
            }
        }
    }

    private fun render(rows: List<Row>) {
        binding.containerBorrowings.removeAllViews()

        val sorted = rows.sortedWith(
            compareBy<Row> {
                if (it.tx.status == BorrowStatus.PENDING) 0 else 1
            }.thenByDescending {
                it.tx.createdAt
            }
        )

        binding.tvActivitySubtitle.text = when (tab) {
            Tab.INCOMING ->
                "Requests and ongoing lending for your items"

            Tab.MINE ->
                "Items you are currently borrowing"

            Tab.HISTORY ->
                "Your completed and cancelled transactions"
        }

        binding.tvEmptyActivity.visibility =
            if (sorted.isEmpty()) View.VISIBLE else View.GONE

        binding.tvEmptyActivity.text = when (tab) {
            Tab.INCOMING ->
                "No requests or active lending yet."

            Tab.MINE ->
                "You are not borrowing anything right now."

            Tab.HISTORY ->
                "No transaction history yet."
        }

        sorted.forEach { row ->
            binding.containerBorrowings.addView(
                card(row).root
            )
        }
    }

    private fun card(row: Row): ItemBorrowingCardBinding {
        val t = row.tx

        val c = ItemBorrowingCardBinding.inflate(
            layoutInflater,
            binding.containerBorrowings,
            false
        )

        val borrower = t.borrower?.name ?: "Someone"
        val owner = t.owner?.name ?: "Someone"
        val itemName = t.item?.name ?: "this item"

        c.tvBorrowItemName.text =
            t.item?.name ?: "Item #${t.itemId}"

        c.ivBorrowItem.loadItemImage(
            t.item?.imageUrl,
            t.item?.category
        )

        c.tvBorrowPoints.text = Format.points(t.points)

        c.tvBorrowDates.text =
            "${Format.date(t.borrowDate)} – ${Format.date(t.returnDate)}"

        c.tvBorrowParty.text = when {
            row.asOwner && t.status == BorrowStatus.PENDING ->
                "$borrower wants to borrow"

            row.asOwner ->
                "You're lending to $borrower"

            else ->
                "Borrowing from $owner"
        }

        BorrowUi.apply(
            c.tvBorrowStatus,
            t.status,
            row.asOwner
        )

        val openDetail = {
            startActivity(
                TransactionDetailPage.newIntent(
                    this,
                    t.id,
                    row.asOwner
                )
            )
        }

        c.root.setOnClickListener {
            openDetail()
        }

        if (row.asOwner && t.status == BorrowStatus.PENDING) {
            c.tvBorrowStatus.visibility = View.GONE

            actions(
                c,
                primary = "Accept" to {
                    confirm(
                        "Accept request?",
                        "$itemName will be lent to $borrower.",
                        "Accept"
                    ) {
                        act("Request accepted") {
                            ApiClient.api.approveBorrowing(t.id)
                        }
                    }
                },
                secondary = "Reject" to {
                    confirm(
                        "Reject request?",
                        "$borrower will not be able to borrow this item.",
                        "Reject"
                    ) {
                        act("Request rejected") {
                            ApiClient.api.rejectBorrowing(t.id)
                        }
                    }
                }
            )
        } else {
            actions(
                c,
                secondary = "View Details" to openDetail
            )
        }

        val hint = when {
            !row.asOwner && t.status == BorrowStatus.PENDING ->
                "Your request has been sent to the owner."

            !row.asOwner && t.status == BorrowStatus.APPROVED ->
                "Request accepted. Arrange pickup with the owner."

            !row.asOwner && t.status == BorrowStatus.HANDED_OVER ->
                "Item handed over. Confirm receipt in details."

            !row.asOwner && t.status == BorrowStatus.RECEIVED ->
                "You have received the item. Return it by ${Format.date(t.returnDate)}."

            !row.asOwner && t.status == BorrowStatus.RETURNED ->
                "Waiting for the owner to confirm the return."

            row.asOwner && t.status == BorrowStatus.APPROVED ->
                "Accepted. Mark the item as handed over in details."

            row.asOwner && t.status == BorrowStatus.HANDED_OVER ->
                "Waiting for the borrower to confirm receipt."

            row.asOwner && t.status == BorrowStatus.RECEIVED ->
                "Item is with the borrower. Waiting for its return."

            row.asOwner && t.status == BorrowStatus.RETURNED ->
                "Borrower marked the item as returned. Confirm in details."

            else -> null
        }

        if (hint != null) {
            c.tvBorrowHint.visibility = View.VISIBLE
            c.tvBorrowHint.text = hint
        } else {
            c.tvBorrowHint.visibility = View.GONE
        }

        return c
    }

    private fun actions(
        c: ItemBorrowingCardBinding,
        secondary: Pair<String, () -> Unit>? = null,
        primary: Pair<String, () -> Unit>? = null
    ) {
        c.rowBorrowActions.visibility =
            if (primary != null || secondary != null) View.VISIBLE
            else View.GONE

        c.btnBorrowPrimary.visibility =
            if (primary != null) View.VISIBLE else View.GONE

        c.btnBorrowSecondary.visibility =
            if (secondary != null) View.VISIBLE else View.GONE

        primary?.let { (text, onClick) ->
            c.btnBorrowPrimary.text = text
            c.btnBorrowPrimary.setOnClickListener {
                onClick()
            }
        }

        secondary?.let { (text, onClick) ->
            c.btnBorrowSecondary.text = text
            c.btnBorrowSecondary.setOnClickListener {
                onClick()
            }
        }

        val primaryParams =
            c.btnBorrowPrimary.layoutParams as LinearLayout.LayoutParams

        val secondaryParams =
            c.btnBorrowSecondary.layoutParams as LinearLayout.LayoutParams

        if (primary != null && secondary != null) {
            primaryParams.width = 0
            primaryParams.weight = 1f
            secondaryParams.width = 0
            secondaryParams.weight = 1f
        } else if (secondary != null) {
            secondaryParams.width = 0
            secondaryParams.weight = 1f
        }

        c.btnBorrowPrimary.layoutParams = primaryParams
        c.btnBorrowSecondary.layoutParams = secondaryParams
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
            .setNegativeButton("Cancel", null)
            .setPositiveButton(positive) { _, _ ->
                onYes()
            }
            .show()
    }

    private fun act(
        successMessage: String? = null,
        call: suspend () -> ApiResponse<*>
    ) {
        binding.swipeActivity.isRefreshing = true

        lifecycleScope.launch {
            try {
                val response = call()

                if (response.success) {
                    successMessage?.let {
                        toast(it)
                    }
                } else {
                    toast(
                        response.message ?: "Action failed",
                        long = true
                    )
                }

            } catch (e: Exception) {
                toast(NETWORK_ERROR)

            } finally {
                load()
            }
        }
    }

    companion object {
        const val EXTRA_TAB = "extra_tab"

        private const val STATE_TAB = "state_tab"

        private const val ROLE_OWNER = "owner"
        private const val ROLE_BORROWER = "borrower"

        fun openOnHome(
            context: Context,
            tab: Tab
        ) {
            context.startActivities(
                arrayOf(
                    Intent(context, HomePage::class.java)
                        .addFlags(
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                        ),
                    Intent(context, ActivityPage::class.java)
                        .putExtra(EXTRA_TAB, tab.ordinal)
                )
            )
        }
    }
}
