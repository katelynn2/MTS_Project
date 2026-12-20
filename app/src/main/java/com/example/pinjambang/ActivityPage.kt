package com.example.pinjambang

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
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

/**
 * My Activity, three tabs like the design:
 * "Request": requests for my items that are still open (accept / reject, then confirm the return).
 * "My Borrowing": my own requests that are still open.
 * "History": finished transactions from both sides.
 * Each card opens TransactionDetailPage.
 */
class ActivityPage : AppCompatActivity() {

    private lateinit var binding: ActivityActivityBinding
    private var tab = Tab.INCOMING
    private var loadedOnce = false

    enum class Tab { INCOMING, MINE, HISTORY }

    /** A transaction plus which side of it the user is on. */
    private data class Row(val tx: TransactionDto, val asOwner: Boolean)

    private val open = setOf(BorrowStatus.PENDING, BorrowStatus.APPROVED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityActivityBinding.inflate(layoutInflater)
        setContentView(binding.root)

        tab = Tab.entries.getOrNull(intent.getIntExtra(EXTRA_TAB, -1))
            ?: Tab.entries[savedInstanceState?.getInt(STATE_TAB) ?: 0]

        BottomNavHelper.setup(this, binding.bottomNavActivity, NavTab.ACTIVITY)
        binding.tabIncoming.setOnClickListener { selectTab(Tab.INCOMING) }
        binding.tabMine.setOnClickListener { selectTab(Tab.MINE) }
        binding.tabHistory.setOnClickListener { selectTab(Tab.HISTORY) }
        binding.swipeActivity.setColorSchemeResources(R.color.brand_orange)
        binding.swipeActivity.setOnRefreshListener { load() }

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
        val orange = ContextCompat.getColor(this, R.color.brand_orange)
        listOf(
            binding.tabIncoming to Tab.INCOMING,
            binding.tabMine to Tab.MINE,
            binding.tabHistory to Tab.HISTORY
        ).forEach { (view, t) ->
            val active = t == tab
            view.setBackgroundResource(if (active) R.drawable.bg_tab_active else R.drawable.bg_tab)
            view.setTextColor(if (active) Color.WHITE else orange)
        }
    }

    private fun load(showSpinner: Boolean = false) {
        if (showSpinner) binding.swipeActivity.isRefreshing = true
        val requestedTab = tab
        lifecycleScope.launch {
            try {
                // Pending count on the "Request" tab, whichever tab is open.
                val incomingPending = runCatching {
                    ApiClient.api.getBorrowings(ROLE_OWNER, BorrowStatus.PENDING).data?.size
                }.getOrNull() ?: 0
                binding.tabIncoming.text = if (incomingPending > 0) "Request ($incomingPending)" else "Request"

                val needOwner = requestedTab != Tab.MINE
                val needBorrower = requestedTab != Tab.INCOMING
                val asOwner = if (needOwner) ApiClient.api.getBorrowings(ROLE_OWNER) else null
                val asBorrower = if (needBorrower) ApiClient.api.getBorrowings(ROLE_BORROWER) else null
                if (requestedTab != tab) return@launch // user switched tabs meanwhile

                val failed = listOfNotNull(asOwner, asBorrower).firstOrNull { !it.success }
                if (failed != null) {
                    toast(failed.message ?: "Failed to load activity")
                    return@launch
                }
                val rows = asOwner?.data.orEmpty().map { Row(it, true) } +
                    asBorrower?.data.orEmpty().map { Row(it, false) }
                render(
                    when (requestedTab) {
                        Tab.HISTORY -> rows.filter { it.tx.status !in open }
                        else -> rows.filter { it.tx.status in open }
                    }
                )
                loadedOnce = true
            } catch (_: Exception) {
                toast(NETWORK_ERROR)
            } finally {
                binding.swipeActivity.isRefreshing = false
            }
        }
    }

    private fun render(rows: List<Row>) {
        binding.containerBorrowings.removeAllViews()
        // Pending first, then the rest by newest.
        val sorted = rows.sortedWith(
            compareBy<Row> { if (it.tx.status == BorrowStatus.PENDING) 0 else 1 }
                .thenByDescending { it.tx.createdAt }
        )

        binding.tvEmptyActivity.visibility = if (sorted.isEmpty()) View.VISIBLE else View.GONE
        binding.tvEmptyActivity.text = when (tab) {
            Tab.INCOMING -> "No incoming requests.\nAdd items in My Items so others can find them."
            Tab.MINE -> "You are not borrowing anything.\nFind something in Explore."
            Tab.HISTORY -> "No finished transactions yet."
        }

        sorted.forEach { binding.containerBorrowings.addView(card(it).root) }
    }

