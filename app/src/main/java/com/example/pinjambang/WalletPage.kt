
package com.example.pinjambang

import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.pinjambang.data.model.LedgerEntryDto
import com.example.pinjambang.data.remote.ApiClient
import com.example.pinjambang.databinding.ActivityWalletBinding
import com.example.pinjambang.databinding.ItemWalletTransactionBinding
import com.example.pinjambang.ui.Format
import com.example.pinjambang.ui.NETWORK_ERROR
import com.example.pinjambang.ui.toast
import kotlinx.coroutines.launch
import kotlin.math.abs

class WalletPage : AppCompatActivity() {

    private lateinit var binding: ActivityWalletBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityWalletBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBackWallet.setOnClickListener {
            finish()
        }

        binding.swipeWallet.setColorSchemeResources(
            R.color.brand_orange
        )

        binding.swipeWallet.setOnRefreshListener {
            loadWalletData()
        }
    }

    override fun onResume() {
        super.onResume()
        loadWalletData()
    }

    private fun loadWalletData() {
        binding.swipeWallet.isRefreshing = true

        lifecycleScope.launch {
            try {
                val meResponse = ApiClient.api.getMe()
                val walletResponse = ApiClient.api.getWallet()

                if (!meResponse.success || meResponse.data == null) {
                    toast(meResponse.message ?: "Failed to load account")
                    return@launch
                }

                if (!walletResponse.success || walletResponse.data == null) {
                    toast(walletResponse.message ?: "Failed to load wallet")
                    return@launch
                }

                val me = meResponse.data
                val wallet = walletResponse.data

                binding.tvWalletBalance.text =
                    Format.points(wallet.availablePoints)

                binding.tvWalletAccountName.text = me.name

                binding.tvWalletAccountMeta.text =
                    "ID ${me.studentId ?: "-"}"

                binding.tvWalletSpendable.text =
                    Format.points(wallet.spendablePoints)

                binding.tvWalletCommitted.text =
                    Format.points(wallet.committedPoints)

                val ledgerResponse = ApiClient.api.getWalletLedger()

                if (ledgerResponse.success) {
                    renderTransactions(
                        ledgerResponse.data.orEmpty()
                    )
                } else {
                    toast(
                        ledgerResponse.message ?: "Failed to load transaction history"
                    )
                    renderTransactions(emptyList())
                }

            } catch (e: Exception) {
                toast(NETWORK_ERROR)

            } finally {
                binding.swipeWallet.isRefreshing = false
            }
        }
    }

    private fun renderTransactions(entries: List<LedgerEntryDto>) {
        binding.containerTransactions.removeAllViews()

        val visible = entries.filter {
            it.amount != 0
        }

        binding.tvWalletEmpty.visibility =
            if (visible.isEmpty()) View.VISIBLE else View.GONE

        visible.forEach { tx ->
            val row = ItemWalletTransactionBinding.inflate(
                layoutInflater,
                binding.containerTransactions,
                false
            )

            val isDebit = tx.amount < 0

            row.ivTxIcon.setImageResource(
                if (isDebit) {
                    R.drawable.ic_tx_debit
                } else {
                    R.drawable.ic_tx_credit
                }
            )

            row.tvTxAmount.text =
                "${if (isDebit) "-" else "+"} ${Format.points(abs(tx.amount))}"

            row.tvTxAmount.setTextColor(
                Color.parseColor(
                    if (isDebit) "#D97706" else "#218653"
                )
            )

            row.tvTxTitle.text = transactionTitle(tx)

            row.tvTxDate.text = transactionSubtitle(tx)

            binding.containerTransactions.addView(row.root)
        }
    }

    private fun transactionTitle(tx: LedgerEntryDto): String {
        return when (tx.entryType) {
            "SIGNUP_BONUS" -> "Welcome bonus"
            "HOLD" -> "Points reserved"
            "RELEASE" -> "Reservation released"
            "PAYMENT" -> "Borrowing payment"
            "EARNING" -> "Lending reward"
            "REDEMPTION" -> "Reward redemption"
            else -> tx.description ?: "Points activity"
        }
    }

    private fun transactionSubtitle(tx: LedgerEntryDto): String {
        val reference = Regex(
            "borrow\\s+#(\\d+)",
            RegexOption.IGNORE_CASE
        ).find(tx.description.orEmpty())

        val date = Format.date(tx.createdAt)

        return if (reference != null) {
            "Transaction #${reference.groupValues[1]} · $date"
        } else {
            date
        }
    }
}