    private fun card(row: Row): ItemBorrowingCardBinding {
        val t = row.tx
        val c = ItemBorrowingCardBinding.inflate(layoutInflater, binding.containerBorrowings, false)
        val borrower = t.borrower?.name ?: "Someone"
        val owner = t.owner?.name ?: "-"
        val pts = Format.points(t.points)
        val name = t.item?.name ?: "this item"

        c.tvBorrowItemName.text = t.item?.name ?: "Item #${t.itemId}"
        c.ivBorrowItem.loadItemImage(t.item?.imageUrl, t.item?.category)
        c.tvBorrowPoints.text = pts
        c.tvBorrowDates.text = Format.days(t.borrowDate, t.returnDate)
        c.tvBorrowParty.text = when {
            row.asOwner && t.status == BorrowStatus.PENDING -> "$borrower wants to borrow:"
            row.asOwner -> "Lent to $borrower"
            else -> "From $owner"
        }
        BorrowUi.apply(c.tvBorrowStatus, t.status, row.asOwner)

        val openDetail = {
            startActivity(TransactionDetailPage.newIntent(this, t.id, row.asOwner))
        }
        c.root.setOnClickListener { openDetail() }

        if (row.asOwner && t.status == BorrowStatus.PENDING) {
            // Design: Accept / Reject straight on the card, no status tag.
            c.tvBorrowStatus.visibility = View.GONE
            actions(
                c,
                primary = "Accept" to {
                    confirm(
                        "Accept request?",
                        "$name will be lent to $borrower. Other pending requests for it are rejected automatically.",
                        "Accept"
                    ) { act("Request accepted") { ApiClient.api.approveBorrowing(t.id) } }
                },
                secondary = "Reject" to {
                    confirm("Reject request?", "$borrower gets their $pts back.", "Reject") {
                        act("Request rejected") { ApiClient.api.rejectBorrowing(t.id) }
                    }
                }
            )
        } else {
            actions(c, secondary = "View Details" to openDetail)
        }

        val hint = when {
            !row.asOwner && t.status == BorrowStatus.PENDING -> "Your request has been sent to the owner."
            !row.asOwner && t.status == BorrowStatus.APPROVED -> "Return it by ${Format.date(t.returnDate)}."
            row.asOwner && t.status == BorrowStatus.APPROVED -> "Confirm the return in View Details."
            else -> null
        }
        if (hint != null) {
            c.tvBorrowHint.visibility = View.VISIBLE
            c.tvBorrowHint.text = hint
        }
        return c
    }

    private fun actions(
        c: ItemBorrowingCardBinding,
        secondary: Pair<String, () -> Unit>? = null,
        primary: Pair<String, () -> Unit>? = null
    ) {
        c.rowBorrowActions.visibility = View.VISIBLE
        c.btnBorrowSecondary.visibility = if (secondary != null) View.VISIBLE else View.GONE
        c.btnBorrowPrimary.visibility = if (primary != null) View.VISIBLE else View.GONE
        secondary?.let { (text, onClick) ->
            c.btnBorrowSecondary.text = text
            c.btnBorrowSecondary.setOnClickListener { onClick() }
        }
        primary?.let { (text, onClick) ->
            c.btnBorrowPrimary.text = text
            c.btnBorrowPrimary.setOnClickListener { onClick() }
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

    /** Runs an action, shows the result, then reloads the list. */
    private fun act(successMessage: String? = null, call: suspend () -> ApiResponse<*>) {
        binding.swipeActivity.isRefreshing = true
        lifecycleScope.launch {
            try {
                val res = call()
                if (res.success) successMessage?.let { toast(it) }
                else toast(res.message ?: "Action failed", long = true)
            } catch (_: Exception) {
                toast(NETWORK_ERROR)
            }
            load()
        }
    }

    companion object {
        const val EXTRA_TAB = "extra_tab"
        private const val STATE_TAB = "state_tab"
        private const val ROLE_OWNER = "owner"
        private const val ROLE_BORROWER = "borrower"

        /** Opens Activity on top of Home (used after sending a borrow request). */
        fun openOnHome(context: Context, tab: Tab) {
            context.startActivities(
                arrayOf(
                    Intent(context, HomePage::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    Intent(context, ActivityPage::class.java).putExtra(EXTRA_TAB, tab.ordinal)
                )
            )
        }
    }
}
